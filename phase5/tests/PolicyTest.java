package lab.gate;
public class PolicyTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 static Policy.Decision d(Policy.Mode m,double passive,Policy.Active act,Policy.IdState id){ return Policy.decide(m,true,true,passive,0.5,act,id,"Ana"); }
 public static void main(String[] a){
  // ATTENDANCE: quality+passive+identity all good -> AUTHORIZED
  Policy.Decision r=d(Policy.Mode.ATTENDANCE,0.95,Policy.Active.NOT_REQUIRED,Policy.IdState.OK);
  ok(r.status==Policy.Status.AUTHORIZED&&"Ana".equals(r.id),"attend ok");
  // KEY INVARIANT: good recognition cannot compensate a failed passive liveness
  ok(d(Policy.Mode.ATTENDANCE,0.10,Policy.Active.NOT_REQUIRED,Policy.IdState.OK).reason.equals("vida_pasiva")
     && d(Policy.Mode.ATTENDANCE,0.10,Policy.Active.NOT_REQUIRED,Policy.IdState.OK).status==Policy.Status.DENIED,"passive blocks");
  // ACCESS needs active liveness too
  ok(d(Policy.Mode.ACCESS,0.95,Policy.Active.PENDING,Policy.IdState.OK).status==Policy.Status.PENDING,"access pending challenge");
  ok(d(Policy.Mode.ACCESS,0.95,Policy.Active.FAILED,Policy.IdState.OK).reason.equals("vida_activa"),"access active fail");
  ok(d(Policy.Mode.ACCESS,0.95,Policy.Active.PASSED,Policy.IdState.OK).status==Policy.Status.AUTHORIZED,"access ok");
  // identity gates
  ok(d(Policy.Mode.ATTENDANCE,0.95,Policy.Active.NOT_REQUIRED,Policy.IdState.UNKNOWN).reason.equals("desconocido"),"unknown");
  ok(d(Policy.Mode.ATTENDANCE,0.95,Policy.Active.NOT_REQUIRED,Policy.IdState.AMBIGUOUS).reason.equals("ambiguo"),"ambig");
  ok(d(Policy.Mode.ATTENDANCE,0.95,Policy.Active.NOT_REQUIRED,Policy.IdState.NONE).status==Policy.Status.PENDING,"id pending");
  // LAB never authorizes even if everything is perfect
  ok(d(Policy.Mode.LAB,0.99,Policy.Active.PASSED,Policy.IdState.OK).status!=Policy.Status.AUTHORIZED,"lab no auth");
  // no-face / low quality -> pending, not denial
  ok(Policy.decide(Policy.Mode.ACCESS,false,true,0.99,0.5,Policy.Active.PASSED,Policy.IdState.OK,"x").status==Policy.Status.PENDING,"noface");
  // Gate: no duplicate authorization within cooldown; re-fires after; different id fires
  long S=1_000_000_000L; Gate g=new Gate(3*S);
  Policy.Decision auth=d(Policy.Mode.ACCESS,0.95,Policy.Active.PASSED,Policy.IdState.OK);
  ok(g.event(auth,1*S),"first fires"); ok(!g.event(auth,2*S),"dup suppressed"); ok(g.event(auth,5*S),"after cooldown");
  Policy.Decision other=Policy.decide(Policy.Mode.ACCESS,true,true,0.95,0.5,Policy.Active.PASSED,Policy.IdState.OK,"Otro");
  ok(g.event(other,5*S+1),"different id fires");
  ok(!g.event(d(Policy.Mode.ATTENDANCE,0.1,Policy.Active.NOT_REQUIRED,Policy.IdState.OK),9*S),"denied never fires");
  // in access mode an unrecognised face is rejected before any challenge is offered
  ok(d(Policy.Mode.ACCESS,0.95,Policy.Active.PENDING,Policy.IdState.UNKNOWN).reason.equals("desconocido"),"access unknown first");
  ok(d(Policy.Mode.ACCESS,0.95,Policy.Active.PENDING,Policy.IdState.AMBIGUOUS).reason.equals("ambiguo"),"access ambiguous first");
  ok(d(Policy.Mode.ACCESS,0.95,Policy.Active.PENDING,Policy.IdState.NONE).reason.equals("desafio"),"gesturing");
  System.out.println("PASS policy and gate");
 }}
