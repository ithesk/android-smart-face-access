package lab.gate;
import java.time.*; import java.util.*;
public class DeskTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 static final ZoneId Z=ZoneId.of("America/Santo_Domingo"); static final long S=1_000_000_000L;
 static long at(String iso){ return LocalDateTime.parse(iso).atZone(Z).toInstant().toEpochMilli(); }
 public static void main(String[] a){
  byte[] salt=Pin.salt(); User base=new User("u1","Ana",0,new ArrayList<>());
  User worker=base.withPolicy(true,true,0b0011111,8*60,18*60).withPin(salt,Pin.hash("4821",salt)); long fri9=at("2026-11-27T09:00:00");
  Desk d=new Desk(); d.minIntervalMs=5*60_000;
  // attendance: entry, duplicate, exit; inactive user refused; no PIN involved
  Desk.Outcome o=d.authorized(Policy.Mode.ATTENDANCE,worker,fri9,1*S,Z,null,0); ok(o.type.equals("ATTENDANCE")&&o.kind==Rules.Kind.ENTRY,"entry");
  ok(d.authorized(Policy.Mode.ATTENDANCE,worker,fri9+60_000,2*S,Z,Rules.Kind.ENTRY,fri9).type.equals("DUPLICATE"),"duplicate");
  ok(d.authorized(Policy.Mode.ATTENDANCE,worker,at("2026-11-27T17:00:00"),3*S,Z,Rules.Kind.ENTRY,fri9).kind==Rules.Kind.EXIT,"exit");
  o=d.authorized(Policy.Mode.ATTENDANCE,worker.withPolicy(false,true,127,0,1440),fri9,4*S,Z,null,0); ok(o.type.equals("DENIED")&&o.reason.equals("usuario_inactivo"),"inactive");
  ok(d.authorized(Policy.Mode.ATTENDANCE,null,fri9,4*S,Z,null,0).reason.equals("usuario_desconocido"),"deleted user");
  // access: rules first, then the PIN; biometrics alone never yields ACCESS while the second factor is required
  ok(d.authorized(Policy.Mode.ACCESS,base,fri9,5*S,Z,null,0).reason.equals("sin_permiso"),"new users have no access permission");
  ok(d.authorized(Policy.Mode.ACCESS,worker,at("2026-11-28T09:00:00"),5*S,Z,null,0).reason.equals("fuera_de_horario"),"schedule");
  ok(d.authorized(Policy.Mode.ACCESS,worker.withPin(null,null),fri9,5*S,Z,null,0).reason.equals("sin_segundo_factor"),"no PIN enrolled");
  ok(d.authorized(Policy.Mode.ACCESS,worker,fri9,10*S,Z,null,0).type.equals("ASK_PIN"),"asks for PIN");
  ok(d.pin(worker,"4821",12*S).type.equals("ACCESS"),"correct PIN");
  ok(d.pin(worker,"4821",13*S).reason.equals("pin_tiempo"),"a PIN cannot be reused without new biometrics");
  // wrong PIN: retry with remaining attempts, then lock; a locked user is refused before being asked
  d.authorized(Policy.Mode.ACCESS,worker,fri9,20*S,Z,null,0); o=d.pin(worker,"9999",21*S); ok(o.type.equals("RETRY")&&o.remaining==2,"retry 2 left");
  ok(d.pin(worker,"9998",22*S).remaining==1,"retry 1 left"); o=d.pin(worker,"9997",23*S); ok(o.type.equals("DENIED")&&o.reason.equals("pin_bloqueado"),"locked on third");
  ok(d.pin(worker,"4821",24*S).type.equals("DENIED"),"right PIN after lock is useless");
  ok(d.authorized(Policy.Mode.ACCESS,worker,fri9,30*S,Z,null,0).reason.equals("pin_bloqueado"),"locked user not asked");
  ok(d.authorized(Policy.Mode.ACCESS,worker,fri9,90*S,Z,null,0).type.equals("ASK_PIN"),"lock expires");
  // the prompt expires, belongs to one person, and can be cancelled
  ok(d.pin(worker,"4821",90*S+21*S).reason.equals("pin_tiempo"),"prompt expired");
  d.authorized(Policy.Mode.ACCESS,worker,fri9,200*S,Z,null,0); User other=new User("u2","Luis",0,new ArrayList<>()).withPin(salt,Pin.hash("4821",salt));
  ok(d.pin(other,"4821",201*S).reason.equals("pin_tiempo"),"another person cannot answer the prompt");
  d.authorized(Policy.Mode.ACCESS,worker,fri9,300*S,Z,null,0); ok(d.cancelPin().reason.equals("pin_cancelado")&&d.pin(worker,"4821",301*S).type.equals("DENIED"),"cancel");
  d.authorized(Policy.Mode.ACCESS,worker,fri9,400*S,Z,null,0); ok(d.awaitingPin()&&d.expirePin().reason.equals("pin_tiempo")&&!d.awaitingPin()&&d.pin(worker,"4821",401*S).type.equals("DENIED"),"expire");
  // with the second factor switched off (not for the pilot) rules still apply
  Desk n=new Desk(); n.requirePin=false; ok(n.authorized(Policy.Mode.ACCESS,worker.withPin(null,null),fri9,1*S,Z,null,0).type.equals("ACCESS")&&n.authorized(Policy.Mode.ACCESS,base,fri9,1*S,Z,null,0).type.equals("DENIED"),"no-pin configuration");
  ok(d.authorized(Policy.Mode.LAB,worker,fri9,1*S,Z,null,0).type.equals("DENIED"),"lab never reaches the desk");
  // combined terminal: one pass marks attendance and, for whoever may enter, goes on to the door
  Policy.Mode CO=Policy.Mode.COMBINED; Desk c=new Desk(); c.minIntervalMs=5*60_000;
  o=c.authorized(CO,worker,fri9,1*S,Z,null,0); ok(o.type.equals("COMBINED")&&o.kind==Rules.Kind.ENTRY&&o.reason.equals("pin")&&c.awaitingPin(),"combined: mark and ask for the PIN");
  ok(c.pin(worker,"4821",2*S).type.equals("ACCESS"),"combined: PIN opens");
  o=c.authorized(CO,worker,fri9+60_000,3*S,Z,Rules.Kind.ENTRY,fri9); ok(o.type.equals("COMBINED")&&o.kind==null&&o.reason.equals("pin")&&c.awaitingPin(),"combined: a repeated mark is not recorded but the door is still offered"); c.cancelPin();
  o=c.authorized(CO,base,fri9,4*S,Z,null,0); ok(o.type.equals("COMBINED")&&o.kind==Rules.Kind.ENTRY&&o.reason.equals("none")&&!c.awaitingPin(),"combined: no access permission means attendance only, silently");
  o=c.authorized(CO,worker,at("2026-11-28T09:00:00"),5*S,Z,null,0); ok(o.kind==Rules.Kind.ENTRY&&o.reason.equals("fuera_de_horario")&&!c.awaitingPin(),"combined: outside the schedule the mark stands and the door is refused");
  o=c.authorized(CO,worker.withPin(null,null),fri9,6*S,Z,null,0); ok(o.kind==Rules.Kind.ENTRY&&o.reason.equals("sin_segundo_factor")&&!c.awaitingPin(),"combined: no PIN enrolled, no door");
  o=c.authorized(CO,worker.withPolicy(false,true,127,0,1440),fri9,7*S,Z,null,0); ok(o.type.equals("DENIED")&&o.reason.equals("usuario_inactivo"),"combined: inactive user gets nothing");
  ok(c.authorized(CO,null,fri9,7*S,Z,null,0).reason.equals("usuario_desconocido"),"combined: deleted user");
  c.authorized(CO,worker,fri9,10*S,Z,null,0); c.pin(worker,"9999",11*S); c.pin(worker,"9998",12*S); c.pin(worker,"9997",13*S);
  o=c.authorized(CO,worker,at("2026-11-27T17:00:00"),20*S,Z,Rules.Kind.ENTRY,fri9); ok(o.type.equals("COMBINED")&&o.kind==Rules.Kind.EXIT&&o.reason.equals("pin_bloqueado")&&!c.awaitingPin(),"combined: a locked PIN blocks the door, not the mark");
  ok(n.authorized(CO,worker.withPin(null,null),fri9,1*S,Z,null,0).reason.equals("ok"),"combined without second factor: door on rules alone");
  System.out.println("PASS desk");
 }}
