package lab.active;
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
  Challenge c5=new Challenge(Arrays.asList(Challenge.Action.BLINK),9*T,0); c5.update(new Signal(false,1,true,false,0,0,0,0),1*T);
  ok(c5.reason.equals("continuidad"),"gone");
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
