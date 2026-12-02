package lab.gate;
import android.security.keystore.*;
import javax.net.ssl.*; import javax.security.auth.x500.X500Principal; import java.math.BigInteger; import java.net.Socket; import java.security.*; import java.security.cert.X509Certificate; import java.security.spec.ECGenParameterSpec; import java.util.Date;
// TLS identity of the administration panel: an EC P-256 key generated inside the Android Keystore (non-exportable)
// with a self-signed certificate. Browsers will warn; the administrator compares the fingerprint shown on the terminal.
final class WebTls {
 static final String ALIAS="lab.gate.web";
 static X509Certificate certificate() throws Exception { KeyStore ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
  if(!ks.containsAlias(ALIAS)){ KeyPairGenerator g=KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC,"AndroidKeyStore"); long now=System.currentTimeMillis();
   g.initialize(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_SIGN).setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1")).setDigests(KeyProperties.DIGEST_NONE,KeyProperties.DIGEST_SHA256,KeyProperties.DIGEST_SHA384,KeyProperties.DIGEST_SHA512)
    .setCertificateSubject(new X500Principal("CN=Terminal facial (laboratorio)")).setCertificateSerialNumber(new BigInteger(64,new SecureRandom()).abs().add(BigInteger.ONE)).setCertificateNotBefore(new Date(now-86_400_000L)).setCertificateNotAfter(new Date(now+3650L*86_400_000L)).build());
   g.generateKeyPair(); }
  return (X509Certificate)ks.getCertificate(ALIAS); }
 static String fingerprint(X509Certificate c) throws Exception { StringBuilder s=new StringBuilder(); for(byte x:MessageDigest.getInstance("SHA-256").digest(c.getEncoded())){ if(s.length()>0) s.append(':'); s.append(String.format("%02X",x)); } return s.toString(); }
 static SSLContext context() throws Exception { final X509Certificate cert=certificate(); KeyStore ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null); final PrivateKey key=(PrivateKey)ks.getKey(ALIAS,null);
  X509ExtendedKeyManager km=new X509ExtendedKeyManager(){
   public String chooseServerAlias(String t,Principal[] i,Socket s){ return ALIAS; } public String chooseEngineServerAlias(String t,Principal[] i,SSLEngine e){ return ALIAS; }
   public String[] getServerAliases(String t,Principal[] i){ return new String[]{ALIAS}; } public X509Certificate[] getCertificateChain(String a){ return new X509Certificate[]{cert}; } public PrivateKey getPrivateKey(String a){ return key; }
   public String chooseClientAlias(String[] t,Principal[] i,Socket s){ return null; } public String[] getClientAliases(String t,Principal[] i){ return null; } };
  SSLContext c=SSLContext.getInstance("TLS"); c.init(new KeyManager[]{km},null,null); return c; }
}
