package lab.gate;
import java.util.*;
public class ExtractTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 static boolean near(double a,double x){ return Math.abs(a-x)<1e-3; }
 public static void main(String[] a){
  Map<String,Float> m=new HashMap<>(); m.put("eyeBlinkLeft",0.1f); m.put("eyeBlinkRight",0.8f); m.put("mouthSmileLeft",0.6f); m.put("mouthSmileRight",0.2f);
  ok(near(Extract.blink(m),0.8),"blink max"); ok(near(Extract.smile(m),0.6),"smile max");
  ok(Extract.blink(new HashMap<>())==0.0,"missing->0");
  // identity rotation -> yaw/pitch ~0 (row-major 4x4)
  float[] I={1,0,0,0, 0,1,0,0, 0,0,1,0, 0,0,0,1};
  ok(near(Extract.yaw(I),0)&&near(Extract.pitch(I),0),"identity");
  // +30deg about Y: R02=sin, R22=cos
  double t=Math.toRadians(30); float[] ry={(float)Math.cos(t),0,(float)Math.sin(t),0, 0,1,0,0, (float)-Math.sin(t),0,(float)Math.cos(t),0, 0,0,0,1};
  ok(near(Math.round(Extract.yaw(ry)),30),"yaw30");
  // signed yaw from geometry on the un-mirrored frame: nose toward image right = subject turned to their left = positive
  ok(near(Extract.signedYaw(30,0.70,0.20,0.80),30),"left+"); ok(near(Extract.signedYaw(30,0.30,0.20,0.80),-30),"right-");
  ok(near(Extract.signedYaw(-30,0.70,0.20,0.80),30),"abs"); ok(near(Extract.signedYaw(30,0.5,0.5,0.5),0),"degenerate");
  System.out.println("PASS extract");
 }}
