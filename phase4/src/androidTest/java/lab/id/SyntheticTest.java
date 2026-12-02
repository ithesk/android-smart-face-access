package lab.id;
import static org.junit.Assert.*;
import android.content.Context; import androidx.test.core.app.ApplicationProvider; import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.*; import org.junit.runner.RunWith; import org.opencv.android.OpenCVLoader; import org.opencv.core.*;
import java.io.*; import java.util.*;
// Plumbing: SFace runs real inference on a synthetic aligned crop (no camera) and the encrypted
// Keystore-backed store round-trips an embedding. Not accuracy evidence.
@RunWith(AndroidJUnit4.class)
public class SyntheticTest {
 @Test public void sfaceAndStore() throws Exception {
  Context c=ApplicationProvider.getApplicationContext(); assertTrue(OpenCVLoader.initLocal());
  File f=new File(c.getFilesDir(),"sface_t.onnx");
  try(InputStream in=c.getAssets().open("sface.onnx");OutputStream o=new FileOutputStream(f)){byte[] b=new byte[8192];int n;while((n=in.read(b))>0)o.write(b,0,n);}
  assertTrue("modelo SFace grande",f.length()>1000000);
  SFace sf=new SFace(); sf.init(f.getAbsolutePath());
  Mat aligned=new Mat(112,112,CvType.CV_8UC3,new Scalar(128,128,128)); float[] emb=sf.embedAligned(aligned);
  assertEquals("embedding 128-D",128,emb.length); boolean fin=true; for(float v:emb) fin&=!Float.isNaN(v); assertTrue("finito",fin);
  System.out.println("BENCH sface dim="+emb.length);
  // encrypted store round-trip (Android Keystore AES-GCM)
  Store st=new Store(c); List<Store.User> g=new ArrayList<>();
  g.add(new Store.User("id1","Prueba",123L,Arrays.asList(emb))); st.save(g);
  List<Store.User> back=st.load(); assertEquals(1,back.size()); assertEquals("Prueba",back.get(0).name); assertEquals(123L,back.get(0).created);
  assertArrayEquals(emb,back.get(0).templates.get(0),1e-6f);
  // clean up so the lab app starts with an empty gallery
  st.save(new ArrayList<>());
 }}
