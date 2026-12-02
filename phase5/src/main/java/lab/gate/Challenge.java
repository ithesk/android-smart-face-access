package lab.gate;
import java.util.*;
// Active-liveness challenge state machine. Pure and clock-injected (monotonic ns passed in).
// Movement alone is not authorization; this only tracks whether prompted gestures occur in order,
// after each prompt, from one continuous face, without passive risk.
final class Challenge {
 enum Action { BLINK, SMILE, TURN_LEFT, TURN_RIGHT, LOOK_UP, TURN_SIDE }
 enum State { RUNNING, PASSED, CANCELLED }
 static final double EYE=0.5, SMILE_ON=0.5, LOW=0.3, YAW=20, PITCH=15;
 static List<Action> select(Random rng,int n){ return select(rng,n,Arrays.asList(Action.BLINK,Action.SMILE,Action.TURN_LEFT,Action.TURN_RIGHT,Action.LOOK_UP)); }
 static List<Action> select(Random rng,int n,List<Action> pool){ List<Action> all=new ArrayList<>(pool); Collections.shuffle(all,rng); return new ArrayList<>(all.subList(0,Math.min(n,all.size()))); }
 final List<Action> actions; final long perTimeoutNs; State state=State.RUNNING; String reason=""; int index=0;
 private long promptNanos, token=Long.MIN_VALUE;
 Challenge(List<Action> actions,long perTimeoutNs,long startNanos){ this.actions=actions; this.perTimeoutNs=perTimeoutNs; this.promptNanos=startNanos; this.lastOkNanos=startNanos; }
 private long passedNanos, lastOkNanos; static final long MAX_GAP_NS=1_500_000_000L;
 private boolean armedBlink, armedSmile; // the relaxed state has been seen since this gesture was requested
 // A passed challenge may only be used for the same continuous face and for a limited time.
 boolean fresh(long tok,long now,long maxAgeNs){ return state==State.PASSED&&tok==token&&now-passedNanos<=maxAgeNs; }
 private void cancel(String r){ state=State.CANCELLED; reason=r; }
 void update(Signal s,long now){ if(state!=State.RUNNING) return;
  if(s.passiveRisk){ cancel("riesgo_pasivo"); return; }
  // Brief dropout of landmarks or quality: no progress, the deadline keeps running, a longer gap cancels.
  if(!s.present||!s.quality){ if(now-lastOkNanos>MAX_GAP_NS) cancel("continuidad"); else if(now-promptNanos>perTimeoutNs) cancel("tiempo"); return; }
  lastOkNanos=now;
  if(token==Long.MIN_VALUE) token=s.token; else if(s.token!=token){ cancel("otra_persona"); return; }
  Action act=actions.get(index); boolean done=false;
  switch(act){
   case BLINK: done=armedBlink&&s.blink>=EYE; break;   // relaxed after the prompt, then performed: may build up over frames
   case SMILE: done=armedSmile&&s.smile>=SMILE_ON; break;
   case TURN_LEFT: done=s.yaw>=YAW; break;
   case TURN_RIGHT: done=s.yaw<=-YAW; break;
   case LOOK_UP: done=s.pitch>=PITCH; break;
   case TURN_SIDE: done=Math.abs(s.yaw)>=YAW; break;
  }
  if(s.blink<LOW) armedBlink=true; if(s.smile<LOW) armedSmile=true;
  if(done){ index++; if(index>=actions.size()){ state=State.PASSED; passedNanos=now; } else { promptNanos=now; armedBlink=false; armedSmile=false; } return; }
  if(now-promptNanos>perTimeoutNs){ cancel("tiempo"); }
 }
}
