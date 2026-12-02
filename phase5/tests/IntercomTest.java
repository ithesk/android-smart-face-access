package lab.gate;
import java.util.*;
public class IntercomTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 public static void main(String[] a){ long S=1_000_000_000L;
  // --- door code keyed during a call
  DoorCode d=new DoorCode("2580"); ok(!d.feed('2',S)&&!d.feed('5',2*S)&&!d.feed('8',3*S)&&d.feed('0',4*S),"code opens on its last digit");
  ok(!d.feed('0',5*S),"not twice in a row"); ok(!d.feed('2',6*S)&&!d.feed('5',6*S)&&!d.feed('8',6*S)&&!d.feed('0',6*S),"cooldown after an opening");
  ok(!d.feed('2',20*S)&&!d.feed('5',20*S)&&!d.feed('8',20*S)&&d.feed('0',20*S),"opens again later in the same call");
  DoorCode g=new DoorCode("2580"); g.feed('2',S); g.feed('5',S); ok(!g.feed('8',30*S)&&!g.feed('0',30*S),"a long pause discards the earlier digits");
  DoorCode w=new DoorCode("2580"); for(int i=0;i<DoorCode.MAX_DIGITS;i++) w.feed('1',S); ok(!w.feed('2',2*S)&&!w.feed('5',2*S)&&!w.feed('8',2*S)&&!w.feed('0',2*S)&&w.blocked(),"guessing blocks the door for the rest of the call");
  DoorCode one=new DoorCode("9"); ok(!one.feed('1',S)&&one.feed('9',S),"single key codes work");
  DoorCode off=new DoorCode(""); ok(!off.feed('1',S)&&!off.feed('#',S)&&!new DoorCode(null).feed('1',S),"no code, no door");
  ok(!new DoorCode("12").feed('x',S)&&!d.feed('#',40*S),"non-digits ignored");
  // --- when a call may open the door at all
  ok(IntercomRule.mayOpen(true,true,true,"200","200"),"our own call to the configured extension, connected");
  ok(!IntercomRule.mayOpen(false,true,true,"200","200"),"intercom disabled"); ok(!IntercomRule.mayOpen(true,false,true,"200","200"),"incoming calls never open");
  ok(!IntercomRule.mayOpen(true,true,false,"200","200"),"not connected yet (ringing)"); ok(!IntercomRule.mayOpen(true,true,true,"201","200")&&!IntercomRule.mayOpen(true,true,true,null,"200")&&!IntercomRule.mayOpen(true,true,true,"200",""),"only the configured extension");
  // --- settings from the web form
  Map<String,String> f=new HashMap<>(); f.put("sip_on","1"); f.put("server","192.168.1.60"); f.put("port","5060"); f.put("transport","UDP"); f.put("user","700"); f.put("password","s3creta"); f.put("target","200"); f.put("door_code","2580"); f.put("max_s","120");
  Edits.Sip s=Edits.sip(f); ok(s.error==null&&s.on&&s.server.equals("192.168.1.60")&&s.port==5060&&s.transport.equals("UDP")&&s.user.equals("700")&&s.password.equals("s3creta")&&s.target.equals("200")&&s.doorCode.equals("2580")&&s.maxS==120,"sip settings");
  String[][] bad={{"server","pbx.local; rm"},{"server",""},{"port","0"},{"port","70000"},{"transport","SCTP"},{"user","a b"},{"user",""},{"target","20a"},{"target",""},{"door_code","12a"},{"door_code","123456789"},{"max_s","5"},{"max_s","9999"},{"server","<script>"}};
  for(String[] kv:bad){ Map<String,String> x=new HashMap<>(f); x.put(kv[0],kv[1]); ok(Edits.sip(x).error!=null,"rejects "+kv[0]+"="+kv[1]); }
  f.put("password",""); f.put("door_code",""); f.put("server","pbx.oficina.lan"); s=Edits.sip(f); ok(s.error==null&&s.password.isEmpty()&&s.doorCode.isEmpty(),"empty password keeps the stored one; empty code disables the door");
  f.remove("sip_on"); f.put("server",""); f.put("user",""); f.put("target",""); ok(Edits.sip(f).error==null&&!Edits.sip(f).on,"turned off needs no data");
  System.out.println("PASS intercom");
 }}
