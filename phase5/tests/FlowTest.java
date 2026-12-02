package lab.gate;
import java.util.*; import java.util.function.Supplier;
// Replays whole frame sequences through the orchestration, including the failures seen on the device.
public class FlowTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 static final long F=300_000_000L; // ~3.3 FPS
 long now=0; int idCalls=0; final Flow flow; final List<Session.State> seen=new ArrayList<>();
 FlowTest(Challenge.Action... acts){ flow=new Flow(()->Arrays.asList(acts)); }
 static Signal pose(boolean present,double yaw,double blink,double smile,double pitch){ return new Signal(present,0,true,false,blink,smile,yaw,pitch); }
 // one frame: faces, quality, passive raw score, pose, identity
 Session.State f(Policy.Mode m,int faces,boolean q,double p,Signal ps,Policy.IdState ids,String id){ now+=F; Flow.Obs o=new Flow.Obs(faces,q,p); flow.observe(o,now);
  Supplier<Flow.Id> idf=()->{ idCalls++; return new Flow.Id(ids,ids==Policy.IdState.OK?id:null,0.8); };
  Session.State s=flow.step(m,o,()->ps,idf,now); seen.add(s); return s; }
 Session.State front(Policy.Mode m,double p,String id){ return f(m,1,true,p,pose(true,0,0.05,0.05,0),Policy.IdState.OK,id); }
 boolean ever(Session.State s){ return seen.contains(s); }
 public static void main(String[] a){
  Policy.Mode AT=Policy.Mode.ATTENDANCE, AC=Policy.Mode.ACCESS, CO=Policy.Mode.COMBINED;
  // C1 combined, someone who only marks attendance: same as attendance, no gestures
  FlowTest c=new FlowTest(Challenge.Action.BLINK); c.flow.door=uid->false; Session.State cs=null; for(int i=0;i<5;i++) cs=c.front(CO,0.99,"A");
  ok(cs==Session.State.AUTHORIZED&&c.flow.challenge==null,"C1 attendance-only person is not challenged");
  // C2 combined, someone the door would open for: the access-level check applies, a face alone never authorizes
  c=new FlowTest(Challenge.Action.BLINK); c.flow.door=uid->uid.equals("A"); for(int i=0;i<12;i++) c.front(CO,0.99,"A");
  ok(!c.ever(Session.State.AUTHORIZED)&&c.flow.challenge!=null,"C2 door candidate must pass the gesture");
  c=new FlowTest(Challenge.Action.BLINK); c.flow.door=uid->true; for(int i=0;i<4;i++) c.front(CO,0.99,"A"); c.f(CO,1,true,0.99,pose(true,0,0.9,0,0),Policy.IdState.OK,"A");
  ok(c.flow.challenge!=null&&c.flow.challenge.state==Challenge.State.PASSED,"C2 gesture passed"); cs=null; for(int i=0;i<6&&cs!=Session.State.AUTHORIZED;i++) cs=c.front(CO,0.99,"A"); ok(cs==Session.State.AUTHORIZED,"C2 authorized after the gesture");
  // C3 combined, a screen: denied whoever it shows
  c=new FlowTest(Challenge.Action.BLINK); c.flow.door=uid->true; for(int i=0;i<30;i++) c.front(CO,0.05,"A"); ok(c.ever(Session.State.DENIED)&&!c.ever(Session.State.AUTHORIZED),"C3 screen denied");
  // C4 combined, by default everyone is treated as a door candidate (the strict side)
  c=new FlowTest(Challenge.Action.BLINK); for(int i=0;i<12;i++) c.front(CO,0.99,"A"); ok(!c.ever(Session.State.AUTHORIZED),"C4 strict by default");
  // S1 attendance, genuine: authorized once the passive window and the streak are complete
  FlowTest t=new FlowTest(); for(int i=0;i<4;i++) ok(t.front(AT,0.99,"A")!=Session.State.AUTHORIZED,"S1 too early "+i);
  ok(t.front(AT,0.99,"A")==Session.State.AUTHORIZED,"S1 authorized");
  // S2 attendance, screen of an enrolled face: recognised but never authorized
  t=new FlowTest(); for(int i=0;i<30;i++) t.front(AT,0.05,"A"); ok(t.ever(Session.State.DENIED)&&!t.ever(Session.State.AUTHORIZED),"S2 screen denied");
  // S3 access, genuine, replaying the device failures: low passive while turned, pose lost, a blurred frame
  t=new FlowTest(Challenge.Action.TURN_SIDE,Challenge.Action.BLINK); for(int i=0;i<3;i++) t.front(AC,0.99,"A");
  ok(t.flow.challenge!=null&&t.flow.prompt!=null,"S3 challenge started"); int before=t.idCalls;
  t.f(AC,1,true,0.90,pose(true,-15,0.05,0,0),Policy.IdState.OK,"A");   // moving
  t.f(AC,1,true,0.40,pose(true,-37,0.05,0,0),Policy.IdState.OK,"A");   // turned: passive low is not evidence
  t.f(AC,1,true,0.30,pose(false,0,0,0,0),Policy.IdState.OK,"A");       // landmarks lost at the extreme
  t.f(AC,0,false,Double.NaN,pose(false,0,0,0,0),Policy.IdState.OK,"A"); // one blurred frame, every detector lost it
  t.f(AC,1,true,0.60,pose(true,-12,0.05,0,0),Policy.IdState.OK,"A");   // coming back, still moving
  ok(!t.ever(Session.State.DENIED),"S3 no denial while turning"); ok(t.flow.challenge!=null&&t.flow.challenge.index==1,"S3 turn counted");
  t.front(AC,0.99,"A"); ok(t.idCalls==before,"S3 identity skipped while gesturing");
  t.f(AC,1,true,0.99,pose(true,0,0.9,0,0),Policy.IdState.OK,"A"); // blink
  ok(t.flow.challenge!=null&&t.flow.challenge.state==Challenge.State.PASSED,"S3 challenge passed");
  Session.State s=null; for(int i=0;i<6&&s!=Session.State.AUTHORIZED;i++) s=t.front(AC,0.99,"A");
  ok(s==Session.State.AUTHORIZED&&!t.ever(Session.State.DENIED),"S3 authorized after returning frontal");
  // S4 access: gestures passed, then the frontal still frames fail passive liveness -> denied
  t=new FlowTest(Challenge.Action.BLINK); for(int i=0;i<3;i++) t.front(AC,0.99,"A"); t.front(AC,0.99,"A"); t.f(AC,1,true,0.99,pose(true,0,0.9,0,0),Policy.IdState.OK,"A");
  ok(t.flow.challenge.state==Challenge.State.PASSED,"S4 passed"); for(int i=0;i<8;i++) t.front(AC,0.20,"A");
  ok(t.ever(Session.State.DENIED)&&!t.ever(Session.State.AUTHORIZED),"S4 passive after gestures still decides");
  // S5 access: a passed challenge cannot be inherited by a different face
  t=new FlowTest(Challenge.Action.BLINK); for(int i=0;i<4;i++) t.front(AC,0.99,"A"); t.f(AC,1,true,0.99,pose(true,0,0.9,0,0),Policy.IdState.OK,"A");
  for(int i=0;i<2;i++) t.f(AC,0,false,Double.NaN,pose(false,0,0,0,0),Policy.IdState.NONE,null); // 0.6 s: inside the tolerated gap
  for(int i=0;i<5;i++) t.front(AC,0.99,"B"); ok(!t.ever(Session.State.AUTHORIZED),"S5 another identity cannot use A's gestures");
  // S5b the same after a long absence
  t=new FlowTest(Challenge.Action.BLINK); for(int i=0;i<4;i++) t.front(AC,0.99,"A"); t.f(AC,1,true,0.99,pose(true,0,0.9,0,0),Policy.IdState.OK,"A");
  for(int i=0;i<8;i++) t.f(AC,0,false,Double.NaN,pose(false,0,0,0,0),Policy.IdState.NONE,null);
  for(int i=0;i<5;i++) t.front(AC,0.99,"B"); ok(!t.ever(Session.State.AUTHORIZED),"S5b new face needs its own challenge");
  // S13 an unknown live person gets no challenge and is denied
  t=new FlowTest(Challenge.Action.BLINK); for(int i=0;i<8;i++) t.f(AC,1,true,0.99,pose(true,0,0.05,0,0),Policy.IdState.UNKNOWN,null);
  ok(t.ever(Session.State.DENIED)&&!t.ever(Session.State.ACTIVE_CHALLENGE)&&t.flow.challenge==null,"S13 unknown: no challenge");
  // S14 device failure: detectors lose a turned head for ~1.2 s at 5 FPS, then the person comes back and finishes
  t=new FlowTest(Challenge.Action.TURN_SIDE,Challenge.Action.SMILE); for(int i=0;i<3;i++) t.front(AC,0.99,"A");
  t.f(AC,1,true,0.90,pose(true,27,0.05,0,0),Policy.IdState.OK,"A"); ok(t.flow.challenge.index==1,"S14 turn counted");
  for(int i=0;i<4;i++) t.f(AC,0,false,Double.NaN,pose(false,0,0,0,0),Policy.IdState.OK,"A");
  ok(t.flow.challenge!=null&&t.flow.challenge.state==Challenge.State.RUNNING&&!t.ever(Session.State.DENIED),"S14 survives the gap");
  for(double v:new double[]{0.1,0.4,0.9}) t.f(AC,1,true,0.99,pose(true,0,0.05,v,0),Policy.IdState.OK,"A");
  Session.State s14=null; for(int i=0;i<6&&s14!=Session.State.AUTHORIZED;i++) s14=t.front(AC,0.99,"A"); ok(s14==Session.State.AUTHORIZED,"S14 authorized");
  // S6 access: a passed challenge expires
  t=new FlowTest(Challenge.Action.BLINK); for(int i=0;i<4;i++) t.front(AC,0.99,"A"); t.f(AC,1,true,0.99,pose(true,0,0.9,0,0),Policy.IdState.OK,"A");
  for(int i=0;i<20;i++) t.f(AC,1,true,0.99,pose(true,0,0.05,0,0),Policy.IdState.NONE,null);
  for(int i=0;i<2;i++) t.front(AC,0.99,"A"); ok(!t.ever(Session.State.AUTHORIZED),"S6 expired pass");
  // S7 access: frontal, still, low passive during the challenge cancels and denies
  t=new FlowTest(Challenge.Action.SMILE); for(int i=0;i<3;i++) t.front(AC,0.99,"A"); for(int i=0;i<4;i++) t.front(AC,0.10,"A");
  ok(t.ever(Session.State.DENIED)&&!t.ever(Session.State.AUTHORIZED),"S7 risk during challenge");
  // S8 lab never authorizes; S9 access without gestures never authorizes
  t=new FlowTest(Challenge.Action.SMILE); for(int i=0;i<20;i++) t.front(Policy.Mode.LAB,0.99,"A"); ok(!t.ever(Session.State.AUTHORIZED),"S8 lab");
  t=new FlowTest(Challenge.Action.SMILE); for(int i=0;i<15;i++) t.front(AC,0.99,"A"); ok(!t.ever(Session.State.AUTHORIZED),"S9 no gesture no access");
  // S10 the passive window must be able to fill while a challenge is active (regression)
  t=new FlowTest(Challenge.Action.BLINK); for(int i=0;i<3;i++) t.front(AC,0.99,"A"); t.front(AC,0.99,"A"); ok(!Double.isNaN(t.flow.pMean),"S10 window fills");
  // S11 frames without a known pose must not feed the passive decision (device failure: "riesgo_pasivo" with landmarks lost)
  t=new FlowTest(Challenge.Action.TURN_SIDE,Challenge.Action.BLINK); for(int i=0;i<3;i++) t.front(AC,0.99,"A");
  t.f(AC,1,true,0.20,pose(false,0,0,0,0),Policy.IdState.OK,"A"); t.f(AC,1,true,0.20,pose(false,0,0,0,0),Policy.IdState.OK,"A"); t.front(AC,0.99,"A");
  ok(!t.ever(Session.State.DENIED)&&t.flow.challenge!=null&&t.flow.challenge.state==Challenge.State.RUNNING,"S11 unknown pose not evaluated");
  // S12 a head that is still moving (inside the frontal range) is not evaluated either
  t=new FlowTest(Challenge.Action.TURN_SIDE,Challenge.Action.BLINK); for(int i=0;i<3;i++) t.front(AC,0.99,"A");
  for(double y:new double[]{8,0,8,0}) t.f(AC,1,true,0.50,pose(true,y,0.05,0,0),Policy.IdState.OK,"A");
  ok(!t.ever(Session.State.DENIED),"S12 moving head not evaluated");
  // S15 attendance with doubtful liveness (above the threshold, below the doubt level) escalates to a challenge
  t=new FlowTest(Challenge.Action.BLINK); t.flow.doubtPassive=0.97; for(int i=0;i<10;i++) t.front(AT,0.95,"A");
  ok(!t.ever(Session.State.AUTHORIZED)&&t.ever(Session.State.ACTIVE_CHALLENGE)&&t.flow.prompt!=null,"S15 doubt asks for a gesture");
  t.f(AT,1,true,0.95,pose(true,0,0.9,0,0),Policy.IdState.OK,"A"); Session.State s15=null; for(int i=0;i<6&&s15!=Session.State.AUTHORIZED;i++) s15=t.front(AT,0.95,"A");
  ok(s15==Session.State.AUTHORIZED,"S15 authorized after the gesture");
  // S16 the escalation does not leak into the next person
  for(int i=0;i<12;i++) t.f(AT,0,false,Double.NaN,pose(false,0,0,0,0),Policy.IdState.NONE,null); t.now+=20_000_000_000L; t.seen.clear();
  Session.State s16=null; for(int i=0;i<6&&s16!=Session.State.AUTHORIZED;i++) s16=t.front(AT,0.99,"B"); ok(s16==Session.State.AUTHORIZED&&!t.ever(Session.State.ACTIVE_CHALLENGE),"S16 clear liveness needs no gesture");
  // S17 with the doubt level disabled attendance never asks for gestures
  t=new FlowTest(Challenge.Action.BLINK); t.flow.doubtPassive=0; Session.State s17=null; for(int i=0;i<6&&s17!=Session.State.AUTHORIZED;i++) s17=t.front(AT,0.95,"A"); ok(s17==Session.State.AUTHORIZED,"S17 disabled");
  // S18 lab mode reports what the selected layers would decide, and still never authorizes
  Policy.Mode LAB=Policy.Mode.LAB; t=new FlowTest(Challenge.Action.BLINK); for(int i=0;i<4;i++) t.front(LAB,0.99,"A");
  ok(t.flow.labDecision.status==Policy.Status.PENDING&&t.flow.prompt!=null,"S18 lab runs the challenge");
  t.f(LAB,1,true,0.99,pose(true,0,0.9,0,0),Policy.IdState.OK,"A"); for(int i=0;i<4;i++) t.front(LAB,0.99,"A");
  ok(t.flow.labDecision.status==Policy.Status.AUTHORIZED&&!t.ever(Session.State.AUTHORIZED)&&!t.flow.session.fired,"S18 would authorize, does not");
  // S19 lab with passive liveness and gestures switched off shows that a screen of an enrolled face would get in
  t=new FlowTest(Challenge.Action.BLINK); t.flow.lab.passive=false; t.flow.lab.active=false; for(int i=0;i<5;i++) t.front(LAB,0.05,"A");
  ok(t.flow.labDecision.status==Policy.Status.AUTHORIZED&&!t.ever(Session.State.AUTHORIZED),"S19 unprotected configuration is visible, lab only");
  t=new FlowTest(Challenge.Action.BLINK); t.flow.lab.active=false; for(int i=0;i<5;i++) t.front(LAB,0.05,"A"); ok(t.flow.labDecision.status==Policy.Status.DENIED,"S19 passive layer stops it");
  // S20 lab toggles have no effect outside lab mode
  t=new FlowTest(Challenge.Action.BLINK); t.flow.lab.passive=false; t.flow.lab.identity=false; for(int i=0;i<30;i++) t.front(AT,0.05,"A"); ok(!t.ever(Session.State.AUTHORIZED),"S20 toggles are lab-only");
  System.out.println("PASS flow");
 }}
