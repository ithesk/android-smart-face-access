package lab.yunet;
import org.opencv.core.*; import org.opencv.imgproc.Imgproc; import org.opencv.objdetect.FaceDetectorYN;
import java.nio.ByteBuffer;
final class YuNet {
 private FaceDetectorYN det; private int w,h;
 void init(String modelPath,int inW,int inH,float score,float nms,int topK){
  w=inW;h=inH; det=FaceDetectorYN.create(modelPath,"",new Size(inW,inH),score,nms,topK);
 }
 void setInput(int inW,int inH){ w=inW;h=inH; det.setInputSize(new Size(inW,inH)); }
 // bgr must already be w x h. Returns Nx15 Mat (may be empty).
 Mat detect(Mat bgr){ Mat out=new Mat(); det.detect(bgr,out); return out; }
 static double meanLuma(Mat bgr){ Mat g=new Mat(); Imgproc.cvtColor(bgr,g,Imgproc.COLOR_BGR2GRAY); double m=Core.mean(g).val[0]; g.release(); return m; }
 static double lapVar(Mat bgr,int[] clip){ Mat g=new Mat(); Imgproc.cvtColor(bgr,g,Imgproc.COLOR_BGR2GRAY);
  Mat roi=clip==null?g:new Mat(g,new Rect(clip[0],clip[1],clip[2]-clip[0],clip[3]-clip[1]));
  Mat lap=new Mat(); Imgproc.Laplacian(roi,lap,CvType.CV_64F); MatOfDouble mu=new MatOfDouble(),sd=new MatOfDouble();
  Core.meanStdDev(lap,mu,sd); double s=sd.toArray()[0]; lap.release(); if(roi!=g)roi.release(); g.release(); return s*s; }
 // YUV_420_888 -> upright BGR Mat, rotated by rotationDegrees (0/90/180/270).
 static Mat toBgr(ByteBuffer y,ByteBuffer u,ByteBuffer v,int yRow,int uvRow,int uvPix,int width,int height,int rot){
  byte[] nv21=new byte[width*height*3/2]; int p=0;
  byte[] yb=new byte[y.remaining()]; y.get(yb);
  for(int r=0;r<height;r++) System.arraycopy(yb,r*yRow,nv21,r*width,width);
  byte[] ub=new byte[u.remaining()]; u.get(ub); byte[] vb=new byte[v.remaining()]; v.get(vb);
  p=width*height;
  for(int r=0;r<height/2;r++) for(int c=0;c<width/2;c++){ int ui=r*uvRow+c*uvPix; nv21[p++]=vb[ui]; nv21[p++]=ub[ui]; }
  Mat yuv=new Mat(height+height/2,width,CvType.CV_8UC1); yuv.put(0,0,nv21);
  Mat bgr=new Mat(); Imgproc.cvtColor(yuv,bgr,Imgproc.COLOR_YUV2BGR_NV21); yuv.release();
  if(rot==90){Core.rotate(bgr,bgr,Core.ROTATE_90_CLOCKWISE);} else if(rot==180){Core.rotate(bgr,bgr,Core.ROTATE_180);} else if(rot==270){Core.rotate(bgr,bgr,Core.ROTATE_90_COUNTERCLOCKWISE);}
  return bgr; }
}
