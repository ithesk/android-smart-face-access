package lab.gate;
import java.util.*;
// Guided enrollment, one person at a time: front, one side, the other side, front again.
// Why the turns: a printed photo or a phone screen cannot show both sides of a head, so the person is proved to be
// present while the samples are taken; and the frontal liveness check runs both before and after, from scratch.
// The side views are stored only if they still match the frontal face, so nobody else can slip into the record.
// Pure: it is fed one observation per frame and keeps no images.
final class Enroll {
 enum Step { FRONT, SIDE, OTHER_SIDE, FRONT_AGAIN }
 enum State { RUNNING, DONE, FAILED }
 static final double FRONT_YAW=Policy.FRONTAL_YAW, SIDE_MIN=15, SIDE_MAX=35, SAME=0.363, FRONT_SAME=0.5; // SAME: the recognition threshold
 static final long STEP_NS=20_000_000_000L; static final int TOTAL=5;
 // face: exactly one usable face. quality: also good enough for the liveness detector. passive: its raw score (NaN = not scored).
 static final class Frame { final boolean face, quality, pose; final double passive, yaw; final float[] emb;
  Frame(boolean face,boolean quality,double passive,boolean pose,double yaw,float[] emb){ this.face=face; this.quality=quality; this.passive=passive; this.pose=pose; this.yaw=yaw; this.emb=emb; } }
 private final double passiveThr; private final Window live=new Window(3); private final Continuity continuity=new Continuity(Challenge.MAX_GAP_NS);
 private long token=-1, stepStart=-1; private double sideSign;
 final List<float[]> samples=new ArrayList<>(); Step step=Step.FRONT; State state=State.RUNNING; String reason="";
 Enroll(double passiveThr){ this.passiveThr=passiveThr; }
 int progress(){ return samples.size(); }
 private State fail(String why){ samples.clear(); reason=why; return state=State.FAILED; }
 private void next(Step s,long now){ step=s; stepStart=now; live.reset(); }
 State feed(Frame f,long now){ if(state!=State.RUNNING) return state;
  if(stepStart<0) stepStart=now;
  long t=continuity.feed(f.face,now); if(f.face){ if(token<0) token=t; else if(t!=token) return fail("rostro_perdido"); }
  if(now-stepStart>STEP_NS) return fail("tiempo");
  if(!f.face||f.emb==null||!f.pose){ live.reset(); return state; } // an unknown pose is never assumed frontal or turned
  double a=Math.abs(f.yaw);
  if(step==Step.FRONT||step==Step.FRONT_AGAIN){
   if(a>FRONT_YAW||!f.quality){ live.reset(); return state; }
   double p=live.add(f.passive); if(Double.isNaN(p)) return state;
   if(p<passiveThr) return fail("vida_pasiva");
   if(!samples.isEmpty()&&Matcher.cosine(f.emb,samples.get(0))<FRONT_SAME) return fail("otra_persona");
   samples.add(f.emb);
   if(step==Step.FRONT_AGAIN) return state=State.DONE;
   if(samples.size()>=2) next(Step.SIDE,now);
   return state; }
  live.reset(); // turned: the liveness score is not evidence either way
  if(a<SIDE_MIN||a>SIDE_MAX) return state;
  if(step==Step.OTHER_SIDE&&Math.signum(f.yaw)==sideSign) return state;
  if(Matcher.cosine(f.emb,samples.get(0))<SAME) return state; // not recognisably the same face: not stored
  samples.add(f.emb);
  if(step==Step.SIDE){ sideSign=Math.signum(f.yaw); next(Step.OTHER_SIDE,now); } else next(Step.FRONT_AGAIN,now);
  return state; }
}
