package lab.gate;
import static org.junit.Assert.*;
import android.content.Context; import androidx.room.Room; import androidx.test.core.app.ApplicationProvider; import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.*; import org.junit.runner.RunWith; import java.util.*;
// Storage on the device. Uses an in-memory database and a separate gallery file: it never touches real data.
@RunWith(AndroidJUnit4.class)
public class StorageTest {
 static Event ev(String u,String kind,String result,long ms){ Event e=new Event(); e.userUuid=u; e.employeeCode="E"; e.kind=kind; e.mode="ATTENDANCE"; e.result=result; e.deviceId="d"; e.sync="PENDING"; e.epochMs=ms; e.passiveMean=0.99; return e; }
 @Test public void eventsRoundTrip(){ Context c=ApplicationProvider.getApplicationContext(); Db db=Room.inMemoryDatabaseBuilder(c,Db.class).build(); EventDao d=db.events();
  assertNull(d.lastAttendance("u1")); d.insert(ev("u1","ENTRY","ok",1000)); d.insert(ev("u2","ENTRY","ok",1500)); d.insert(ev("u1","ACCESS","ok",2000)); d.insert(ev("u1","DENIED","usuario_inactivo",2500)); long id=d.insert(ev("u1","EXIT","ok",3000));
  Event last=d.lastAttendance("u1"); assertEquals("EXIT",last.kind); assertEquals(3000,last.epochMs); assertEquals(id,last.id); assertEquals(0.99,last.passiveMean,1e-9); assertNull(last.similarity);
  assertEquals("ENTRY",d.lastAttendance("u2").kind); assertEquals(5,d.count()); assertEquals(5,d.all().size()); assertEquals("EXIT",d.recent(2).get(0).kind); assertEquals("ENTRY",d.all().get(0).row().kind); db.close(); }
 @Test public void encryptedGalleryKeepsPolicyAndPin(){ Context c=ApplicationProvider.getApplicationContext(); Store st=new Store(c,"gallery_selftest.enc");
  try{ byte[] salt=Pin.salt(); User u=new User("id1","Prueba",5L,Arrays.asList(new float[]{1,2,3})).withProfile("E-9","Lab").withPolicy(true,true,0b1010101,60,120).withPin(salt,Pin.hash("4821",salt));
   st.save(Arrays.asList(u)); User b=st.load().get(0);
   assertEquals("E-9",b.employeeCode); assertTrue(b.access); assertEquals(0b1010101,b.days); assertEquals(120,b.endMin); assertArrayEquals(new float[]{1,2,3},b.templates.get(0),0f);
   assertTrue(Pin.verify("4821",b.pinSalt,b.pinHash)); assertFalse(Pin.verify("4822",b.pinSalt,b.pinHash));
  } finally { st.delete(); } }
 @Test public void adminCredentialAndAuditOnDevice(){ Context c=ApplicationProvider.getApplicationContext(); Vault v=new Vault(c,"admin_selftest.enc");
  try{ AdminGate g=new AdminGate(); assertEquals("ok",g.setup("Caoba-Lima-42","Caoba-Lima-42",0)); g.lock(); g.login("mala-clave-9",1); v.save(g.export());
   AdminGate back=AdminGate.restore(v.load()); assertTrue(back.configured()); assertEquals(1,back.failures()); assertEquals("ok",back.login("Caoba-Lima-42",2));
  } finally { v.delete(); }
  AuditDb db=Room.inMemoryDatabaseBuilder(c,AuditDb.class).build(); db.append(1,"admin_setup","",""); db.append(2,"user_edit","u1","acceso: no→sí"); db.append(3,"pin_set","u1","");
  assertEquals(3,db.audit().count()); assertEquals(-1,AuditChain.verify(db.chain())); assertEquals(AuditChain.GENESIS,db.chain().get(0).prevHash); db.close(); }
 // TLS identity from the Keystore actually completes a handshake, and the client sees exactly that certificate.
 @Test public void keystoreTlsHandshake() throws Exception { final javax.net.ssl.SSLContext ctx=WebTls.context(); final java.security.cert.X509Certificate cert=WebTls.certificate(); assertEquals(95,WebTls.fingerprint(cert).length());
  final javax.net.ssl.SSLServerSocket ss=(javax.net.ssl.SSLServerSocket)ctx.getServerSocketFactory().createServerSocket(0,1,java.net.InetAddress.getByName("127.0.0.1"));
  Thread th=new Thread(()->{ try(java.net.Socket c=ss.accept()){ Http.Request q=Http.parse(new java.io.BufferedInputStream(c.getInputStream())); byte[] body=("path="+q.path).getBytes("UTF-8");
    c.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Length: "+body.length+"\r\nConnection: close\r\n\r\n").getBytes("ISO-8859-1")); c.getOutputStream().write(body); c.getOutputStream().flush(); }catch(Exception ignored){} }); th.start();
  final java.security.cert.X509Certificate[] seen=new java.security.cert.X509Certificate[1];
  javax.net.ssl.X509TrustManager tm=new javax.net.ssl.X509TrustManager(){ public void checkClientTrusted(java.security.cert.X509Certificate[] c,String a){} public void checkServerTrusted(java.security.cert.X509Certificate[] c,String a) throws java.security.cert.CertificateException { seen[0]=c[0]; if(!java.util.Arrays.equals(c[0].getEncoded(),cert.getEncoded())) throw new java.security.cert.CertificateException("otro certificado"); } public java.security.cert.X509Certificate[] getAcceptedIssuers(){ return new java.security.cert.X509Certificate[0]; } };
  javax.net.ssl.SSLContext cc=javax.net.ssl.SSLContext.getInstance("TLS"); cc.init(null,new javax.net.ssl.TrustManager[]{tm},null);
  try(javax.net.ssl.SSLSocket s=(javax.net.ssl.SSLSocket)cc.getSocketFactory().createSocket("127.0.0.1",ss.getLocalPort())){ s.setSoTimeout(8000); s.startHandshake(); String proto=s.getSession().getProtocol(); assertTrue(proto,proto.equals("TLSv1.3")||proto.equals("TLSv1.2"));
   s.getOutputStream().write("GET /hola HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n".getBytes("ISO-8859-1")); s.getOutputStream().flush(); java.io.ByteArrayOutputStream bo=new java.io.ByteArrayOutputStream(); byte[] buf=new byte[512]; int n; java.io.InputStream in=s.getInputStream(); try{ while((n=in.read(buf))>0) bo.write(buf,0,n); }catch(java.io.IOException end){}
   assertTrue(bo.toString("UTF-8"),bo.toString("UTF-8").endsWith("path=/hola")); assertNotNull(seen[0]); android.util.Log.i("WEBTLS","handshake "+proto+" "+s.getSession().getCipherSuite()); }
  finally{ ss.close(); th.join(3000); } }
}
