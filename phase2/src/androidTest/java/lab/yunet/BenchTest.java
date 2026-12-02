package lab.yunet;
import static org.junit.Assert.*;
import android.content.Context; import androidx.test.core.app.ApplicationProvider; import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.*; import org.junit.runner.RunWith; import org.opencv.android.OpenCVLoader; import org.opencv.core.*;
import java.io.*; import java.util.Arrays;
// Detector-only forward-pass latency on uniform synthetic frames (0 faces). Not camera throughput,
// not accuracy. Measures the YuNet inference cost per analysis resolution on this device.
@RunWith(AndroidJUnit4.class)
public class BenchTest {
 static double median(long[] v){long[] s=v.clone();Arrays.sort(s);return s[s.length/2]/1e6;}
 void run(String tag,int w,int h,String path) {
  YuNet net=new YuNet(); net.init(path,w,h,0.6f,0.3f,50);
  Mat m=new Mat(h,w,CvType.CV_8UC3,new Scalar(128,128,128));
  for(int i=0;i<3;i++) net.detect(m).release();
  long[] t=new long[15];
  for(int i=0;i<t.length;i++){long s=System.nanoTime();net.detect(m).release();t[i]=System.nanoTime()-s;}
  m.release(); System.out.println("BENCH "+tag+" "+w+"x"+h+" median_ms="+String.format(java.util.Locale.US,"%.1f",median(t)));
 }
 @Test public void latencyBothResolutions() throws Exception {
  Context c=ApplicationProvider.getApplicationContext(); assertTrue(OpenCVLoader.initLocal());
  File f=new File(c.getFilesDir(),"yunet_bench.onnx");
  try(InputStream in=c.getAssets().open("yunet.onnx");OutputStream o=new FileOutputStream(f)){byte[] b=new byte[8192];int n;while((n=in.read(b))>0)o.write(b,0,n);}
  run("baja",640,480,f.getAbsolutePath()); run("alta",1280,720,f.getAbsolutePath());
 }}
