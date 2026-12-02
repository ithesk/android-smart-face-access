package lab.gate;
import android.content.Context; import java.io.*; import java.nio.charset.StandardCharsets; import java.util.*;
// Charge limit, app side. The app has NO root: it only writes the wanted limits to a small file and reads back a
// status file. A separate root script on the phone (scripts/charge-limit.sh, installed as a Magisk service) applies
// them. Root stays outside the biometric process.
final class Charge {
 static File conf(Context c){ return new File(c.getFilesDir(),"charge.conf"); } static File statusFile(Context c){ return new File(c.getFilesDir(),"charge.status"); }
 static void write(Context c,boolean on,int low,int high,int maxTemp) throws IOException { File tmp=new File(c.getFilesDir(),"charge.conf.tmp");
  try(FileOutputStream o=new FileOutputStream(tmp)){ o.write(("on="+(on?1:0)+"\nlow="+low+"\nhigh="+high+"\nmaxtemp="+maxTemp+"\n").getBytes(StandardCharsets.US_ASCII)); o.getFD().sync(); } if(!tmp.renameTo(conf(c))) throw new IOException("rename"); }
 // Key=value pairs reported by the root script, plus "fresh": whether it reported within the last three minutes.
 static Map<String,String> status(Context c){ Map<String,String> m=new LinkedHashMap<>(); File f=statusFile(c); m.put("fresh","0"); if(!f.canRead()) return m;
  try(BufferedReader r=new BufferedReader(new InputStreamReader(new FileInputStream(f),StandardCharsets.US_ASCII))){ String l; int n=0; while((l=r.readLine())!=null&&n++<20){ int i=l.indexOf('='); if(i>0&&l.length()<120) m.put(l.substring(0,i),l.substring(i+1)); } }catch(IOException e){ return m; }
  try{ long ts=Long.parseLong(m.getOrDefault("ts","0")); m.put("fresh",Math.abs(System.currentTimeMillis()/1000-ts)<180?"1":"0"); }catch(NumberFormatException e){ m.put("fresh","0"); } return m; }
}
