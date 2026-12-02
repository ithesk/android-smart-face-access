package lab.gate;
import java.util.*;
public class PowerTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 static ChargeRule.Action d(boolean on,boolean plugged,int level,double temp,boolean stopped){ return ChargeRule.decide(on,plugged,level,temp,45,50,42,stopped); }
 public static void main(String[] a){ long S=1_000_000_000L;
  // --- standby: sleeps after the timeout without a face, wakes at once on a face or a touch
  Standby s=new Standby(30*S); ok(!s.observe(false,false,0)&&!s.observe(false,false,29*S)&&s.observe(false,false,31*S),"sleeps after timeout");
  ok(!s.observe(true,false,32*S)&&!s.observe(false,false,60*S)&&s.observe(false,false,63*S),"a face wakes and restarts the timer");
  ok(!s.observe(false,true,64*S),"a touch wakes"); s.poke(200*S); ok(!s.observe(false,false,229*S)&&s.observe(false,false,231*S),"activity elsewhere (PIN, admin) counts");
  Standby never=new Standby(0); ok(!never.observe(false,false,0)&&!never.observe(false,false,99999*S),"0 = never");
  s.setTimeout(0); ok(!s.observe(false,false,999*S),"turning it off wakes");
  // --- charge limit: stop at the upper level, resume at the lower one, hold in between
  ok(d(true,true,50,30,false)==ChargeRule.Action.STOP&&d(true,true,80,30,false)==ChargeRule.Action.STOP,"stop at or above the upper level");
  ok(d(true,true,48,30,true)==ChargeRule.Action.KEEP&&d(true,true,48,30,false)==ChargeRule.Action.KEEP,"hold between levels");
  ok(d(true,true,45,30,true)==ChargeRule.Action.RESUME&&d(true,true,20,30,true)==ChargeRule.Action.RESUME,"resume at or below the lower level");
  ok(d(true,true,50,30,true)==ChargeRule.Action.KEEP&&d(true,true,40,30,false)==ChargeRule.Action.KEEP,"no repeated writes");
  // heat stops charging at any level and only lets it resume after cooling 3 degrees
  ok(d(true,true,30,42,false)==ChargeRule.Action.STOP&&d(true,true,30,41,true)==ChargeRule.Action.KEEP&&d(true,true,30,39,true)==ChargeRule.Action.RESUME,"temperature cut with hysteresis");
  // fail towards normal charging
  ok(d(false,true,90,30,true)==ChargeRule.Action.RESUME&&d(false,true,90,30,false)==ChargeRule.Action.KEEP,"disabled restores charging once");
  ok(d(true,true,-1,30,true)==ChargeRule.Action.RESUME,"unknown level restores charging");
  ok(d(true,false,90,30,true)==ChargeRule.Action.RESUME&&d(true,false,90,30,false)==ChargeRule.Action.KEEP,"unplugged: nothing to hold");
  // --- settings from the web form
  Map<String,String> f=new HashMap<>(); f.put("standby_s","60"); f.put("dim","5"); f.put("bright","80"); f.put("charge_on","1"); f.put("charge_low","45"); f.put("charge_high","50"); f.put("charge_temp","42");
  Edits.Power p=Edits.power(f); ok(p.error==null&&p.standbyS==60&&p.dim==5&&p.bright==80&&p.chargeOn&&p.low==45&&p.high==50&&p.maxTemp==42,"power settings");
  String[][] bad={{"standby_s","5"},{"standby_s","99999"},{"dim","0"},{"dim","101"},{"bright","5"},{"charge_low","10"},{"charge_high","47"},{"charge_high","101"},{"charge_temp","60"},{"charge_temp","20"},{"dim","x"}};
  for(String[] kv:bad){ Map<String,String> g=new HashMap<>(f); g.put(kv[0],kv[1]); ok(Edits.power(g).error!=null,"rejects "+kv[0]+"="+kv[1]); }
  f.put("standby_s","0"); f.put("bright","0"); f.remove("charge_on"); p=Edits.power(f); ok(p.error==null&&p.standbyS==0&&p.bright==0&&!p.chargeOn,"0 = never / system brightness");
  System.out.println("PASS power");
 }}
