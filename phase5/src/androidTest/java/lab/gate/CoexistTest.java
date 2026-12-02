package lab.gate;
import static org.junit.Assert.*;
import android.content.Context; import android.graphics.Bitmap; import android.graphics.Color;
import androidx.test.core.app.ApplicationProvider; import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.mediapipe.framework.image.BitmapImageBuilder; import com.google.mediapipe.tasks.core.BaseOptions; import com.google.mediapipe.tasks.vision.core.RunningMode; import com.google.mediapipe.tasks.vision.facelandmarker.*;
import com.mv.engine.Engine;
import org.junit.*; import org.junit.runner.RunWith; import org.opencv.android.OpenCVLoader; import org.opencv.core.*; import org.opencv.objdetect.FaceDetectorYN;
import java.io.*; import java.lang.reflect.*; import java.util.Arrays;
// Three native stacks in ONE process, no camera: ncnn passive engine (with its own OpenCV libs),
// OpenCV AAR (YuNet + SFace) and MediaPipe. The passive score on a fixed synthetic input must be
// identical before and after the other stacks load, or symbol interposition is corrupting it.
@RunWith(AndroidJUnit4.class)
public class CoexistTest {
 static float forced(Engine e,byte[] flat) throws Exception { Field pf=Engine.class.getDeclaredField("pad"); pf.setAccessible(true); Object pad=pf.get(e);
  Method m=pad.getClass().getDeclaredMethod("nativeDetectYuv",byte[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class); m.setAccessible(true);
  return (float)m.invoke(pad,flat,640,480,7,120,170,300,390); }
 static String copy(Context c,String n) throws IOException { File f=new File(c.getFilesDir(),"t_"+n); try(InputStream in=c.getAssets().open(n);OutputStream o=new FileOutputStream(f)){byte[] b=new byte[8192];int r;while((r=in.read(b))>0)o.write(b,0,r);} return f.getAbsolutePath(); }
 @Test public void threeEnginesCoexist() throws Exception { Context c=ApplicationProvider.getApplicationContext();
  byte[] flat=new byte[640*480*3/2]; Arrays.fill(flat,(byte)128);
  try(Engine e=new Engine(c.getAssets())){
   double[] a=e.analyze(flat,640,480,7); assertEquals("sin rostros en plano",0.0,a[0],0); assertTrue(Double.isNaN(a[2]));
   float before=forced(e,flat); assertTrue(before>=0&&before<=1);
   assertTrue("OpenCV AAR",OpenCVLoader.initLocal());
   FaceDetectorYN det=FaceDetectorYN.create(copy(c,"yunet.onnx"),"",new Size(320,240),0.7f,0.3f,50);
   Mat gray=new Mat(240,320,CvType.CV_8UC3,new Scalar(128,128,128)); Mat faces=new Mat(); det.detect(gray,faces); assertEquals(0,faces.rows());
   SFace sf=new SFace(); sf.init(copy(c,"sface.onnx")); Mat al=new Mat(112,112,CvType.CV_8UC3,new Scalar(128,128,128)); assertEquals(128,sf.embedAligned(al).length);
   FaceLandmarker.FaceLandmarkerOptions o=FaceLandmarker.FaceLandmarkerOptions.builder().setBaseOptions(BaseOptions.builder().setModelAssetPath("face_landmarker.task").build()).setRunningMode(RunningMode.IMAGE).setNumFaces(1).setOutputFaceBlendshapes(true).setOutputFacialTransformationMatrixes(true).build();
   FaceLandmarker lm=FaceLandmarker.createFromOptions(c,o); Bitmap bm=Bitmap.createBitmap(320,240,Bitmap.Config.ARGB_8888); bm.eraseColor(Color.rgb(128,128,128));
   assertEquals(0,lm.detect(new BitmapImageBuilder(bm).build()).faceLandmarks().size()); lm.close();
   float after=forced(e,flat);
   System.out.println("COEXIST passive before="+before+" after="+after);
   assertEquals("la puntuación pasiva no debe cambiar al cargar los otros motores",before,after,0f);
   assertEquals("igual que en Fase 1 aislada",0.46045193f,after,1e-6f);
   gray.release(); faces.release(); al.release();
  } }
}
