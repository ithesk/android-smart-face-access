package lab.gate;
import java.util.List; import java.util.function.Supplier;
// Per-frame orchestration of passive liveness, active challenge, identity, policy and session.
// Pure: detectors are injected as suppliers and are only invoked when their result is needed.
final class Flow {
 static final double PASSIVE_THR=0.915; static final int STREAK=3;
 static final long HOLD_NS=3_000_000_000L, GATE_NS=10_000_000_000L, ACTION_NS=6_000_000_000L, PASS_VALID_NS=5_000_000_000L;
 static final class Obs { final int faces; final boolean quality; final double passiveRaw; // faces: detector count; passiveRaw: NaN unless exactly one face was scored
  Obs(int faces,boolean quality,double passiveRaw){ this.faces=faces; this.quality=quality; this.passiveRaw=passiveRaw; } }
 static final class Id { final Policy.IdState state; final String id; final double sim; Id(Policy.IdState s,String id,double sim){ state=s; this.id=id; this.sim=sim; } }
 // Laboratory only: which layers take part in the hypothetical decision. Ignored in every other mode.
 static final class Lab { boolean passive=true, active=true, identity=true; }
 interface Chooser { List<Challenge.Action> pick(); }
 private static final Policy.Decision LAB_PENDING=new Policy.Decision(Policy.Status.PENDING,"laboratorio",null);
 private final Chooser chooser; private final Window passive=new Window(3); private final Continuity continuity=new Continuity(Challenge.MAX_GAP_NS); private String boundUid;
 final Session session=new Session(STREAK,HOLD_NS,new Gate(GATE_NS)); final Lab lab=new Lab(); Challenge challenge; private long token=1, escalatedToken; private double lastYaw=Double.NaN; private boolean escalated;
 // Attendance asks for a gesture when passive liveness passes but stays below this level. 0 disables it.
 double doubtPassive=0.97;
 // Combined mode: who the door would open for right now. They get the access-level check (gestures); everyone else
 // is checked as in attendance. Strict until the caller says otherwise.
 java.util.function.Predicate<String> door=uid->true;
 // results of the last frame, for display and logging
 double pMean=Double.NaN, sim=Double.NaN, yaw=Double.NaN; boolean poseKnown, started; String prompt, ended, challengeState="none"; int endedIndex; Signal lastSignal; Session.State state=Session.State.IDLE;
 Policy.Decision labDecision=LAB_PENDING; // what the selected layers would decide; never acted upon
 Flow(Chooser chooser){ this.chooser=chooser; }
 // Always first: updates continuity and the passive window. Returns the passive decision value (NaN = none yet).
 double observe(Obs o,long now){ token=continuity.feed(o.faces>=1,now); pMean=passive.add(o.faces==1?o.passiveRaw:Double.NaN); return pMean; }
 Session.State error(long now){ challenge=null; escalated=false; return state=session.error(now); }
 Session.State step(Policy.Mode m,Obs o,Supplier<Signal> pose,Supplier<Id> identity,long now){
  started=false; ended=null; prompt=null; lastSignal=null; poseKnown=false; yaw=Double.NaN; sim=Double.NaN; labDecision=LAB_PENDING;
  boolean isLab=m==Policy.Mode.LAB, noPassive=isLab&&!lab.passive;
  // identity first (skipped while gesturing): a challenge is only offered to a recognised face and stays bound to it
  Policy.IdState ids=Policy.IdState.NONE; String uid=null;
  if(o.quality&&!(challenge!=null&&challenge.state==Challenge.State.RUNNING)){
   if(isLab&&!lab.identity){ ids=Policy.IdState.OK; uid="sin_identidad"; } else { Id r=identity.get(); ids=r.state; uid=r.id; sim=r.sim; } }
  double p=noPassive?(o.faces==1?1.0:Double.NaN):pMean;
  // which rule set applies to this frame
  Policy.Mode pm=m;
  if(isLab) pm=lab.active?Policy.Mode.ACCESS:Policy.Mode.ATTENDANCE;
  else if(m==Policy.Mode.ATTENDANCE||m==Policy.Mode.COMBINED){ if(escalated&&token!=escalatedToken) escalated=false; // that person left
   boolean doubt=doubtPassive>0&&ids==Policy.IdState.OK&&!Double.isNaN(p)&&p>=PASSIVE_THR&&p<doubtPassive, candidate=m==Policy.Mode.COMBINED&&ids==Policy.IdState.OK&&door.test(uid);
   if(!escalated&&(doubt||candidate)){ escalated=true; escalatedToken=token; }
   pm=escalated?Policy.Mode.ACCESS:Policy.Mode.ATTENDANCE; }
  else escalated=false;
  Policy.Active act=Policy.Active.NOT_REQUIRED; boolean liveOk=!Double.isNaN(p)&&p>=PASSIVE_THR;
  if(pm!=Policy.Mode.ACCESS||challenge==null) lastYaw=Double.NaN;
  if(pm!=Policy.Mode.ACCESS) challenge=null; else {
   if(challenge!=null&&challenge.state==Challenge.State.PASSED&&!challenge.fresh(token,now,PASS_VALID_NS)) challenge=null; // expired or another face
   if(challenge!=null&&challenge.state==Challenge.State.PASSED&&ids==Policy.IdState.OK&&!uid.equals(boundUid)) challenge=null; // the gestures belong to someone else
   if(challenge==null&&o.quality&&liveOk&&ids==Policy.IdState.OK&&!session.holding(now)){ challenge=new Challenge(chooser.pick(),ACTION_NS,now); boundUid=uid; started=true; }
   act=Policy.Active.PENDING;
   if(challenge!=null){ Signal raw=pose.get(); poseKnown=raw.present; yaw=raw.present?raw.yaw:Double.NaN;
    double dYaw=raw.present&&!Double.isNaN(lastYaw)?Math.abs(raw.yaw-lastYaw):0; lastYaw=yaw;
    // Passive liveness is only evaluated on a known, frontal, still pose. Otherwise it is "not evaluated"
    // (never "passed") and has to be proved again. A window that is merely filling is left alone.
    if(Double.isNaN(Policy.passiveFor(1.0,raw.present,Math.abs(raw.yaw),dYaw))){ passive.reset(); pMean=Double.NaN; }
    if(!noPassive) p=pMean;
    if(challenge.state==Challenge.State.RUNNING){ lastSignal=new Signal(raw.present,token,o.quality,!Double.isNaN(p)&&p<PASSIVE_THR,raw.blink,raw.smile,raw.yaw,raw.pitch);
     challenge.update(lastSignal,now);
     if(challenge.state!=Challenge.State.RUNNING){ ended=challenge.state==Challenge.State.PASSED?"superado":challenge.reason; endedIndex=challenge.index; passive.reset(); pMean=Double.NaN; if(!noPassive) p=pMean; } } // liveness is re-proved after the gestures
    if(challenge.state==Challenge.State.PASSED) act=Policy.Active.PASSED; else if(challenge.state==Challenge.State.CANCELLED) act=Policy.Active.FAILED; else prompt=challenge.actions.get(challenge.index).name(); } }
  Policy.Decision d=Policy.decide(pm,o.faces>=1,o.quality,p,PASSIVE_THR,act,ids,uid);
  if(isLab){ labDecision=d; state=session.feed(LAB_PENDING,now); challengeState=challenge==null?"none":challenge.state.name();
   if(challenge!=null&&challenge.state==Challenge.State.CANCELLED) challenge=null; return state; } // observation only: nothing reaches the session
  state=session.feed(d,now);
  if(challenge!=null&&challenge.state==Challenge.State.RUNNING&&state==Session.State.DENIED){ ended="sesion_"+session.reason; endedIndex=challenge.index; }
  challengeState=challenge==null?"none":challenge.state.name();
  if(session.holding(now)){ challenge=null; escalated=false; }
  return state; }
}
