package lab.gate;
import org.opencv.core.Mat; import org.opencv.objdetect.FaceRecognizerSF;
// SFace (OpenCV FaceRecognizerSF). Produces a 128-D embedding from an aligned face crop.
// The embedding is sensitive biometric data; it is never logged or stored in clear.
final class SFace {
 private FaceRecognizerSF sf;
 void init(String modelPath){ sf=FaceRecognizerSF.create(modelPath,""); }
 // srcBgr = full frame, face = YuNet 1x15 detection row -> aligned crop -> feature.
 float[] embed(Mat srcBgr,Mat face){ Mat aligned=new Mat(); sf.alignCrop(srcBgr,face,aligned); float[] v=embedAligned(aligned); aligned.release(); return v; }
 float[] embedAligned(Mat aligned){ Mat feat=new Mat(); sf.feature(aligned,feat); float[] v=new float[(int)feat.total()]; feat.get(0,0,v); feat.release(); return v; }
}
