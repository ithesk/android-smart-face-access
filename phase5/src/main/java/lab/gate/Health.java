package lab.gate;
import android.content.Context;
import java.util.*;
// Readings of the phone itself for the dashboard: network, processor and memory. Read-only; no root.
// Whole-device processor load and temperature come from HardwarePropertiesManager, which Android only answers to the
// device owner (the kiosk role). Without it only the app's own processor time is known.
final class Health {
 private static long lastActive=-1, lastTotal=-1, lastCpuMs=-1, lastWall=-1;
 static synchronized Map<String,Object> sample(Context c){ Map<String,Object> m=new LinkedHashMap<>();
  // Wi-Fi: whether the active network is Wi-Fi comes from ConnectivityManager. WifiInfo hides the network id without
  // location permission, so it cannot be used to tell "connected"; its signal level is still valid.
  boolean wifi=false; Integer dbm=null, mbps=null;
  try{ android.net.ConnectivityManager cm=(android.net.ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE); android.net.NetworkCapabilities nc=cm.getNetworkCapabilities(cm.getActiveNetwork());
   if(nc!=null&&nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)){ wifi=true; int s=nc.getSignalStrength(); if(s!=Integer.MIN_VALUE&&s<0&&s>-127) dbm=s; } }catch(RuntimeException ignored){}
  try{ android.net.wifi.WifiInfo wi=((android.net.wifi.WifiManager)c.getApplicationContext().getSystemService(Context.WIFI_SERVICE)).getConnectionInfo();
   if(wi!=null&&wifi){ int r=wi.getRssi(); if(dbm==null&&r<0&&r>-127) dbm=r; int l=wi.getLinkSpeed(); if(l>0) mbps=l; } }catch(RuntimeException ignored){}
  m.put("wifi",wifi); m.put("wifi_dbm",dbm); m.put("wifi_mbps",mbps);
  // memory of the whole phone
  android.app.ActivityManager.MemoryInfo mi=new android.app.ActivityManager.MemoryInfo(); ((android.app.ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(mi);
  m.put("ram_total_mb",mi.totalMem/1048576); m.put("ram_free_mb",mi.availMem/1048576); m.put("ram_low",mi.lowMemory);
  Runtime rt=Runtime.getRuntime(); m.put("app_mb",(rt.totalMemory()-rt.freeMemory())/1048576+android.os.Debug.getNativeHeapAllocatedSize()/1048576);
  // processor: load since the previous reading
  int cores=rt.availableProcessors(); m.put("cores",cores); long wall=android.os.SystemClock.elapsedRealtime(), cpuMs=android.os.Process.getElapsedCpuTime();
  Integer appPct=null; if(lastWall>0&&wall-lastWall>=500) appPct=(int)Math.max(0,Math.min(100,Math.round(100.0*(cpuMs-lastCpuMs)/((wall-lastWall)*(double)cores))));
  if(lastWall<0||wall-lastWall>=500){ lastCpuMs=cpuMs; }
  m.put("app_cpu_pct",appPct);
  Integer devPct=null; Double cpuTemp=null;
  try{ android.os.HardwarePropertiesManager hp=(android.os.HardwarePropertiesManager)c.getSystemService(Context.HARDWARE_PROPERTIES_SERVICE);
   long active=0,total=0; for(android.os.CpuUsageInfo u:hp.getCpuUsages()) if(u!=null){ active+=u.getActive(); total+=u.getTotal(); }
   if(total>0){ if(lastTotal>0&&total>lastTotal) devPct=(int)Math.max(0,Math.min(100,Math.round(100.0*(active-lastActive)/(total-lastTotal)))); lastActive=active; lastTotal=total; }
   float best=Float.NaN; for(float t:hp.getDeviceTemperatures(android.os.HardwarePropertiesManager.DEVICE_TEMPERATURE_CPU,android.os.HardwarePropertiesManager.TEMPERATURE_CURRENT)) if(!Float.isNaN(t)&&t>-30&&t<150&&(Float.isNaN(best)||t>best)) best=t;
   if(!Float.isNaN(best)) cpuTemp=Math.round(best*10)/10.0;
  }catch(RuntimeException ignored){} // not the device owner, or the phone does not report it
  if(lastWall<0||wall-lastWall>=500) lastWall=wall;
  m.put("cpu_pct",devPct); m.put("cpu_temp_c",cpuTemp); return m; }
}
