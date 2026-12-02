package lab.gate;
import javax.crypto.SecretKeyFactory; import javax.crypto.spec.PBEKeySpec; import java.security.MessageDigest; import java.security.SecureRandom; import java.util.*;
// Second factor. Only a salted slow hash of the PIN is ever stored; the PIN itself is never logged or kept.
final class Pin {
 static final int ITERATIONS=120_000;
 static boolean valid(String p){ if(p==null||!p.matches("\\d{4,8}")) return false; boolean same=true,up=true,down=true;
  for(int i=1;i<p.length();i++){ int d=p.charAt(i)-p.charAt(i-1); same&=d==0; up&=d==1; down&=d==-1; } return !(same||up||down); }
 static byte[] salt(){ byte[] s=new byte[16]; new SecureRandom().nextBytes(s); return s; }
 static byte[] hash(String pin,byte[] salt){ try{ PBEKeySpec k=new PBEKeySpec(pin.toCharArray(),salt,ITERATIONS,256); try{ return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(k).getEncoded(); } finally{ k.clearPassword(); } }catch(Exception e){ throw new IllegalStateException(e); } }
 static boolean verify(String pin,byte[] salt,byte[] expected){ if(pin==null||pin.isEmpty()||salt==null||expected==null) return false; return MessageDigest.isEqual(hash(pin,salt),expected); }
 // Failed attempts lock a user for a while. Monotonic nanoseconds only.
 static final class Guard { private final int max; private final long lockNs; private final Map<String,Integer> fails=new HashMap<>(); private final Map<String,Long> until=new HashMap<>();
  Guard(int max,long lockNs){ this.max=max; this.lockNs=lockNs; }
  boolean locked(String u,long now){ Long t=until.get(u); return t!=null&&now<t; }
  int remaining(String u){ Integer f=fails.get(u); return max-(f==null?0:f); }
  void failed(String u,long now){ int f=max-remaining(u)+1; if(f>=max){ until.put(u,now+lockNs); fails.remove(u); } else fails.put(u,f); }
  void succeeded(String u){ fails.remove(u); } }
 // A PIN prompt is only valid for the identity that just passed biometrics, and only briefly.
 static final class Pending { final String uid; final long startNs, windowNs; Pending(String uid,long startNs,long windowNs){ this.uid=uid; this.startNs=startNs; this.windowNs=windowNs; }
  boolean usable(String u,long now){ return uid.equals(u)&&now-startNs<=windowNs; } }
}
