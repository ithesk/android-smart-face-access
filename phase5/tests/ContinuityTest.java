package lab.gate;
import java.util.*;
public class ContinuityTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 public static void main(String[] a){
  // the continuity token survives a short absence and changes after a long one, by time not by frame count
  long ms=1_000_000L; Continuity c=new Continuity(1500*ms); long t=c.feed(true,0); ok(c.feed(true,200*ms)==t,"same");
  c.feed(false,400*ms); c.feed(false,1000*ms); ok(c.feed(true,1600*ms)==t,"1.4 s gap keeps token");
  c.feed(false,1800*ms); c.feed(false,3000*ms); ok(c.feed(true,3300*ms)!=t,"1.7 s gap changes token");
  ok(new Continuity(1500*ms).feed(false,0)==new Continuity(1500*ms).feed(false,9000*ms),"no face yet");
  // direction-agnostic turn and pool selection
  long T=1_000_000_000L;
  for(double y:new double[]{30,-30}){ Challenge ch=new Challenge(Arrays.asList(Challenge.Action.TURN_SIDE),9*T,0); ch.update(new Signal(true,1,true,false,0,0,y,0),T); ok(ch.state==Challenge.State.PASSED,"side "+y); }
  Challenge no=new Challenge(Arrays.asList(Challenge.Action.TURN_SIDE),9*T,0); no.update(new Signal(true,1,true,false,0,0,10,0),T); ok(no.state==Challenge.State.RUNNING,"small turn");
  List<Challenge.Action> pool=Arrays.asList(Challenge.Action.BLINK,Challenge.Action.SMILE,Challenge.Action.TURN_SIDE,Challenge.Action.LOOK_UP);
  for(int i=0;i<50;i++){ List<Challenge.Action> s=Challenge.select(new Random(i),2,pool); ok(s.size()==2&&new HashSet<>(s).size()==2&&pool.containsAll(s),"pool"); }
  // passive liveness is evaluated only with a known, frontal and still pose
  ok(Double.isNaN(Policy.passiveFor(0.99,false,0,0)),"unknown pose"); ok(Double.isNaN(Policy.passiveFor(0.99,true,37,0)),"turned"); ok(Double.isNaN(Policy.passiveFor(0.99,true,3,9)),"moving");
  ok(Policy.passiveFor(0.85,true,5,2)==0.85,"frontal and still");
  System.out.println("PASS continuity");
 }}
