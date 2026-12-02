package lab.gate;
import java.util.*;
public class AdminTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 public static void main(String[] a){
  long S=1_000_000_000L;
  // --- administrator password: must be set before anything, weak ones refused
  AdminGate g=new AdminGate(); ok(!g.configured()&&!g.active(0),"starts unconfigured and locked");
  ok(g.login("whatever",0).equals("sin_configurar"),"no default password");
  ok(g.setup("corta","corta",0).equals("debil")&&g.setup("aaaaaaaa","aaaaaaaa",0).equals("debil")&&g.setup("12345678","12345678",0).equals("debil")&&g.setup("password","password",0).equals("debil"),"weak");
  ok(g.setup("Caoba-Lima-42","Caoba-Lima-43",0).equals("no_coinciden")&&!g.configured(),"mismatch");
  ok(g.setup("Caoba-Lima-42","Caoba-Lima-42",1*S).equals("ok")&&g.configured()&&g.active(2*S),"setup opens a session");
  ok(g.setup("Otra-Clave-99","Otra-Clave-99",3*S).equals("ya_configurado"),"setup cannot be repeated to take over");
  // --- session: closes on idle, explicit lock, activity extends it
  ok(g.active(100*S)&&!g.active(1*S+AdminGate.IDLE_NS+1),"idle timeout"); g.touch(100*S); ok(g.active(100*S+AdminGate.IDLE_NS-1),"touch extends");
  g.lock(); ok(!g.active(101*S),"lock");
  // --- login: wrong password counts down, then locks; the right one during the lock is refused
  ok(g.login("mala-clave-1",200*S).equals("incorrecta:4"),"4 left"); for(int i=3;i>=1;i--) ok(g.login("mala-clave-1",200*S).equals("incorrecta:"+i),i+" left");
  ok(g.login("mala-clave-1",201*S).equals("bloqueado")&&g.login("Caoba-Lima-42",202*S).equals("bloqueado")&&!g.active(202*S),"locked");
  ok(g.login("Caoba-Lima-42",201*S+AdminGate.LOCK_NS+S).equals("ok")&&g.active(201*S+AdminGate.LOCK_NS+2*S),"unlocks later");
  // --- change password needs the current one and an open session
  long t=1000*S; g.login("Caoba-Lima-42",t);
  ok(g.change("mala","Nueva-Clave-77","Nueva-Clave-77",t).equals("incorrecta")&&g.change("Caoba-Lima-42","corta","corta",t).equals("debil")&&g.change("Caoba-Lima-42","Nueva-Clave-77","Nueva-Clave-78",t).equals("no_coinciden"),"change refusals");
  ok(g.change("Caoba-Lima-42","Nueva-Clave-77","Nueva-Clave-77",t).equals("ok"),"changed"); g.lock();
  ok(g.login("Caoba-Lima-42",t+S).startsWith("incorrecta")&&g.login("Nueva-Clave-77",t+2*S).equals("ok"),"old password dead");
  g.lock(); ok(g.change("Nueva-Clave-77","Tercera-Clave-1","Tercera-Clave-1",t+3*S).equals("sin_sesion"),"no session no change");
  // --- persistence: only salt and hash, failures survive a restart
  byte[] blob=g.export(); ok(!new String(blob,java.nio.charset.StandardCharsets.ISO_8859_1).contains("Nueva-Clave-77"),"no plaintext");
  AdminGate h=AdminGate.restore(blob); ok(h.configured()&&!h.active(0)&&h.login("Nueva-Clave-77",5*S).equals("ok"),"restore");
  AdminGate f=new AdminGate(); f.setup("Caoba-Lima-42","Caoba-Lima-42",0); f.lock(); for(int i=0;i<3;i++) f.login("x-incorrecta",S);
  AdminGate f2=AdminGate.restore(f.export()); ok(f2.login("x-incorrecta",2*S).equals("incorrecta:1")&&f2.login("x-incorrecta",3*S).equals("bloqueado"),"failures persist across restart");
  try{ AdminGate.restore(new byte[]{1,2,3}); ok(false,"corrupt must throw"); }catch(RuntimeException expected){}
  ok(!AdminGate.restore(new AdminGate().export()).configured(),"empty round trip");
  // --- audit chain: each entry commits to the previous one; edits, deletions and reordering are detected
  List<AuditChain.Entry> log=new ArrayList<>(); String prev=AuditChain.GENESIS;
  String[][] ev={{"admin_setup","",""},{"user_edit","uuid-1","acceso: no→sí"},{"pin_set","uuid-1",""},{"settings","","require_pin: sí→no"}};
  for(int i=0;i<ev.length;i++){ AuditChain.Entry e=AuditChain.next(prev,1000+i,ev[i][0],ev[i][1],ev[i][2]); log.add(e); prev=e.hash; }
  ok(AuditChain.verify(log)==-1&&log.get(0).prevHash.equals(AuditChain.GENESIS)&&log.get(1).prevHash.equals(log.get(0).hash)&&log.get(0).hash.length()==64,"valid chain");
  List<AuditChain.Entry> edited=new ArrayList<>(log); AuditChain.Entry x=log.get(1); edited.set(1,new AuditChain.Entry(x.epochMs,x.action,x.target,"acceso: sí→no",x.prevHash,x.hash)); ok(AuditChain.verify(edited)==1,"edit detected");
  List<AuditChain.Entry> removed=new ArrayList<>(log); removed.remove(2); ok(AuditChain.verify(removed)==2,"deletion detected");
  List<AuditChain.Entry> swapped=new ArrayList<>(log); Collections.swap(swapped,1,2); ok(AuditChain.verify(swapped)==1,"reorder detected");
  ok(!AuditChain.next(prev,1,"a","bc","").hash.equals(AuditChain.next(prev,1,"ab","c","").hash),"field boundaries are unambiguous");
  ok(AuditChain.verify(new ArrayList<>())==-1,"empty ok");
  // --- face position hint: no left/right (the preview is mirrored), only what the person can act on
  ok(Guide.hint(0,0,0,0,480,640)==Guide.Hint.NONE,"no face"); ok(Guide.hint(140,220,200,200,480,640)==Guide.Hint.OK,"centred");
  ok(Guide.hint(200,280,80,80,480,640)==Guide.Hint.CLOSER,"small"); ok(Guide.hint(20,60,440,520,480,640)==Guide.Hint.FARTHER,"too close");
  ok(Guide.hint(0,220,200,200,480,640)==Guide.Hint.CENTRE&&Guide.hint(140,0,200,200,480,640)==Guide.Hint.CENTRE,"off centre");
  // --- kiosk: wanting it is not having it
  ok(KioskRule.state(false,true)==KioskRule.State.OFF&&KioskRule.state(false,false)==KioskRule.State.OFF&&KioskRule.state(true,false)==KioskRule.State.NEEDS_OWNER&&KioskRule.state(true,true)==KioskRule.State.ON,"kiosk state");
  System.out.println("PASS admin");
 }}
