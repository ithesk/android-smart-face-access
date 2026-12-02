package lab.gate;
import android.content.*;
// Brings the terminal back to the front after the phone restarts or the app is updated, but only while kiosk mode
// is on and the app is device owner. Otherwise it does nothing.
public final class KioskBoot extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){ String a=i.getAction(); if(!Intent.ACTION_BOOT_COMPLETED.equals(a)&&!Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) return;
  try{ if(!c.getSharedPreferences("settings",Context.MODE_PRIVATE).getBoolean("kiosk",false)||!Kiosk.owner(c)) return;
   // the same component the Home button resolves to, so there is only ever one screen
   c.startActivity(new Intent(Intent.ACTION_MAIN).setComponent(Kiosk.home(c)).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }catch(RuntimeException ignored){} }
}
