package tw.qqmaking.indexcapsule;
import java.time.*;
public final class QuotePolicyTest{
 static long at(String s){return LocalDateTime.parse(s).atZone(QuotePolicy.ZONE).toInstant().toEpochMilli();}
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] a){
  long sun=at("2026-12-06T12:02:00"),fri=at("2026-12-04T12:02:00"),closed=at("2026-12-04T14:00:00");
  check(!QuotePolicy.session(sun)&&QuotePolicy.expectedClose(sun).equals("20261204"),"Sunday uses Friday");
  check(!QuotePolicy.valid("o00",326.09,317.90,"20261206","12:02:00","MIS",sun),"reject screenshot Sunday record");
  check(!QuotePolicy.valid("o00",326.09,317.90,"20261206","13:30:00","TPEx",sun),"reject fabricated weekend close");
  check(QuotePolicy.display("o00",317.90,324.92,"20261204","13:30:00","TPEx",sun),"official Friday OTC close");
  check(QuotePolicy.display("t00",40963.46,42043.09,"20261204","13:30:00","TWSE",sun),"official Friday TAIEX close");
  check(!QuotePolicy.display("o00",330,324.92,"20261204","12:02:00","MIS",sun),"no off-hours MIS cache");
  check(!QuotePolicy.valid("t00",317.90,324.92,"20261204","13:30:00","TWSE",sun),"wrong scale");
  check(!QuotePolicy.valid("o00",317.90,324.92,"20261204","13:30:00","TWSE",sun),"wrong official market");
  check(!QuotePolicy.valid("o00",317.90,324.92,"20260230","13:30:00","TPEx",sun),"invalid calendar date");
  check(!QuotePolicy.valid("o00",317.90,324.92,"20261207","13:30:00","TPEx",sun),"future date");
  check(!QuotePolicy.valid("o00",317.90,324.92,"20261204","13:30:00","TPEx",fri),"no premature daily close");
  check(QuotePolicy.fresh("20261204","12:01:30",fri),"real session fresh timestamp");
  check(!QuotePolicy.fresh("20261204","11:50:00",fri),"stale intraday");
  check(!QuotePolicy.session(closed),"after closing");
  check(QuotePolicy.prefer("20261204","MIS",10,"20261204","TPEx",9,false),"official close overrides old MIS");
  check(!QuotePolicy.prefer("20261204","TPEx",10,"20261206","MIS",20,false),"no Sunday overwrite");
  check(!QuotePolicy.prefer("20261204","TPEx",10,"20261204","MIS",20,true),"same-day official close wins");
  check(QuotePolicy.prefer("20261203","TPEx",10,"20261204","MIS",20,true),"new live session wins");
  check(!QuotePolicy.priorCloseMatches(317.90,324.92)&&QuotePolicy.priorCloseMatches(324.92,324.92),"yesterday close cross-check");
  check(Math.abs((317.90-324.92)+7.02)<.0001&&Math.abs((40963.46-42043.09)+1079.63)<.0001,"verified close fixture deltas");
  System.out.println("Market correctness: weekend, future, wrong market, stale MIS, official close precedence and Dec 4 verified regression fixtures PASSED");
 }
}
