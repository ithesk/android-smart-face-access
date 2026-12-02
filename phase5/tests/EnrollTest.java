package lab.gate;
// Guided enrollment: front, one side, the other side, front again. Replays frame sequences.
public class EnrollTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 static final long F=300_000_000L; static final float[] A={1,0,0}, A_SIDE={0.8f,0.6f,0}, A_FAR={0.3f,0.95f,0}, B={0,1,0};
 long now=0; final Enroll e=new Enroll(0.915);
 Enroll.State f(boolean face,boolean quality,double passive,boolean pose,double yaw,float[] emb){ now+=F; return e.feed(new Enroll.Frame(face,quality,passive,pose,yaw,emb),now); }
 Enroll.State front(double p,float[] emb){ return f(true,true,p,true,1,emb); }
 Enroll.State side(double yaw,float[] emb){ return f(true,false,0.2,true,yaw,emb); } // turned: the liveness detector loses the face or scores it low
 void fronts(int n){ for(int i=0;i<n;i++) front(0.99,A); }
 static EnrollTest atSide(){ EnrollTest t=new EnrollTest(); t.fronts(4); ok(t.e.step==Enroll.Step.SIDE&&t.e.samples.size()==2,"two frontal samples, then the side step (got "+t.e.step+" "+t.e.samples.size()+")"); return t; }
 public static void main(String[] x){
  // happy path
  EnrollTest t=new EnrollTest(); ok(t.e.step==Enroll.Step.FRONT&&t.e.progress()==0,"starts at front");
  t.front(0.99,A); t.front(0.99,A); ok(t.e.samples.isEmpty(),"no sample until the liveness window is full");
  t.fronts(2); ok(t.e.step==Enroll.Step.SIDE,"side step");
  t.side(8,A); ok(t.e.step==Enroll.Step.SIDE,"a small turn is not a side view"); t.side(50,A_SIDE); ok(t.e.step==Enroll.Step.SIDE,"an extreme profile is not used");
  t.side(-22,A_SIDE); ok(t.e.step==Enroll.Step.OTHER_SIDE&&t.e.samples.size()==3,"side captured");
  t.side(-25,A_SIDE); ok(t.e.step==Enroll.Step.OTHER_SIDE,"the same side again does not count"); t.side(24,A_SIDE); ok(t.e.step==Enroll.Step.FRONT_AGAIN&&t.e.samples.size()==4,"other side captured");
  t.front(0.99,A); t.front(0.99,A); ok(t.e.state==Enroll.State.RUNNING,"liveness is proved again after turning, from scratch");
  ok(t.front(0.99,A)==Enroll.State.DONE&&t.e.samples.size()==5&&t.e.progress()==5,"done with five samples");
  // a photo or a screen: frontal liveness fails, nothing is kept
  t=new EnrollTest(); Enroll.State s=null; for(int i=0;i<4;i++) s=t.front(0.10,A); ok(s==Enroll.State.FAILED&&t.e.reason.equals("vida_pasiva")&&t.e.samples.isEmpty(),"spoof rejected at the first step");
  // a picture that passed the first step cannot turn: the step times out
  t=atSide(); for(int i=0;i<80&&t.e.state==Enroll.State.RUNNING;i++) t.front(0.99,A); ok(t.e.state==Enroll.State.FAILED&&t.e.reason.equals("tiempo")&&t.e.samples.isEmpty(),"no turn, no enrollment; samples dropped");
  // a low liveness score while turned is not evidence either way
  t=atSide(); t.side(-20,A_SIDE); ok(t.e.state==Enroll.State.RUNNING,"turned frames are not judged for liveness");
  // somebody else's face is never stored as a side view, and a different face at the end cancels everything
  t=atSide(); t.side(-20,B); t.side(-20,A_FAR); ok(t.e.step==Enroll.Step.SIDE&&t.e.samples.size()==2,"a side view that does not match the frontal face is not captured");
  t=atSide(); t.side(-20,A_SIDE); t.side(20,A_SIDE); for(int i=0;i<3;i++) s=t.front(0.99,B); ok(s==Enroll.State.FAILED&&t.e.reason.equals("otra_persona")&&t.e.samples.isEmpty(),"another person at the end");
  t=new EnrollTest(); t.fronts(3); s=t.front(0.99,B); ok(s==Enroll.State.FAILED&&t.e.reason.equals("otra_persona"),"another person between the two frontal samples");
  // the end needs real liveness too
  t=atSide(); t.side(-20,A_SIDE); t.side(20,A_SIDE); for(int i=0;i<3;i++) s=t.front(0.10,A); ok(s==Enroll.State.FAILED&&t.e.reason.equals("vida_pasiva"),"spoof at the last step");
  // the face left for a while: it may be someone else now
  t=atSide(); t.side(-20,A_SIDE); t.now+=3_000_000_000L; s=t.side(20,A_SIDE); ok(s==Enroll.State.FAILED&&t.e.reason.equals("rostro_perdido"),"long absence cancels");
  t=atSide(); t.f(false,false,Double.NaN,false,0,null); t.side(-20,A_SIDE); ok(t.e.state==Enroll.State.RUNNING&&t.e.step==Enroll.Step.OTHER_SIDE,"one lost frame is tolerated");
  // no pose, no judgement: an unknown pose is never assumed frontal or turned
  t=new EnrollTest(); for(int i=0;i<6;i++) t.f(true,true,0.99,false,0,A); ok(t.e.samples.isEmpty()&&t.e.step==Enroll.Step.FRONT,"unknown pose captures nothing");
  // once finished or failed it stays that way
  t=new EnrollTest(); for(int i=0;i<4;i++) t.front(0.10,A); ok(t.front(0.99,A)==Enroll.State.FAILED,"terminal state");
  System.out.println("PASS enroll"); } }
