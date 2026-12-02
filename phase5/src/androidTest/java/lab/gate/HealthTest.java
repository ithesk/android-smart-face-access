package lab.gate;
import static org.junit.Assert.*;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.Map;
import org.junit.Test;
// Reads the phone's own state twice, as the dashboard does, and prints it. No camera, no activity, no stored data.
public class HealthTest {
 @Test public void readings() throws Exception { android.content.Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
  Health.sample(c); long end=System.currentTimeMillis()+1500; double x=0; while(System.currentTimeMillis()<end) x+=Math.sqrt(x+1); // some load between the two readings
  Map<String,Object> m=Health.sample(c); android.util.Log.i("HEALTHTEST",m.toString());
  assertTrue("ram total",((Long)m.get("ram_total_mb"))>500); assertTrue("cores",((Integer)m.get("cores"))>=1); assertNotNull("app cpu",m.get("app_cpu_pct")); } }
