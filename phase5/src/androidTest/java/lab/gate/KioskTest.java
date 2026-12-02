package lab.gate;
import static org.junit.Assert.*; import static org.junit.Assume.*;
import android.content.Intent; import android.content.pm.PackageManager; import android.content.pm.ResolveInfo;
import androidx.test.core.app.ActivityScenario; import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test; import org.junit.runner.RunWith;
// Arms and disarms the kiosk through the same code the administrator's buttons call.
// Needs the throwaway `terminal` install to be device owner (set over ADB before running).
@RunWith(AndroidJUnit4.class) public class KioskTest {
 static String home(Main a){ Intent i=new Intent(Intent.ACTION_MAIN); i.addCategory(Intent.CATEGORY_HOME); ResolveInfo r=a.getPackageManager().resolveActivity(i,PackageManager.MATCH_DEFAULT_ONLY); return r==null?"":r.activityInfo.packageName; }
 @Test public void armAndDisarm() throws Exception { assumeFalse(BuildConfig.LAB);
  try(ActivityScenario<Main> sc=ActivityScenario.launch(Main.class)){ final String[] out=new String[6];
   sc.onActivity(a->{ assumeTrue("la app debe ser propietaria del dispositivo",Kiosk.owner(a)); a.prefs.edit().putBoolean("kiosk",true).commit(); out[0]=String.valueOf(a.applyKiosk()); }); Thread.sleep(2500);
   sc.onActivity(a->{ out[1]=String.valueOf(Kiosk.locked(a)); out[2]=home(a); });
   sc.onActivity(a->{ a.prefs.edit().putBoolean("kiosk",false).commit(); out[3]=String.valueOf(a.applyKiosk()); }); Thread.sleep(2500);
   sc.onActivity(a->{ out[4]=String.valueOf(Kiosk.locked(a)); out[5]=home(a); a.prefs.edit().clear().commit(); });
   android.util.Log.i("KIOSKTEST",java.util.Arrays.toString(out));
   assertEquals("ON",out[0]); assertEquals("armado: bloqueado","true",out[1]); assertEquals("armado: la app es el inicio","lab.terminal",out[2]);
   assertEquals("OFF",out[3]); assertEquals("desarmado: sin bloqueo","false",out[4]); assertNotEquals("desarmado: el inicio vuelve al lanzador","lab.terminal",out[5]); } }
}
