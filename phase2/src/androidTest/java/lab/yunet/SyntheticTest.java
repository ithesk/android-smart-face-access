package lab.yunet;
import static org.junit.Assert.*;
import android.content.Context; import androidx.test.core.app.ApplicationProvider; import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.*; import org.junit.runner.RunWith; import org.opencv.android.OpenCVLoader; import org.opencv.core.*;
import java.io.*;
// Plumbing only: proves YuNet loads and runs real native inference on device with a synthetic
// uniform frame and no camera. A finite result is never accuracy evidence.
@RunWith(AndroidJUnit4.class)
public class SyntheticTest {
 @Test public void loadsAndRunsWithoutCamera() throws Exception {
  Context c=ApplicationProvider.getApplicationContext();
  assertTrue("OpenCV initLocal",OpenCVLoader.initLocal());
  File f=new File(c.getFilesDir(),"yunet_test.onnx");
  try(InputStream in=c.getAssets().open("yunet.onnx");OutputStream o=new FileOutputStream(f)){byte[] b=new byte[8192];int n;while((n=in.read(b))>0)o.write(b,0,n);}
  assertTrue("modelo >100KB",f.length()>100000);
  YuNet net=new YuNet(); net.init(f.getAbsolutePath(),320,240,0.6f,0.3f,50);
  Mat bgr=new Mat(240,320,CvType.CV_8UC3,new Scalar(128,128,128));
  double luma=YuNet.meanLuma(bgr); assertTrue("luma~128",luma>120&&luma<136);
  Mat out=net.detect(bgr); assertTrue("detect devuelve filas>=0",out.rows()>=0);
  assertTrue("salida vacia o 15 columnas",out.empty()||out.cols()==15);
  bgr.release(); out.release();
 }}
