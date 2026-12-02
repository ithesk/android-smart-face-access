package lab.gate;
public class SessionTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 static final long S=1_000_000_000L;
 static Policy.Decision auth(String id){ return new Policy.Decision(Policy.Status.AUTHORIZED,"ok",id); }
 static Policy.Decision pend(String r){ return new Policy.Decision(Policy.Status.PENDING,r,null); }
 static Policy.Decision deny(String r){ return new Policy.Decision(Policy.Status.DENIED,r,null); }
 public static void main(String[] a){
  // inconclusive passive liveness (NaN) must never authorize
  Policy.Decision nan=Policy.decide(Policy.Mode.ATTENDANCE,true,true,Double.NaN,0.5,Policy.Active.NOT_REQUIRED,Policy.IdState.OK,"A");
  ok(nan.status==Policy.Status.PENDING&&nan.reason.equals("vida_pasiva_pendiente"),"NaN passive pending");
  // authorization needs an unbroken streak of the same identity
  Session s=new Session(3,2*S,new Gate(10*S)); long t=0;
  ok(s.feed(auth("A"),t+=1)==Session.State.IDENTITY_MATCHING&&!s.fired,"1/3");
  ok(s.feed(auth("A"),t+=1)==Session.State.IDENTITY_MATCHING,"2/3");
  ok(s.feed(auth("A"),t+=1)==Session.State.AUTHORIZED&&s.fired&&"A".equals(s.id),"3/3 fires");
  // held result: frames during the hold neither change state nor fire again
  ok(s.feed(deny("vida_pasiva"),t+=1)==Session.State.AUTHORIZED&&!s.fired,"hold ignores frames");
  // after the hold, same identity inside the gate cooldown is not authorized twice
  t+=3*S; s.feed(auth("A"),t+=1); s.feed(auth("A"),t+=1);
  ok(s.feed(auth("A"),t+=1)==Session.State.COOLDOWN&&!s.fired,"no duplicate authorization");
  // an interruption or an identity switch restarts the streak
  Session b=new Session(3,2*S,new Gate(10*S)); t=0;
  b.feed(auth("A"),t+=1); b.feed(auth("A"),t+=1); b.feed(pend("sin_rostro"),t+=1); b.feed(auth("A"),t+=1);
  ok(b.feed(auth("A"),t+=1)==Session.State.IDENTITY_MATCHING,"interrupted streak");
  ok(b.feed(auth("B"),t+=1)==Session.State.IDENTITY_MATCHING&&b.feed(auth("B"),t+=1)==Session.State.IDENTITY_MATCHING,"switch restarts");
  // a liveness failure denies immediately and latches; later good frames cannot rescue the session
  Session c=new Session(3,2*S,new Gate(10*S)); t=0;
  c.feed(auth("A"),t+=1); c.feed(auth("A"),t+=1);
  ok(c.feed(deny("vida_pasiva"),t+=1)==Session.State.DENIED&&c.reason.equals("vida_pasiva"),"passive denies now");
  ok(c.feed(auth("A"),t+=1)==Session.State.DENIED&&!c.fired,"latched");
  t+=3*S; ok(c.feed(auth("A"),t+=1)==Session.State.IDENTITY_MATCHING,"fresh streak after hold");
  ok(new Session(3,2*S,new Gate(10*S)).feed(deny("vida_activa"),1)==Session.State.DENIED,"active denies now");
  // identity rejections need the same streak before latching a denial
  Session d=new Session(3,2*S,new Gate(10*S)); t=0;
  ok(d.feed(deny("desconocido"),t+=1)==Session.State.IDENTITY_MATCHING,"one unknown frame");
  d.feed(deny("desconocido"),t+=1); ok(d.feed(deny("desconocido"),t+=1)==Session.State.DENIED&&d.reason.equals("desconocido"),"unknown denied");
  // pending reasons map to pipeline states
  Session e=new Session(3,2*S,new Gate(10*S));
  ok(e.feed(pend("sin_rostro"),1)==Session.State.IDLE,"idle"); ok(e.feed(pend("calidad"),2)==Session.State.QUALITY_CHECK,"quality");
  ok(e.feed(pend("vida_pasiva_pendiente"),3)==Session.State.PASSIVE_LIVENESS,"passive"); ok(e.feed(pend("desafio"),4)==Session.State.ACTIVE_CHALLENGE,"active");
  ok(e.feed(pend("identificando"),5)==Session.State.IDENTITY_MATCHING,"matching"); ok(e.feed(pend("laboratorio"),6)==Session.State.IDLE,"lab");
  // an error never authorizes and clears progress
  Session f=new Session(2,2*S,new Gate(10*S)); f.feed(auth("A"),1);
  ok(f.error(2)==Session.State.ERROR&&!f.fired,"error"); ok(f.feed(auth("A"),3*S)==Session.State.IDENTITY_MATCHING,"progress cleared");
  System.out.println("PASS session");
 }}
