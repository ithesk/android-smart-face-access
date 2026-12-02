package lab.gate;
import android.graphics.*; import androidx.camera.core.ImageProxy; import org.opencv.android.Utils; import org.opencv.core.*; import org.opencv.imgproc.Imgproc;
final class Img {
 // RGBA_8888 ImageProxy -> upright BGR Mat (rotated by rotationDegrees). Caller releases the Mat.
 static Mat toBgr(ImageProxy ip){ int rot=ip.getImageInfo().getRotationDegrees();
  Bitmap bm=Bitmap.createBitmap(ip.getWidth(),ip.getHeight(),Bitmap.Config.ARGB_8888); bm.copyPixelsFromBuffer(ip.getPlanes()[0].getBuffer());
  if(rot!=0){ Matrix m=new Matrix(); m.postRotate(rot); bm=Bitmap.createBitmap(bm,0,0,bm.getWidth(),bm.getHeight(),m,true); }
  Mat rgba=new Mat(); Utils.bitmapToMat(bm,rgba); Mat bgr=new Mat(); Imgproc.cvtColor(rgba,bgr,Imgproc.COLOR_RGBA2BGR); rgba.release(); return bgr; }
}
