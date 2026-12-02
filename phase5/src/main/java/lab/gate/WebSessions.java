package lab.gate;
import java.security.SecureRandom; import java.util.*;
// Browser sessions of the administration panel. Monotonic nanoseconds; tokens are 256 random bits.
final class WebSessions {
 static final long IDLE_NS=600_000_000_000L, MAX_NS=8*3600_000_000_000L; static final int MAX=4;
 static final class S { final String token, csrf; final long created; long last; S(String t,String c,long now){ token=t; csrf=c; created=now; last=now; } }
 private final LinkedHashMap<String,S> map=new LinkedHashMap<>(); private final SecureRandom rng=new SecureRandom();
 private String random(){ byte[] b=new byte[32]; rng.nextBytes(b); return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
 synchronized S create(long now){ while(map.size()>=MAX) map.remove(map.keySet().iterator().next()); S s=new S(random(),random(),now); map.put(s.token,s); return s; }
 synchronized S get(String token,long now){ if(token==null) return null; S s=map.get(token); if(s==null) return null;
  if(now-s.last>IDLE_NS||now-s.created>=MAX_NS){ map.remove(token); return null; } s.last=now; return s; }
 synchronized void revoke(String token){ if(token!=null) map.remove(token); }
 synchronized void revokeAll(){ map.clear(); }
 synchronized int size(){ return map.size(); }
}
