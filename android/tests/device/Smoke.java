package lab.pad.test;
import android.app.*;import android.os.Bundle;import java.util.Arrays;import java.lang.reflect.*;import com.mv.engine.Engine;
public class Smoke extends Instrumentation {
 public void onCreate(Bundle b){super.onCreate(b);start();}
 public void onStart(){Bundle out=new Bundle();try(Engine e=new Engine(getTargetContext().getAssets())){byte[] flat=new byte[640*480*3/2];Arrays.fill(flat,(byte)128);double[] a=e.analyze(flat,640,480,7);if(a[0]!=0||!Double.isNaN(a[2]))throw new AssertionError("flat frame detected");Field pf=Engine.class.getDeclaredField("pad");pf.setAccessible(true);Object pad=pf.get(e);Method m=pad.getClass().getDeclaredMethod("nativeDetectYuv",byte[].class,int.class,int.class,int.class,int.class,int.class,int.class,int.class);m.setAccessible(true);float s=(float)m.invoke(pad,flat,640,480,7,120,170,300,390);if(!(s>=0&&s<=1))throw new AssertionError("score "+s);out.putString("result","PASS synthetic NV21: faces=0; forced geometric ROI finite score="+s+"; no camera");finish(Activity.RESULT_OK,out);}catch(Throwable t){out.putString("error",t.toString());finish(Activity.RESULT_CANCELED,out);}}
}
