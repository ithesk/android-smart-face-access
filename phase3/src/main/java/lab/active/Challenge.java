package lab.active;
import java.util.*;
// Active-liveness challenge state machine. Pure and clock-injected (monotonic ns passed in).
// Movement alone is not authorization; this only tracks whether prompted gestures occur in order,
// after each prompt, from one continuous face, without passive risk.
final class Challenge {
 enum Action { BLINK, SMILE, TURN_LEFT, TURN_RIGHT, LOOK_UP }
 enum State { RUNNING, PASSED, CANCELLED }
 static final double EYE=0.5, SMILE_ON=0.5, LOW=0.3, YAW=20, PITCH=15;
 static List<Action> select(Random rng,int n){ List<Action> all=new ArrayList<>(Arrays.asList(Action.values())); Collections.shuffle(all,rng); return new ArrayList<>(all.subList(0,Math.min(n,all.size()))); }
 final List<Action> actions; final long perTimeoutNs; State state=State.RUNNING; String reason=""; int index=0;
 private long promptNanos, token=Long.MIN_VALUE; private double prevBlink=-1,prevSmile=-1;
 Challenge(List<Action> actions,long perTimeoutNs,long startNanos){ this.actions=actions; this.perTimeoutNs=perTimeoutNs; this.promptNanos=startNanos; }
 private void cancel(String r){ state=State.CANCELLED; reason=r; }
 void update(Signal s,long now){ if(state!=State.RUNNING) return;
  if(!s.present||!s.quality){ cancel("continuidad"); return; }
  if(s.passiveRisk){ cancel("riesgo_pasivo"); return; }
  if(token==Long.MIN_VALUE) token=s.token; else if(s.token!=token){ cancel("otra_persona"); return; }
  Action act=actions.get(index); boolean done=false;
  switch(act){
   case BLINK: done=prevBlink>=0&&prevBlink<LOW&&s.blink>=EYE; break;
   case SMILE: done=prevSmile>=0&&prevSmile<LOW&&s.smile>=SMILE_ON; break;
   case TURN_LEFT: done=s.yaw>=YAW; break;
   case TURN_RIGHT: done=s.yaw<=-YAW; break;
   case LOOK_UP: done=s.pitch>=PITCH; break;
  }
  prevBlink=s.blink; prevSmile=s.smile;
  if(done){ index++; if(index>=actions.size()){ state=State.PASSED; } else { promptNanos=now; prevBlink=-1; prevSmile=-1; } return; }
  if(now-promptNanos>perTimeoutNs){ cancel("tiempo"); }
 }
}
