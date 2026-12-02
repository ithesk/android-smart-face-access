package lab.gate;
import static org.junit.Assert.*; import static org.junit.Assume.*;
import android.app.Instrumentation; import android.content.Intent;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
// The administrator's "Salir de la app" on the real install: it must drop the lock and hand the phone back to its own
// home screen. Then the kiosk is armed again, so the terminal ends as it started. No ActivityScenario: its teardown
// cannot finish an activity that is the locked home screen.
public class KioskExitTest {
 static Main open(Instrumentation in){ return (Main)in.startActivitySync(new Intent(in.getTargetContext(),Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
 @Test public void exitAndRearm() throws Exception { Instrumentation in=InstrumentationRegistry.getInstrumentation(); final Main a=open(in); assumeTrue("propietaria del dispositivo",Kiosk.owner(a)); assumeTrue("quiosco pedido",a.prefs.getBoolean("kiosk",false));
  Thread.sleep(2500); final String[] out=new String[6]; in.runOnMainSync(()->out[0]=String.valueOf(Kiosk.locked(a)));
  in.runOnMainSync(()->a.admin.doExit()); Thread.sleep(3000);
  in.runOnMainSync(()->{ out[1]=String.valueOf(Kiosk.locked(a)); out[2]=KioskTest.home(a); out[3]=String.valueOf(a.prefs.getBoolean("kiosk",true)); });
  final Main b=open(in); Thread.sleep(1500); in.runOnMainSync(()->{ b.prefs.edit().putBoolean("kiosk",true).commit(); out[4]=String.valueOf(b.applyKiosk()); }); Thread.sleep(2500); in.runOnMainSync(()->out[5]=String.valueOf(Kiosk.locked(b)));
  android.util.Log.i("KIOSKEXIT",java.util.Arrays.toString(out));
  assertEquals("empieza bloqueado","true",out[0]); assertEquals("tras salir: sin bloqueo","false",out[1]); assertNotEquals("tras salir: el inicio es el del teléfono","lab.gate",out[2]); assertEquals("tras salir: quiosco apagado","false",out[3]);
  assertEquals("rearmado","ON",out[4]); assertEquals("rearmado: bloqueado","true",out[5]); } }
