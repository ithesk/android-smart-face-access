package lab.gate;
import java.io.*; import java.util.*;
// Administrator credentials and session. Pure; monotonic nanoseconds for lockout and idle time.
// There is no default password and no recovery: losing it means clearing the app data.
final class AdminGate {
 static final long IDLE_NS=120_000_000_000L, LOCK_NS=300_000_000_000L; static final int MAX_FAILS=5;
 private static final Set<String> COMMON=new HashSet<>(Arrays.asList("password","contraseña","contrasena","12345678","123456789","1234567890","87654321","admin123","administrador","qwertyui","qwerty123","iloveyou"));
 private byte[] salt, hash; private int fails; private long lockUntil=Long.MIN_VALUE, sessionUntil=Long.MIN_VALUE;
 static boolean acceptable(String p){ if(p==null||p.length()<8||COMMON.contains(p.toLowerCase(Locale.ROOT))) return false; for(int i=1;i<p.length();i++) if(p.charAt(i)!=p.charAt(0)) return true; return false; }
 synchronized boolean configured(){ return hash!=null; }
 synchronized boolean active(long now){ return hash!=null&&now<sessionUntil; }
 synchronized void touch(long now){ if(active(now)) sessionUntil=now+IDLE_NS; }
 synchronized void lock(){ sessionUntil=Long.MIN_VALUE; }
 synchronized int failures(){ return fails; }
 // First run only. It can never be used to replace an existing password.
 synchronized String setup(String p1,String p2,long now){ if(hash!=null) return "ya_configurado"; if(!acceptable(p1)) return "debil"; if(!p1.equals(p2)) return "no_coinciden";
  salt=Pin.salt(); hash=Pin.hash(p1,salt); fails=0; sessionUntil=now+IDLE_NS; return "ok"; }
 // Plain verification for the web panel: it neither opens the terminal session (a remote login must never
 // unlock the panel on the device's screen) nor touches the terminal's failure count (someone on the network
 // must not be able to lock the administrator out of the device). The web has its own throttle.
 synchronized boolean matches(String p){ return hash!=null&&p!=null&&!p.isEmpty()&&java.security.MessageDigest.isEqual(Pin.hash(p,salt),hash); }
 synchronized String login(String p,long now){ if(hash==null) return "sin_configurar"; if(now<lockUntil) return "bloqueado";
  if(matches(p)){ fails=0; sessionUntil=now+IDLE_NS; return "ok"; }
  fails++; if(fails>=MAX_FAILS){ fails=0; lockUntil=now+LOCK_NS; sessionUntil=Long.MIN_VALUE; return "bloqueado"; } return "incorrecta:"+(MAX_FAILS-fails); }
 synchronized String change(String current,String p1,String p2,long now){ if(!active(now)) return "sin_sesion";
  if(current==null||current.isEmpty()||!java.security.MessageDigest.isEqual(Pin.hash(current,salt),hash)) return "incorrecta"; if(!acceptable(p1)) return "debil"; if(!p1.equals(p2)) return "no_coinciden";
  salt=Pin.salt(); hash=Pin.hash(p1,salt); sessionUntil=now+IDLE_NS; return "ok"; }
 // Salt, hash and the failure count only. The count is kept so that restarting the app does not reset the attempts.
 synchronized byte[] export(){ try{ ByteArrayOutputStream bo=new ByteArrayOutputStream(); DataOutputStream d=new DataOutputStream(bo); d.writeInt(1); d.writeBoolean(hash!=null); if(hash!=null){ d.writeInt(salt.length); d.write(salt); d.writeInt(hash.length); d.write(hash); } d.writeInt(fails); return bo.toByteArray(); }catch(IOException e){ throw new IllegalStateException(e); } }
 static AdminGate restore(byte[] raw){ try{ DataInputStream d=new DataInputStream(new ByteArrayInputStream(raw)); if(d.readInt()!=1) throw new IOException("versión"); AdminGate g=new AdminGate();
   if(d.readBoolean()){ int n=d.readInt(); if(n!=16) throw new IOException("sal"); g.salt=new byte[n]; d.readFully(g.salt); n=d.readInt(); if(n!=32) throw new IOException("hash"); g.hash=new byte[n]; d.readFully(g.hash); }
   g.fails=d.readInt(); if(g.fails<0||g.fails>=MAX_FAILS||d.available()!=0) throw new IOException("datos"); return g; }catch(IOException e){ throw new IllegalStateException("credencial ilegible",e); } }
}
