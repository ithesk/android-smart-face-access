package lab.gate;
public class CallMeterTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 public static void main(String[] x){
  ok(CallMeter.mmss(0).equals("00:00")&&CallMeter.mmss(42).equals("00:42")&&CallMeter.mmss(125).equals("02:05")&&CallMeter.mmss(-3).equals("00:00"),"timer text");
  // level: the SIP stack reports dBFS; silence is very negative (or not a number before audio starts)
  ok(CallMeter.level(-120f)==0f&&CallMeter.level(Float.NaN)==0f&&CallMeter.level(Float.NEGATIVE_INFINITY)==0f,"silence is zero");
  ok(CallMeter.level(0f)==1f&&CallMeter.level(12f)==1f,"full scale clamps to one");
  ok(CallMeter.level(-50f)==0f&&Math.abs(CallMeter.level(-25f)-0.5f)<1e-6,"linear between -50 and 0 dB");
  ok(!CallMeter.speaking(-120f)&&!CallMeter.speaking(-45f)&&CallMeter.speaking(-20f)&&!CallMeter.speaking(Float.NaN),"speaking threshold");
  // ring: an unanswered call is cancelled after the ring time; an answered one never is
  ok(CallMeter.ringLeft(0,0,30)==30&&CallMeter.ringLeft(0,12_400,30)==18&&CallMeter.ringLeft(0,30_000,30)==0&&CallMeter.ringLeft(0,99_000,30)==0,"seconds left, rounded up, never negative");
  ok(!CallMeter.ringExpired(0,29_999,30,false)&&CallMeter.ringExpired(0,30_000,30,false)&&!CallMeter.ringExpired(0,90_000,30,true),"expiry only while unanswered");
  ok(CallMeter.ringFraction(0,15_000,30)==0.5f&&CallMeter.ringFraction(0,60_000,30)==1f&&CallMeter.ringFraction(5,0,30)==0f,"progress bar fraction");
  System.out.println("PASS call meter"); } }
