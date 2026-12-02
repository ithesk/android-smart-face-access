package lab.gate;
import java.security.MessageDigest; import java.nio.charset.StandardCharsets; import java.util.*;
// Who may call what on the administration panel. Everything except the static page and the login needs a
// session cookie; every write also needs the per-session CSRF token; cross-origin requests and requests
// addressed to a host name (DNS rebinding) are refused.
final class WebGuard {
 static final int LOGIN_MAX=5; static final long LOGIN_LOCK_NS=300_000_000_000L;
 static final Set<String> STATIC=new HashSet<>(Arrays.asList("/","/app.js","/app.css"));
 static final class Result { final int status; final WebSessions.S session; Result(int st,WebSessions.S s){ status=st; session=s; } }
 private static boolean ipHost(String h){ return h.matches("(\\d{1,3}\\.){3}\\d{1,3}(:\\d{1,5})?")||h.matches("localhost(:\\d{1,5})?"); }
 static Result check(Http.Request r,WebSessions sessions,long now){ String host=r.header("host");
  if(host==null||!ipHost(host)) return new Result(403,null);
  String origin=r.header("origin"); if(origin!=null&&!origin.equals("https://"+host)) return new Result(403,null);
  if(r.method.equals("GET")&&STATIC.contains(r.path)) return new Result(200,null);
  if(r.method.equals("POST")&&r.path.equals("/api/login")) return new Result(200,null);
  WebSessions.S s=sessions.get(r.cookie("sid"),now); if(s==null) return new Result(401,null);
  if(r.method.equals("POST")){ String t=r.header("x-csrf"); if(t==null||!MessageDigest.isEqual(t.getBytes(StandardCharsets.UTF_8),s.csrf.getBytes(StandardCharsets.UTF_8))) return new Result(403,null); }
  return new Result(200,s); }
}
