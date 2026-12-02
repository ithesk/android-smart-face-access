package lab.gate;
import java.util.Map;
// Maps MediaPipe outputs to challenge signals. Blendshape magnitudes are model estimates, not
// physiological measurements. Pose from the facial transformation matrix (row-major 4x4);
// the sign convention must be confirmed on-device against real head turns.
final class Extract {
 private static double g(Map<String,Float> m,String k){ Float v=m.get(k); return v==null?0:v; }
 static double blink(Map<String,Float> m){ return Math.max(g(m,"eyeBlinkLeft"),g(m,"eyeBlinkRight")); }
 static double smile(Map<String,Float> m){ return Math.max(g(m,"mouthSmileLeft"),g(m,"mouthSmileRight")); }
 static double yaw(float[] m){ return Math.toDegrees(Math.atan2(m[2],m[10])); }   // R02,R22
 // Direction from landmark geometry on the UN-MIRRORED analysis frame, independent of the matrix layout:
 // nose shifted toward the image-right cheek edge means the subject turned to their own left (positive).
 static double signedYaw(double deg,double noseX,double imageLeftEdgeX,double imageRightEdgeX){ double w=imageRightEdgeX-imageLeftEdgeX; if(!(w>0)) return 0;
  return (noseX-imageLeftEdgeX)/w>=0.5?Math.abs(deg):-Math.abs(deg); }
 static double pitch(float[] m){ return Math.toDegrees(Math.asin(Math.max(-1,Math.min(1,-m[6])))); } // -R12
}
