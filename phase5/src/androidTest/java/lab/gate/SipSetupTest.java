package lab.gate;
import static org.junit.Assert.*; import static org.junit.Assume.*;
import androidx.test.core.app.ActivityScenario; import androidx.test.ext.junit.runners.AndroidJUnit4; import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test; import org.junit.runner.RunWith; import java.util.*;
// Loads the intercom account into the terminal from the bench, with the same validation as the web form, and
// waits for the PBX to accept the registration. It places no call. Run only on request with -e server/user/password/target/code.
@RunWith(AndroidJUnit4.class) public class SipSetupTest {
 @Test public void configureAndRegister() throws Exception { android.os.Bundle g=InstrumentationRegistry.getArguments(); assumeNotNull(g.getString("server"),g.getString("user"),g.getString("password"),g.getString("target"));
  Map<String,String> f=new HashMap<>(); f.put("sip_on","1"); f.put("server",g.getString("server")); f.put("port",g.getString("port","5060")); f.put("transport",g.getString("transport","UDP")); f.put("user",g.getString("user")); f.put("password",g.getString("password")); f.put("target",g.getString("target")); f.put("door_code",g.getString("code","")); f.put("max_s",g.getString("max","120"));
  final Edits.Sip s=Edits.sip(f); assertNull(s.error); final String[] state=new String[1]; ActivityScenario<Main> sc=ActivityScenario.launch(Main.class);
  sc.onActivity(a->{ Intercom.save(a,s); a.intercom.apply(); a.audit("intercomunicador","","configurado desde el banco de pruebas: "+s.server+", extensión "+s.user+", llama a "+s.target+(s.doorCode.isEmpty()?"":", con código de puerta")); });
  long end=System.currentTimeMillis()+25000; while(System.currentTimeMillis()<end){ sc.onActivity(a->state[0]=a.intercom.state); if("registrado".equals(state[0])||String.valueOf(state[0]).startsWith("fallo")) break; Thread.sleep(500); }
  android.util.Log.i("SIPSETUP","estado="+state[0]); assertEquals("registrado",state[0]); } // the scenario is left open on purpose: the kiosk does not let the screen be closed
}
