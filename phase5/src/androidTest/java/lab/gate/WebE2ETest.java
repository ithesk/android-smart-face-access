package lab.gate;
import static org.junit.Assert.*; import static org.junit.Assume.*;
import androidx.test.core.app.ActivityScenario; import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test; import org.junit.runner.RunWith;
import javax.net.ssl.*; import java.io.*; import java.security.cert.*; import java.util.*; import java.util.concurrent.*;
// End-to-end check of the administration panel over real TLS, against the running activity.
// Runs only in the `terminal` variant, on a throwaway install with synthetic data: it never touches the lab gallery.
@RunWith(AndroidJUnit4.class) public class WebE2ETest {
 static final String PW="Prueba-E2E-9173"; SSLSocketFactory sf; String cookie="", csrf="";
 static final class R { int status; String head, body; }
 R call(String method,String path,String host,String extraHeaders,String form) throws Exception { try(SSLSocket s=(SSLSocket)sf.createSocket("127.0.0.1",Web.PORT)){ s.setSoTimeout(15000);
   byte[] body=form==null?new byte[0]:form.getBytes("UTF-8"); StringBuilder h=new StringBuilder(method+" "+path+" HTTP/1.1\r\nHost: "+host+"\r\n"); if(!cookie.isEmpty()) h.append("Cookie: sid=").append(cookie).append("\r\n"); h.append(extraHeaders);
   if(method.equals("POST")) h.append("Content-Type: application/x-www-form-urlencoded\r\nContent-Length: ").append(body.length).append("\r\n"); h.append("\r\n");
   OutputStream o=s.getOutputStream(); o.write(h.toString().getBytes("ISO-8859-1")); o.write(body); o.flush(); ByteArrayOutputStream bo=new ByteArrayOutputStream(); byte[] buf=new byte[4096]; int n; InputStream in=s.getInputStream(); try{ while((n=in.read(buf))>0) bo.write(buf,0,n); }catch(IOException end){}
   String all=bo.toString("UTF-8"); int i=all.indexOf("\r\n\r\n"); R r=new R(); r.head=all.substring(0,i); r.body=all.substring(i+4); r.status=Integer.parseInt(r.head.substring(9,12)); return r; } }
 R get(String p) throws Exception { return call("GET",p,"127.0.0.1:"+Web.PORT,"",null); }
 R post(String p,String form) throws Exception { return call("POST",p,"127.0.0.1:"+Web.PORT,"X-CSRF: "+csrf+"\r\n",form); }
 @Test public void panelOverTls() throws Exception { assumeFalse("solo en la variante terminal, con datos desechables",BuildConfig.LAB);
  final Main[] ref=new Main[1]; try(ActivityScenario<Main> sc=ActivityScenario.launch(Main.class)){ sc.onActivity(a->ref[0]=a); final Main a=ref[0]; assertNotNull(a.web); assertTrue("instalación desechable",a.users.isEmpty()&&!a.gate().configured());
   final AdminGate gate=new AdminGate(); assertEquals("ok",gate.setup(PW,PW,0)); gate.lock(); a.gateRef[0]=gate; // in memory only
   final String uid=UUID.randomUUID().toString(); a.analysis.submit(()->{ List<User> nu=new ArrayList<>(a.users); nu.add(new User(uid,"Sintético <b>",System.currentTimeMillis(),Collections.singletonList(new float[128]))); a.store.save(nu); a.users=nu; }).get(10,TimeUnit.SECONDS);
   assertFalse("apagada por defecto",a.web.running()); Web.PORT=8444; a.web.start(); assertTrue(a.web.running());
   final X509Certificate cert=WebTls.certificate(); X509TrustManager tm=new X509TrustManager(){ public void checkClientTrusted(X509Certificate[] c,String t){} public void checkServerTrusted(X509Certificate[] c,String t) throws CertificateException { if(!Arrays.equals(c[0].getEncoded(),cert.getEncoded())) throw new CertificateException(); } public X509Certificate[] getAcceptedIssuers(){ return new X509Certificate[0]; } };
   SSLContext cc=SSLContext.getInstance("TLS"); cc.init(null,new TrustManager[]{tm},null); sf=cc.getSocketFactory();
   // static page and security headers
   R r=get("/"); assertEquals(200,r.status); assertTrue(r.body.contains("Terminal facial")); assertTrue(r.head.contains("Content-Security-Policy: default-src 'none'")&&r.head.contains("X-Frame-Options: DENY")&&r.head.contains("Cache-Control: no-store"));
   assertEquals(200,get("/app.js").status); assertEquals(200,get("/app.css").status); assertEquals(401,get("/nope").status);
   // nothing without a session
   for(String p:new String[]{"/api/users","/api/state","/api/events","/api/audit","/api/export?kind=csv"}) assertEquals(p,401,get(p).status);
   assertEquals(401,post("/api/user","id="+uid).status); assertEquals(401,post("/api/mode","mode=ACCESS").status);
   assertEquals(403,call("GET","/api/users","rebind.example:8443","",null).status); assertEquals(405,call("PUT","/api/users","127.0.0.1:"+Web.PORT,"",null).status);
   // login
   assertEquals(401,post("/api/login","password=incorrecta-1").status);
   r=post("/api/login","password="+PW); assertEquals(200,r.status); assertTrue(r.head.contains("HttpOnly; Secure; SameSite=Strict"));
   int i=r.head.indexOf("sid=")+4; cookie=r.head.substring(i,r.head.indexOf(';',i)); i=r.body.indexOf("\"csrf\":\"")+8; String token=r.body.substring(i,r.body.indexOf('"',i)); assertTrue(cookie.length()>=43&&token.length()>=43);
   assertFalse("la web no abre el panel del terminal",gate.active(System.nanoTime()));
   // reads
   r=get("/api/users"); assertEquals(200,r.status); assertTrue(r.body,r.body.contains("Sint\u00e9tico \\u003cb\\u003e")&&r.body.contains("\"templates\":1")); assertFalse(r.body.contains("pinHash")||r.body.contains("0.0,"));
   r=get("/api/state"); assertEquals(200,r.status); assertTrue(r.body.contains("\"mode\":\"ATTENDANCE\"")&&r.body.contains("\"lab\":false"));
   // writes need the CSRF token
   csrf=""; assertEquals(403,post("/api/user","id="+uid+"&from=08:00&to=18:00").status); csrf="falso"; assertEquals(403,post("/api/mode","mode=ACCESS").status); csrf=token;
   assertEquals(403,call("POST","/api/mode","127.0.0.1:"+Web.PORT,"X-CSRF: "+csrf+"\r\nOrigin: https://evil.example\r\n","mode=ACCESS").status); assertEquals(Policy.Mode.ATTENDANCE,a.mode);
   // user edit, with the same validation as the terminal
   assertEquals(400,post("/api/user","id="+uid+"&from=08:00&to=18:00&pin=1234").status); assertNull(a.find(uid).pinHash);
   assertEquals(404,post("/api/user","id=no-existe&from=08:00&to=18:00").status);
   assertEquals(200,post("/api/user","id="+uid+"&code=E7&dept=TI&active=1&access=1&days=LMXJV&from=07:30&to=24:00&pin=4827").status);
   User u=a.find(uid); assertTrue(u.access&&u.active&&u.employeeCode.equals("E7")&&u.startMin==450&&u.endMin==1440&&Pin.verify("4827",u.pinSalt,u.pinHash)); assertEquals(1,new Store(a).load().size()); assertTrue(new Store(a).load().get(0).access);
   // mode and settings
   assertEquals(400,post("/api/mode","mode=LAB").status); assertEquals(400,post("/api/mode","mode=XYZ").status); assertEquals(200,post("/api/mode","mode=ACCESS").status); assertEquals(Policy.Mode.ACCESS,a.mode);
   assertEquals(400,post("/api/settings","interval_s=5&doubt=0.97").status); assertEquals(200,post("/api/settings","interval_s=120&doubt=0.95&require_pin=1").status); assertEquals(120,a.prefs.getInt("interval_s",0)); assertFalse(a.prefs.getBoolean("sound",true));
   // kiosk: without the device-owner role the panel must say so instead of pretending
   csrf=""; assertEquals(403,post("/api/kiosk","on=1").status); csrf=token; r=post("/api/kiosk","on=1"); assertEquals(200,r.status); assertTrue(r.body,r.body.contains("NEEDS_OWNER")); assertTrue(get("/api/state").body.contains("\"kiosk\":\"NEEDS_OWNER\",\"kiosk_owner\":false"));
   assertEquals(200,post("/api/kiosk","on=0").status); assertTrue(get("/api/state").body.contains("\"kiosk\":\"OFF\""));
   // power: validated, stored, and the charge limits only written to a file (no root in the app)
   assertEquals(400,post("/api/power","standby_s=5&dim=3&bright=0&charge_low=45&charge_high=50&charge_temp=42").status); assertEquals(400,post("/api/power","standby_s=60&dim=3&bright=0&charge_low=45&charge_high=46&charge_temp=42&charge_on=1").status);
   assertEquals(200,post("/api/power","standby_s=30&dim=5&bright=70&charge_low=45&charge_high=50&charge_temp=42&charge_on=1").status); assertEquals(30,a.prefs.getInt("standby_s",0)); assertTrue(a.prefs.getBoolean("charge_on",false));
   { byte[] cf=new byte[64]; int n; try(java.io.FileInputStream in=new java.io.FileInputStream(Charge.conf(a))){ n=in.read(cf); } assertEquals("on=1\nlow=45\nhigh=50\nmaxtemp=42\n",new String(cf,0,n,"US-ASCII")); }
   assertTrue(get("/api/state").body.contains("\"charge\":{\"fresh\":\"0\"")); assertEquals(200,post("/api/power","standby_s=0&dim=3&bright=0&charge_low=45&charge_high=50&charge_temp=42").status);
   // export and audit
   r=get("/api/export?kind=csv"); assertEquals(200,r.status); assertTrue(r.head.contains("attachment; filename=\"eventos-")&&r.body.startsWith("id,user_uuid")); assertEquals(200,get("/api/export?kind=odoo").status); assertEquals(400,get("/api/export?kind=exe").status);
   assertEquals(200,get("/api/events").status); Thread.sleep(800);
   r=get("/api/audit"); assertEquals(200,r.status); assertTrue(r.body,r.body.contains("web_usuario_editado")&&r.body.contains("web_entrada")&&r.body.contains("web_modo")&&r.body.contains("web_clave_incorrecta")&&r.body.contains("desde 127.0.0.1")&&r.body.contains("\"broken_at\":null")); assertFalse("el PIN no se audita",r.body.contains("4827")); assertFalse(r.body.contains(PW));
   // delete, logout
   assertEquals(200,post("/api/user/delete","id="+uid).status); assertNull(a.find(uid)); assertTrue(new Store(a).load().isEmpty());
   assertEquals(200,post("/api/logout","").status); assertEquals(401,get("/api/users").status); cookie="";
   // throttle: the web locks itself, not the administrator at the terminal
   int last=0; for(int k=0;k<WebGuard.LOGIN_MAX;k++) last=post("/api/login","password=incorrecta-"+k).status; assertEquals(429,last); assertEquals(429,post("/api/login","password="+PW).status);
   assertEquals("ok",gate.login(PW,System.nanoTime())); gate.lock();
   // off means off
   a.web.stop(); assertFalse(a.web.running()); try{ get("/"); fail("sigue escuchando"); }catch(IOException expected){}
   a.prefs.edit().clear().commit(); } }
}
