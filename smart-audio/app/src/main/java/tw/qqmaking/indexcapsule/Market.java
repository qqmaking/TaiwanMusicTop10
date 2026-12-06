package tw.qqmaking.indexcapsule;
import android.content.SharedPreferences;
import android.os.SystemClock;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.text.*;
final class Market {
 static final TimeZone TAIPEI=TimeZone.getTimeZone("Asia/Taipei");
 static final String MIS="https://mis.twse.com.tw/stock/api/getStockInfo.jsp?ex_ch=";
 static final String TWSE_CLOSE="https://openapi.twse.com.tw/v1/exchangeReport/MI_INDEX";
 static final String TWSE_HIST="https://openapi.twse.com.tw/v1/indicesReport/MI_5MINS_HIST";
 static final String TPEX_CLOSE="https://www.tpex.org.tw/openapi/v1/tpex_index";
 static final Map<String,Quote> dailyCache=new ConcurrentHashMap<>();
 static final Map<String,Long> lastDaily=new HashMap<>();
 static final class Quote {
 final String code,date,time,source; final double value,previous;
 Quote(String c,double v,double p,String d,String t,String s){code=c;value=v;previous=p;date=d;time=t;source=s;}
 double delta(){return value-previous;} double pct(){return 100*delta()/previous;}
 long stamp(){try{SimpleDateFormat f=new SimpleDateFormat("yyyyMMdd HH:mm:ss",Locale.US);f.setLenient(false);f.setTimeZone(TAIPEI);return f.parse(date+" "+time).getTime();}catch(Exception e){return -1;}}
 boolean daily(){return !source.equals("MIS");}
 String shortTime(){return date.substring(4,6)+"/"+date.substring(6,8)+(daily()?" 收盤":(" "+time.substring(0,5)));}
 JSONObject json() throws JSONException {return new JSONObject().put("c",code).put("z",value).put("y",previous).put("d",date).put("t",time).put("src",source);}
 }
 static boolean valid(Quote q){return q!=null&&QuotePolicy.valid(q.code,q.value,q.previous,q.date,q.time,q.source,System.currentTimeMillis());}
 static boolean displayable(Quote q){return q!=null&&QuotePolicy.display(q.code,q.value,q.previous,q.date,q.time,q.source,System.currentTimeMillis());}
 static double number(String s){return Double.parseDouble(s.trim().replace(",","").replace("−","-"));}
 static Quote parse(JSONObject j){try{String c=j.optString("c","").toLowerCase(Locale.ROOT);if(!c.equals("t00")&&!c.equals("o00")){String ch=j.optString("ch","").toLowerCase(Locale.ROOT);if(ch.equals("t00.tw"))c="t00";else if(ch.equals("o00.tw"))c="o00";else return null;}
 String d=j.getString("d"),t=j.getString("t");if(!d.matches("[0-9]{8}")||!t.matches("[0-9]{2}:[0-9]{2}:[0-9]{2}"))return null;
 String src=j.optString("src","MIS");if(!Arrays.asList("MIS","TWSE","TPEx").contains(src))return null;
 Quote q=new Quote(c,number(j.getString("z")),number(j.getString("y")),d,t,src);return valid(q)?q:null;}catch(Exception e){return null;}}
 static String http(String url,String referer)throws Exception{
  return NetworkTuning.get(url,referer,"application/json, text/javascript, */*; q=0.01",1000000);
 }
 static Map<String,Quote> mis(String codes)throws Exception{
  Map<String,Quote> result=new HashMap<>();if(!sessionWindow())return result;
  JSONArray rows=new JSONObject(http(MIS+codes+"&json=1&delay=0&_="+System.currentTimeMillis(),"https://mis.twse.com.tw/stock/index.jsp")).getJSONArray("msgArray");
  for(int i=0;i<rows.length();i++){
   JSONObject row=rows.optJSONObject(i);if(row==null)continue;
   // Reject mismatched market or code. Source is assigned by this parser, not by the payload.
   String code=row.optString("c","").toLowerCase(Locale.ROOT),ch=row.optString("ch","").toLowerCase(Locale.ROOT),ex=row.optString("ex","").toLowerCase(Locale.ROOT);
   if(!("t00.tw".equals(ch)||"o00.tw".equals(ch)))continue;
   String expected=ch.substring(0,3);if(!code.isEmpty()&&!code.equals(expected))continue;
   if(!codes.contains((expected.equals("t00")?"tse_":"otc_")+ch))continue;
   if(!ex.isEmpty()&&!ex.equals(expected.equals("t00")?"tse":"otc"))continue;
   row.put("c",expected).put("src","MIS");Quote q=parse(row);
   if(!displayable(q)||!QuotePolicy.fresh(q.date,q.time,System.currentTimeMillis()))continue;
   String epoch=row.optString("tlong","").trim();if(!epoch.isEmpty())try{if(Math.abs(Long.parseLong(epoch)-q.stamp())>60000)continue;}catch(NumberFormatException e){continue;}
   Quote close=dailyCache.get(q.code);
   if(valid(close)&&close.daily()&&close.date.equals(QuotePolicy.expectedClose(System.currentTimeMillis()))&&!QuotePolicy.priorCloseMatches(q.previous,close.value))continue;
   result.put(q.code,q);
  }
  return result;
 }
 static String normalizedDate(String s){s=s.trim().replace("/","").replace("-","");if(s.matches("[0-9]{7}"))s=(Integer.parseInt(s.substring(0,3))+1911)+s.substring(3);return s.matches("[0-9]{8}")?s:"";}
 static Quote dailyQuote(String c,double v,double p,String date,String source){Quote q=new Quote(c,v,p,normalizedDate(date),"13:30:00",source);return valid(q)?q:null;}
 static Quote twseReport()throws Exception{JSONArray a=new JSONArray(http(TWSE_CLOSE,null));Quote best=null;for(int i=0;i<a.length();i++){JSONObject r=a.optJSONObject(i);if(r==null||!r.optString("指數").equals("發行量加權股價指數"))continue;try{double v=number(r.getString("收盤指數"));double delta=Math.abs(number(r.getString("漲跌點數")));String sign=r.optString("漲跌").trim();if(sign.contains("-")||sign.contains("−")||sign.contains("跌"))delta=-delta;else if(!sign.contains("+")&&!sign.contains("漲")&&delta!=0)continue;Quote q=dailyQuote("t00",v,v-delta,r.getString("日期"),"TWSE");if(q!=null&&(best==null||q.stamp()>best.stamp()))best=q;}catch(Exception ignored){}}return best;}
 static String field(JSONObject r,String... keys){for(String k:keys){String s=r.optString(k,"").trim();if(!s.isEmpty())return s;}return "";}
 static Quote tpexDaily()throws Exception{JSONArray a=new JSONArray(http(TPEX_CLOSE,null));TreeMap<String,Double> closes=new TreeMap<>();for(int i=0;i<a.length();i++){JSONObject r=a.optJSONObject(i);if(r==null)continue;try{String d=normalizedDate(field(r,"Date","日期","資料日期","TradeDate","TradingDate","TradingDay"));double v=number(field(r,"Close","CloseIndex","ClosingIndex","ClosePrice","ClosingPrice","CloseValue","收盤指數","收市指數","收市","收盤"));if(QuotePolicy.weekday(QuotePolicy.day(d))&&d.compareTo(QuotePolicy.expectedClose(System.currentTimeMillis()))<=0&&Double.isFinite(v)&&v>0)closes.put(d,v);}catch(Exception ignored){}}if(closes.size()<2)return null;Map.Entry<String,Double> newest=closes.lastEntry();Map.Entry<String,Double> prior=closes.lowerEntry(newest.getKey());return dailyQuote("o00",newest.getValue(),prior.getValue(),newest.getKey(),"TPEx");}
 static void addClose(TreeMap<String,Double> rows,String rawDate,String rawClose){try{String date=normalizedDate(rawDate);double value=number(rawClose);if(QuotePolicy.weekday(QuotePolicy.day(date))&&date.compareTo(QuotePolicy.expectedClose(System.currentTimeMillis()))<=0&&Double.isFinite(value)&&value>0)rows.put(date,value);}catch(Exception ignored){}}
 static Quote closePair(String code,TreeMap<String,Double> rows,String src){if(rows.size()<2)return null;Map.Entry<String,Double> newest=rows.lastEntry(),prev=rows.lowerEntry(newest.getKey());return dailyQuote(code,newest.getValue(),prev.getValue(),newest.getKey(),src);}
 static Quote twseHistory()throws Exception{TreeMap<String,Double> rows=new TreeMap<>();Calendar cal=Calendar.getInstance(TAIPEI);SimpleDateFormat fmt=new SimpleDateFormat("yyyyMMdd",Locale.US);fmt.setTimeZone(TAIPEI);for(int month=0;month<2&&!Thread.currentThread().isInterrupted();month++){String date=fmt.format(cal.getTime());try{JSONObject j=new JSONObject(http("https://www.twse.com.tw/indicesReport/MI_5MINS_HIST?response=json&date="+date,null));JSONArray a=j.getJSONArray("data");for(int i=0;i<a.length();i++){JSONArray r=a.optJSONArray(i);if(r!=null&&r.length()>=5)addClose(rows,r.optString(0),r.optString(4));}}catch(Exception ignored){}if(rows.size()>=2)break;cal.add(Calendar.MONTH,-1);}if(rows.size()<2&&!Thread.currentThread().isInterrupted()){try{JSONArray a=new JSONArray(http(TWSE_HIST,null));for(int i=0;i<a.length();i++){JSONObject r=a.optJSONObject(i);if(r!=null)addClose(rows,r.optString("Date"),r.optString("ClosingIndex"));}}catch(Exception ignored){}}return closePair("t00",rows,"TWSE");}
 static Quote twseDaily()throws Exception{Quote q=null;try{q=twseReport();}catch(Exception ignored){}if(q!=null&&q.date.equals(QuotePolicy.expectedClose(System.currentTimeMillis())))return q;try{return choose(q,twseHistory());}catch(Exception ignored){return q;}}
 static String today(){SimpleDateFormat f=new SimpleDateFormat("yyyyMMdd",Locale.US);f.setTimeZone(TAIPEI);return f.format(new Date());}
 static Quote daily(String code){
  if(Thread.currentThread().isInterrupted())return dailyCache.get(code);
  long now=SystemClock.elapsedRealtime();boolean due=false;
  synchronized(lastDaily){Long last=lastDaily.get(code);if(last==null||now-last>=60000L){lastDaily.put(code,now);due=true;}}
  if(due)try{Quote q=code.equals("t00")?twseDaily():tpexDaily();if(q!=null&&!Thread.currentThread().isInterrupted())dailyCache.merge(code,q,Market::choose);}catch(Exception ignored){}
  return dailyCache.get(code);
 }
 static Quote choose(Quote old,Quote next){if(!displayable(old))old=null;if(!displayable(next))return old;if(old==null)return next;return QuotePolicy.prefer(old.date,old.source,old.stamp(),next.date,next.source,next.stamp(),sessionWindow())?next:old;}
 static boolean stale(Quote q){return !displayable(q)||(sessionWindow()&&(q.daily()||!QuotePolicy.fresh(q.date,q.time,System.currentTimeMillis())));}
 static String quoteStatus(Quote q){if(!displayable(q))return "未取得有效行情";if(q.daily())return q.source+" 收盤 "+q.date.substring(4,6)+"/"+q.date.substring(6,8)+(q.date.compareTo(QuotePolicy.expectedClose(System.currentTimeMillis()))<0?"（較早資料）":"");return QuotePolicy.fresh(q.date,q.time,System.currentTimeMillis())?"MIS 盤中":"MIS 非即時";}
 static Map<String,Quote> fetchLegacy()throws Exception{Map<String,Quote> result=new HashMap<>();if(!sessionWindow()){for(String code:Arrays.asList("t00","o00"))merge(result,one(code,daily(code)));if(result.isEmpty())throw new IOException("No official closes");return result;}try{result.putAll(mis("tse_t00.tw%7Cotc_o00.tw"));}catch(Exception ignored){}for(String code:Arrays.asList("t00","o00")){Quote live=result.get(code);if(live==null){try{live=mis(code.equals("t00")?"tse_t00.tw":"otc_o00.tw").get(code);}catch(Exception ignored){}}if(stale(live)||!sessionWindow())live=choose(live,daily(code));if(live!=null)result.put(code,live);}if(result.isEmpty())throw new IOException("No valid quotes");return result;}
 static Map<String,Quote> one(String code,Quote q){Map<String,Quote> result=new HashMap<>();if(displayable(q))result.put(code,q);return result;}
 static void merge(Map<String,Quote> dest,Map<String,Quote> next){if(next!=null)for(Map.Entry<String,Quote> e:next.entrySet())if(displayable(e.getValue()))dest.merge(e.getKey(),e.getValue(),Market::choose);}
 static Map<String,Quote> fetch()throws Exception{
  if(!NetworkTuning.fast())return fetchLegacy();
  boolean session=sessionWindow();
  Map<String,Callable<Map<String,Quote>>> primary=new LinkedHashMap<>();
  if(session)primary.put("live",()->mis("tse_t00.tw%7Cotc_o00.tw"));
  // Outside the trading window only official dated closes are eligible.
  if(!session)for(String code:Arrays.asList("t00","o00"))primary.put("daily-"+code,()->one(code,daily(code)));
  Map<String,Map<String,Quote>> first=FetchBatch.run(primary,6800);
  Map<String,Quote> live=first.get("live"),result=new HashMap<>();
  merge(result,live);
  for(String code:Arrays.asList("t00","o00"))merge(result,first.get("daily-"+code));
  Map<String,Callable<Map<String,Quote>>> fallback=new LinkedHashMap<>();
  if(session&&!Thread.currentThread().isInterrupted())for(String code:Arrays.asList("t00","o00")){
   Quote q=live==null?null:live.get(code);
   if(q==null)fallback.put("single-"+code,()->mis(code.equals("t00")?"tse_t00.tw":"otc_o00.tw"));
   if(session&&stale(q))fallback.put("daily-"+code,()->one(code,daily(code)));
  }
  for(Map<String,Quote> next:FetchBatch.run(fallback,6800).values())merge(result,next);
  // Preserve all valid results already obtained. Never replace fresh live data with an older close.
  for(String code:Arrays.asList("t00","o00"))if(!session||stale(result.get(code)))merge(result,one(code,dailyCache.get(code)));
  if(result.isEmpty())throw new IOException("No valid quotes");
  return result;
 }
 static Quote load(SharedPreferences p,String c){try{Quote q=parse(new JSONObject(p.getString("quote_"+c,"")));return displayable(q)&&c.equals(q.code)?q:null;}catch(Exception e){return null;}}
 static void save(SharedPreferences p,Quote q){if(!displayable(q))return;try{p.edit().putString("quote_"+q.code,q.json().toString()).apply();}catch(Exception e){}}
 static boolean sessionWindow(){return QuotePolicy.session(System.currentTimeMillis());}
 static long refreshDelay(){return 60000L;}
}
