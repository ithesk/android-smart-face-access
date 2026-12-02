package lab.gate;
import java.io.*; import java.nio.charset.StandardCharsets; import java.util.*;
public class WebTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 static Http.Request req(String raw) throws IOException { return Http.parse(new ByteArrayInputStream(raw.getBytes(StandardCharsets.UTF_8))); }
 static int status(String raw){ try{ req(raw); return 200; }catch(Http.Bad e){ return e.status; }catch(IOException e){ return -1; } }
 public static void main(String[] a) throws Exception {
  long S=1_000_000_000L;
  // --- password check for the web must NOT open the terminal's administrator session
  AdminGate g=new AdminGate(); g.setup("Caoba-Lima-42","Caoba-Lima-42",0); g.lock();
  ok(g.matches("Caoba-Lima-42")&&!g.active(2*S)&&!g.matches("mala-clave-1")&&!g.matches("")&&!g.matches(null),"web check does not unlock the terminal panel");
  for(int i=0;i<12;i++) g.matches("mala-clave-1"); ok(g.login("Caoba-Lima-42",3*S).equals("ok"),"web failures cannot lock the administrator out of the terminal");
  ok(!new AdminGate().matches("x"),"no password, no web");
  Pin.Guard th=new Pin.Guard(WebGuard.LOGIN_MAX,WebGuard.LOGIN_LOCK_NS); for(int i=0;i<WebGuard.LOGIN_MAX;i++){ ok(!th.locked("web",S),"not yet"); th.failed("web",S); }
  ok(th.locked("web",2*S)&&!th.locked("web",S+WebGuard.LOGIN_LOCK_NS+1),"web login throttle");
  // --- request parsing with hard limits
  Http.Request r=req("POST /api/user?id=a%20b&x=1 HTTP/1.1\r\nHost: 192.168.1.50:8443\r\nCookie: a=1; sid=TOKEN\r\nX-CSRF: abc\r\nContent-Type: application/x-www-form-urlencoded\r\nContent-Length: 24\r\n\r\ncode=E%2B1&name=A+%C3%B1");
  ok(r.method.equals("POST")&&r.path.equals("/api/user")&&r.query.get("id").equals("a b")&&r.header("x-csrf").equals("abc")&&r.header("HOST").equals("192.168.1.50:8443"),"line and headers");
  ok(r.cookie("sid").equals("TOKEN")&&r.cookie("nope")==null&&r.form.get("code").equals("E+1")&&r.form.get("name").equals("A ñ"),"cookie and form");
  ok(status("GET / HTTP/1.1\r\nHost: x\r\n\r\n")==200&&status("GARBAGE\r\n\r\n")==400&&status("GET /../etc HTTP/1.1\r\nHost: x\r\n\r\n")==400&&status("GET /a HTTP/1.1\r\n\r\n")==400,"bad requests");
  ok(status("DELETE /a HTTP/1.1\r\nHost: x\r\n\r\n")==405,"only GET and POST");
  ok(status("POST /a HTTP/1.1\r\nHost: x\r\nContent-Length: 999999\r\n\r\n")==413&&status("POST /a HTTP/1.1\r\nHost: x\r\nContent-Length: -1\r\n\r\n")==400&&status("POST /a HTTP/1.1\r\nHost: x\r\n\r\n")==411,"body limits");
  ok(status("POST /a HTTP/1.1\r\nHost: x\r\nTransfer-Encoding: chunked\r\n\r\n")==400,"no chunked");
  ok(status("POST /a HTTP/1.1\r\nHost: x\r\nContent-Type: application/json\r\nContent-Length: 2\r\n\r\n{}")==415,"forms only");
  StringBuilder big=new StringBuilder("GET / HTTP/1.1\r\nHost: x\r\n"); for(int i=0;i<600;i++) big.append("X-P").append(i).append(": aaaaaaaaaaaaaaaaaaaa\r\n"); ok(status(big+"\r\n")==431,"header flood");
  ok(status("POST /a HTTP/1.1\r\nHost: x\r\nContent-Type: application/x-www-form-urlencoded\r\nContent-Length: 50\r\n\r\nshort")==400,"truncated body");
  // --- sessions: random tokens, idle and absolute expiry, bounded count
  WebSessions ws=new WebSessions(); WebSessions.S s1=ws.create(0), s2=ws.create(0);
  ok(s1.token.length()>=43&&s1.csrf.length()>=43&&!s1.token.equals(s2.token)&&!s1.token.equals(s1.csrf),"tokens");
  ok(ws.get(s1.token,S)==s1&&ws.get("nope",S)==null&&ws.get(null,S)==null,"lookup");
  ok(ws.get(s1.token,S+WebSessions.IDLE_NS-1)!=null&&ws.get(s1.token,S+2*WebSessions.IDLE_NS)==null,"activity extends, idle expires");
  WebSessions.S s3=ws.create(0); long t=0; while(t<WebSessions.MAX_NS){ t+=WebSessions.IDLE_NS/2; if(t<WebSessions.MAX_NS) ok(ws.get(s3.token,t)!=null,"kept alive"); } ok(ws.get(s3.token,t)==null,"absolute lifetime");
  WebSessions.S s4=ws.create(0); ws.revoke(s4.token); ok(ws.get(s4.token,1)==null,"logout");
  WebSessions many=new WebSessions(); WebSessions.S first=many.create(0); for(int i=0;i<WebSessions.MAX;i++) many.create(1+i); ok(many.get(first.token,10)==null&&many.size()==WebSessions.MAX,"oldest evicted");
  WebSessions all=new WebSessions(); WebSessions.S x=all.create(0); all.revokeAll(); ok(all.get(x.token,1)==null,"revoke all");
  // --- access rules
  WebSessions gs=new WebSessions(); WebSessions.S s=gs.create(0); String H="Host: 10.0.0.5:8443\r\n", C="Cookie: sid="+s.token+"\r\n", F="Content-Type: application/x-www-form-urlencoded\r\nContent-Length: 0\r\n";
  ok(WebGuard.check(req("GET / HTTP/1.1\r\n"+H+"\r\n"),gs,1).status==200&&WebGuard.check(req("GET /app.js HTTP/1.1\r\n"+H+"\r\n"),gs,1).status==200,"static is public");
  ok(WebGuard.check(req("POST /api/login HTTP/1.1\r\n"+H+F+"\r\n"),gs,1).status==200,"login is public");
  ok(WebGuard.check(req("GET /api/users HTTP/1.1\r\n"+H+"\r\n"),gs,1).status==401&&WebGuard.check(req("GET /api/users HTTP/1.1\r\n"+H+"Cookie: sid=forged\r\n\r\n"),gs,1).status==401,"api needs a session");
  WebGuard.Result gr=WebGuard.check(req("GET /api/users HTTP/1.1\r\n"+H+C+"\r\n"),gs,1); ok(gr.status==200&&gr.session==s,"session accepted");
  ok(WebGuard.check(req("POST /api/user HTTP/1.1\r\n"+H+C+F+"\r\n"),gs,1).status==403&&WebGuard.check(req("POST /api/user HTTP/1.1\r\n"+H+C+F+"X-CSRF: wrong\r\n\r\n"),gs,1).status==403,"writes need the CSRF token");
  ok(WebGuard.check(req("POST /api/user HTTP/1.1\r\n"+H+C+F+"X-CSRF: "+s.csrf+"\r\n\r\n"),gs,1).status==200,"write accepted");
  ok(WebGuard.check(req("POST /api/user HTTP/1.1\r\n"+H+C+F+"X-CSRF: "+s.csrf+"\r\nOrigin: https://evil.example\r\n\r\n"),gs,1).status==403&&WebGuard.check(req("POST /api/login HTTP/1.1\r\n"+H+F+"Origin: https://evil.example\r\n\r\n"),gs,1).status==403,"cross-origin refused");
  ok(WebGuard.check(req("POST /api/user HTTP/1.1\r\n"+H+C+F+"X-CSRF: "+s.csrf+"\r\nOrigin: https://10.0.0.5:8443\r\n\r\n"),gs,1).status==200,"same origin ok");
  ok(WebGuard.check(req("GET /api/users HTTP/1.1\r\nHost: rebind.example:8443\r\n"+C+"\r\n"),gs,1).status==403,"host must be an IP literal (DNS rebinding)");
  ok(WebGuard.check(req("GET /api/users HTTP/1.1\r\n"+H+C+"\r\n"),gs,WebSessions.IDLE_NS*3).status==401,"expired session");
  // --- user edits coming from a form: same validation as the terminal
  User u=new User("id1","Ana",5,new ArrayList<>()); Map<String,String> f=new HashMap<>();
  f.put("code","E7"); f.put("dept","TI"); f.put("active","1"); f.put("access","1"); f.put("days","LMXJV"); f.put("from","07:30"); f.put("to","24:00"); f.put("pin","4827");
  Edits.UserEdit e=Edits.user(u,f); ok(e.error==null&&e.user.employeeCode.equals("E7")&&e.user.access&&e.user.active&&e.user.days==0b0011111&&e.user.startMin==450&&e.user.endMin==1440&&e.user.pinHash!=null&&Pin.verify("4827",e.user.pinSalt,e.user.pinHash),"edit applied");
  ok(e.detail.contains("acceso: no→sí")&&e.detail.contains("PIN creado")&&!e.detail.contains("4827"),"audit detail without the PIN");
  f.put("pin","1234"); ok(Edits.user(u,f).error.equals("pin_no_valido"),"weak pin"); f.put("pin",""); f.put("from","25:00"); ok(Edits.user(u,f).error.equals("horario_no_valido"),"bad time");
  f.put("from","08:00"); f.put("days","LQ"); ok(Edits.user(u,f).error.equals("dias_no_validos"),"bad days");
  f.put("days",""); f.remove("active"); f.remove("access"); Edits.UserEdit e2=Edits.user(e.user,f); ok(e2.error==null&&!e2.user.active&&!e2.user.access&&e2.user.days==0&&e2.user.pinHash!=null,"unchecked boxes clear; empty pin keeps");
  f.put("remove_pin","1"); ok(Edits.user(e.user,f).user.pinHash==null&&Edits.user(e.user,f).detail.contains("PIN quitado"),"remove pin");
  f.put("code","x".repeat(65)); ok(Edits.user(u,f).error.equals("texto_demasiado_largo"),"length limit");
  // --- settings from a form
  Map<String,String> sf=new HashMap<>(); sf.put("interval_s","120"); sf.put("doubt","0.95"); sf.put("require_pin","1");
  Edits.Settings st=Edits.settings(sf); ok(st.error==null&&st.intervalS==120&&st.requirePin&&!st.sound&&Math.abs(st.doubt-0.95f)<1e-6,"settings");
  sf.put("interval_s","5"); ok(Edits.settings(sf).error!=null,"interval range"); sf.put("interval_s","60"); sf.put("doubt","0.5"); ok(Edits.settings(sf).error!=null,"doubt below threshold"); sf.put("doubt","abc"); ok(Edits.settings(sf).error!=null,"not a number");
  // --- JSON output is escaped
  ok(Json.obj("a","x\"<y","n",3,"b",true,"z",null).equals("{\"a\":\"x\\\"\\u003cy\",\"n\":3,\"b\":true,\"z\":null}"),"json");
  System.out.println("PASS web");
 }}
