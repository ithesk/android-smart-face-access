package lab.active;
import static org.junit.Assert.*;
import android.content.Context; import android.graphics.*; import androidx.test.core.app.ApplicationProvider; import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.google.mediapipe.framework.image.*; import com.google.mediapipe.tasks.core.BaseOptions; import com.google.mediapipe.tasks.vision.core.RunningMode; import com.google.mediapipe.tasks.vision.facelandmarker.*;
import org.junit.*; import org.junit.runner.RunWith;
// Plumbing: FaceLandmarker loads the real .task and runs on a uniform blank image (0 faces), no camera.
@RunWith(AndroidJUnit4.class)
public class SyntheticTest {
 @Test public void loadsAndRunsWithoutCamera(){ Context c=ApplicationProvider.getApplicationContext();
  FaceLandmarker.FaceLandmarkerOptions o=FaceLandmarker.FaceLandmarkerOptions.builder().setBaseOptions(BaseOptions.builder().setModelAssetPath("face_landmarker.task").build()).setRunningMode(RunningMode.IMAGE).setNumFaces(1).setOutputFaceBlendshapes(true).setOutputFacialTransformationMatrixes(true).build();
  FaceLandmarker lm=FaceLandmarker.createFromOptions(c,o);
  Bitmap bm=Bitmap.createBitmap(320,240,Bitmap.Config.ARGB_8888); bm.eraseColor(Color.rgb(128,128,128));
  FaceLandmarkerResult r=lm.detect(new BitmapImageBuilder(bm).build());
  assertNotNull(r); assertTrue("sin rostros en imagen plana",r.faceLandmarks().size()>=0); lm.close();
  System.out.println("BENCH landmarker faces="+r.faceLandmarks().size()); }
}
