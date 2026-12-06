package tw.qqmaking.indexcapsule;
import java.time.*;
import java.time.format.*;
import java.util.Locale;

/** Exchange timestamps are Taipei trading times, never phone download times. */
final class QuotePolicy {
 static final ZoneId ZONE=ZoneId.of("Asia/Taipei");
 static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("uuuuMMdd",Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
 static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("HH:mm:ss",Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
 static final LocalTime OPEN=LocalTime.of(9,0),CLOSE=LocalTime.of(13,30);
 static LocalDate day(String value){try{return LocalDate.parse(value,DATE);}catch(RuntimeException e){return null;}}
 static LocalTime time(String value){try{return LocalTime.parse(value,TIME);}catch(RuntimeException e){return null;}}
 static ZonedDateTime now(long millis){return Instant.ofEpochMilli(millis).atZone(ZONE);}
 static boolean weekday(LocalDate d){return d!=null&&d.getDayOfWeek()!=DayOfWeek.SATURDAY&&d.getDayOfWeek()!=DayOfWeek.SUNDAY;}
 static boolean session(long millis){ZonedDateTime z=now(millis);return weekday(z.toLocalDate())&&!z.toLocalTime().isBefore(OPEN)&&z.toLocalTime().isBefore(CLOSE);}
 static boolean valid(String code,double value,double previous,String date,String time,String source,long millis){
  if(!Double.isFinite(value)||!Double.isFinite(previous)||value<=0||previous<=0)return false;
  if(!("t00".equals(code)||"o00".equals(code)))return false;
  // Reject nonsensical mismatched index scales, not legitimate daily moves.
  if("t00".equals(code)&&(value<1000||previous<1000)||"o00".equals(code)&&(value>=10000||previous>=10000))return false;
  LocalDate d=day(date);LocalTime t=time(time);if(!weekday(d)||t==null)return false;
  ZonedDateTime z=now(millis);
  if(d.isAfter(z.toLocalDate()))return false;
  long stamp=d.atTime(t).atZone(ZONE).toInstant().toEpochMilli();
  if(stamp>millis+60000)return false;
  if("MIS".equals(source))return !t.isBefore(OPEN)&&!t.isAfter(CLOSE);
  return (("t00".equals(code)&&"TWSE".equals(source))||("o00".equals(code)&&"TPEx".equals(source)))&&CLOSE.equals(t);
 }
 static boolean display(String code,double value,double previous,String date,String time,String source,long millis){
  if(!valid(code,value,previous,date,time,source,millis))return false;
  return !"MIS".equals(source)||(session(millis)&&now(millis).toLocalDate().equals(day(date)));
 }
 static boolean fresh(String date,String time,long millis){
  LocalDate d=day(date);LocalTime t=time(time);if(d==null||t==null||!session(millis)||!d.equals(now(millis).toLocalDate()))return false;
  long age=millis-d.atTime(t).atZone(ZONE).toInstant().toEpochMilli();
  return age>=-60000&&age<=120000;
 }
 // Weekday floor is a heuristic only. Actual holidays come from dated official data.
 static String expectedClose(long millis){
  ZonedDateTime z=now(millis);LocalDate d=z.toLocalDate();
  if(z.toLocalTime().isBefore(CLOSE))d=d.minusDays(1);
  while(!weekday(d))d=d.minusDays(1);
  return DATE.format(d);
 }
 static boolean priorCloseMatches(double livePrevious,double officialClose){
  return Double.isFinite(livePrevious)&&Double.isFinite(officialClose)&&Math.abs(livePrevious-officialClose)<=.025;
 }
 static boolean prefer(String oldDate,String oldSource,long oldStamp,String nextDate,String nextSource,long nextStamp,boolean inSession){
  if(!inSession&&"MIS".equals(nextSource))return false;
  if(!inSession&&"MIS".equals(oldSource))return true;
  int date=nextDate.compareTo(oldDate);
  if(date!=0)return date>0;
  if(!"MIS".equals(oldSource)&&"MIS".equals(nextSource))return false;
  if("MIS".equals(oldSource)&&!"MIS".equals(nextSource))return true;
  return nextStamp>=oldStamp;
 }
}
