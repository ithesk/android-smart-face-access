package lab.gate;
import android.app.Activity; import android.app.ActivityManager; import android.app.admin.DevicePolicyManager; import android.content.*; import android.content.pm.PackageManager;
// Kiosk mode: the terminal stays on screen and cannot be left with Home, Recents, Back or the status bar.
// Real kiosk needs the app to be DEVICE OWNER (set once over ADB); without it Android only offers screen pinning,
// which anyone can leave with a button gesture, so it is not used here.
final class Kiosk {
 static DevicePolicyManager dpm(Context c){ return (DevicePolicyManager)c.getSystemService(Context.DEVICE_POLICY_SERVICE); }
 static ComponentName admin(Context c){ return new ComponentName(c,KioskAdmin.class); }
 static ComponentName home(Context c){ return new ComponentName(c.getPackageName(),"lab.gate.KioskHome"); }
 static boolean owner(Context c){ return dpm(c).isDeviceOwnerApp(c.getPackageName()); }
 static boolean locked(Context c){ return ((ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE)).getLockTaskModeState()==ActivityManager.LOCK_TASK_MODE_LOCKED; }
 // UI thread. Idempotent. Returns the resulting state.
 static KioskRule.State apply(Activity a,boolean wanted){ boolean owner=owner(a); KioskRule.State s=KioskRule.state(wanted,owner); if(!owner){ // role taken away over ADB: stop offering ourselves as the home screen
   try{ a.getPackageManager().setComponentEnabledSetting(home(a),PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP); }catch(RuntimeException ignored){} return s; }
  DevicePolicyManager d=dpm(a); ComponentName ad=admin(a); String pkg=a.getPackageName();
  if(s==KioskRule.State.ON){ d.setLockTaskPackages(ad,new String[]{pkg}); d.setLockTaskFeatures(ad,DevicePolicyManager.LOCK_TASK_FEATURE_NONE);
   d.setPermissionGrantState(ad,pkg,android.Manifest.permission.CAMERA,DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED); d.setPermissionGrantState(ad,pkg,android.Manifest.permission.RECORD_AUDIO,DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED); // the permission dialog cannot be shown inside the kiosk
   a.getPackageManager().setComponentEnabledSetting(home(a),PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP);
   IntentFilter f=new IntentFilter(Intent.ACTION_MAIN); f.addCategory(Intent.CATEGORY_HOME); f.addCategory(Intent.CATEGORY_DEFAULT); d.addPersistentPreferredActivity(ad,f,home(a)); // comes back after a restart
   if(!locked(a)) a.startLockTask(); }
  else { if(locked(a)) a.stopLockTask(); d.clearPackagePersistentPreferredActivities(ad,pkg); a.getPackageManager().setComponentEnabledSetting(home(a),PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP);
   d.setLockTaskPackages(ad,new String[0]); d.setPermissionGrantState(ad,pkg,android.Manifest.permission.CAMERA,DevicePolicyManager.PERMISSION_GRANT_STATE_DEFAULT); }
  return s; }
 // Leaves the terminal: kiosk off and the phone's own home screen in front. The app stays installed and keeps the
 // device-owner role, so the kiosk can be switched on again from the administration menu.
 static void exit(Activity a){ apply(a,false); try{ a.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }catch(RuntimeException ignored){} }
 // Gives the device-owner role back. After this the kiosk can only be re-armed over ADB.
 static void release(Activity a){ if(!owner(a)) return; apply(a,false); dpm(a).clearDeviceOwnerApp(a.getPackageName()); }
}
