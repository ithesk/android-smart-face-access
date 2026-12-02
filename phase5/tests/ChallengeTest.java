package lab.gate;
import java.util.*;
public class ChallengeTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 // helper frame: present,token,quality,passiveRisk,blink,smile,yaw,pitch
 static Signal s(long tok,double blink,double smile,double yaw,double pitch){ return new Signal(true,tok,true,false,blink,smile,yaw,pitch); }
 public static void main(String[] a){
  long T=1_000_000_000L; // 1s in ns
  // 1. secure selection: n distinct actions, deterministic for a seed, all valid
  List<Challenge.Action> x=Challenge.select(new Random(7),3); List<Challenge.Action> y=Challenge.select(new Random(7),3);
  ok(x.size()==3&&new HashSet<>(x).size()==3,"distinct3"); ok(x.equals(y),"deterministic");
  // 2. happy path single BLINK: baseline open then blink closed within time
  Challenge c=new Challenge(Arrays.asList(Challenge.Action.BLINK),5*T,0);
  c.update(s(1,0.05,0,0,0),1*T); ok(c.state==Challenge.State.RUNNING,"run"); c.update(s(1,0.9,0,0,0),2*T);
  ok(c.state==Challenge.State.PASSED,"blinkpass");
  // 3. timeout cancels
  Challenge c2=new Challenge(Arrays.asList(Challenge.Action.SMILE),2*T,0);
  c2.update(s(1,0,0.0,0,0),1*T); c2.update(s(1,0,0.0,0,0),4*T); ok(c2.state==Challenge.State.CANCELLED&&c2.reason.equals("tiempo"),"timeout");
  // 4. another person
  Challenge c3=new Challenge(Arrays.asList(Challenge.Action.BLINK),9*T,0); c3.update(s(1,0.05,0,0,0),1*T); c3.update(s(2,0.9,0,0,0),2*T);
  ok(c3.reason.equals("otra_persona"),"otra");
  // 5. passive risk
  Challenge c4=new Challenge(Arrays.asList(Challenge.Action.BLINK),9*T,0); c4.update(new Signal(true,1,true,true,0.9,0,0,0),1*T);
  ok(c4.reason.equals("riesgo_pasivo"),"riesgo");
  // 6. quality lost / face gone
  // a dropout of landmarks or quality shorter than MAX_GAP_NS is tolerated at any frame rate; a longer one cancels
  long ms=1_000_000L; Signal gone=new Signal(false,1,true,false,0,0,0,0), bad=new Signal(true,1,false,false,0,0,0,0);
  Challenge c5=new Challenge(Arrays.asList(Challenge.Action.BLINK),9*T,0); c5.update(s(1,0.05,0,0,0),100*ms);
  for(int i=1;i<=7;i++) c5.update(i%2==0?gone:bad,100*ms+i*200*ms); ok(c5.state==Challenge.State.RUNNING,"1.4 s dropout tolerated");
  c5.update(s(1,0.05,0,0,0),1600*ms); c5.update(s(1,0.9,0,0,0),1800*ms); ok(c5.state==Challenge.State.PASSED,"resumes after dropout");
  Challenge c5b=new Challenge(Arrays.asList(Challenge.Action.BLINK),9*T,0); c5b.update(s(1,0.05,0,0,0),100*ms); c5b.update(gone,900*ms); ok(c5b.state==Challenge.State.RUNNING,"still inside gap");
  c5b.update(bad,1700*ms); ok(c5b.reason.equals("continuidad"),"gone");
  // a dropout frame cannot complete a gesture, and the deadline still runs during it
  Challenge c5d=new Challenge(Arrays.asList(Challenge.Action.TURN_LEFT),1*T,0); c5d.update(new Signal(false,1,true,false,0,0,30,0),500*ms); ok(c5d.state==Challenge.State.RUNNING,"no progress without face");
  c5d.update(new Signal(false,1,true,false,0,0,30,0),1100*ms); ok(c5d.reason.equals("tiempo"),"deadline during dropout");
  // a gesture that builds up over several frames counts (device failure: smile reached 0.94 and timed out)
  Challenge g=new Challenge(Arrays.asList(Challenge.Action.SMILE,Challenge.Action.BLINK),9*T,0);
  for(double v:new double[]{0.10,0.35,0.45}) g.update(s(1,0,v,0,0),T); ok(g.index==0,"not yet"); g.update(s(1,0,0.94,0,0),2*T); ok(g.index==1,"gradual smile");
  for(double v:new double[]{0.20,0.40}) g.update(s(1,v,0,0,0),3*T); g.update(s(1,0.75,0,0,0),4*T); ok(g.state==Challenge.State.PASSED,"gradual blink");
  // but a gesture already held when it is requested does not count until it has been relaxed first
  Challenge hh=new Challenge(Arrays.asList(Challenge.Action.SMILE),9*T,0); hh.update(s(1,0,0.9,0,0),T); hh.update(s(1,0,0.95,0,0),2*T); ok(hh.state==Challenge.State.RUNNING,"held smile");
  hh.update(s(1,0,0.1,0,0),3*T); hh.update(s(1,0,0.4,0,0),4*T); hh.update(s(1,0,0.9,0,0),5*T); ok(hh.state==Challenge.State.PASSED,"relaxed then smiled");
  // a passed challenge is only usable for the same face and for a limited time
  ok(c.fresh(1,3*T,5*T)&&!c.fresh(2,3*T,5*T)&&!c.fresh(1,8*T,5*T)&&!c5b.fresh(1,3*T,5*T),"fresh");
  // 7. ordered two-step: smile first must NOT satisfy pending blink; then blink, then smile
  Challenge c6=new Challenge(Arrays.asList(Challenge.Action.BLINK,Challenge.Action.SMILE),20*T,0);
  c6.update(s(1,0.05,0.9,0,0),1*T); ok(c6.state==Challenge.State.RUNNING&&c6.index==0,"nobypass");
  c6.update(s(1,0.9,0.0,0,0),2*T); ok(c6.index==1,"advanced"); // blink done -> waiting smile
  c6.update(s(1,0.05,0.1,0,0),3*T); c6.update(s(1,0.05,0.9,0,0),4*T); ok(c6.state==Challenge.State.PASSED,"twostep");
  // 8. turn left threshold
  Challenge c7=new Challenge(Arrays.asList(Challenge.Action.TURN_LEFT),9*T,0); c7.update(s(1,0,0,30,0),1*T);
  ok(c7.state==Challenge.State.PASSED,"left");
  System.out.println("PASS challenge engine");
 }}
