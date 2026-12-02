package lab.id;
import android.content.Context; import android.security.keystore.*; import android.util.Base64;
import javax.crypto.*; import javax.crypto.spec.GCMParameterSpec; import java.io.*; import java.nio.*; import java.security.KeyStore; import java.util.*;
// Encrypted template store: AES-256-GCM with a key held in the Android Keystore (non-exportable).
// Persists only embeddings + id/name/epoch, never images. allowBackup is false at the manifest.
final class Store {
 static final class User { final String id,name; final long created; final List<float[]> templates;
  User(String id,String name,long created,List<float[]> t){ this.id=id;this.name=name;this.created=created;this.templates=t; } }
 private static final String KEY="lab.id.key"; private final File file;
 Store(Context c){ file=new File(c.getFilesDir(),"gallery.enc"); }
 private SecretKey key() throws Exception { KeyStore ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
  if(ks.containsAlias(KEY)) return ((KeyStore.SecretKeyEntry)ks.getEntry(KEY,null)).getSecretKey();
  KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
  kg.init(new KeyGenParameterSpec.Builder(KEY,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
  return kg.generateKey(); }
 private static byte[] enc(List<User> g){ ByteArrayOutputStream b=new ByteArrayOutputStream(); DataOutputStream d=new DataOutputStream(b);
  try{ d.writeInt(g.size()); for(User u:g){ d.writeUTF(u.id); d.writeUTF(u.name); d.writeLong(u.created); d.writeInt(u.templates.size());
   for(float[] t:u.templates){ d.writeInt(t.length); for(float f:t) d.writeFloat(f); } } }catch(IOException e){ throw new RuntimeException(e); } return b.toByteArray(); }
 private static List<User> dec(byte[] raw){ List<User> g=new ArrayList<>(); DataInputStream d=new DataInputStream(new ByteArrayInputStream(raw));
  try{ int n=d.readInt(); for(int i=0;i<n;i++){ String id=d.readUTF(),name=d.readUTF(); long c=d.readLong(); int tn=d.readInt(); List<float[]> ts=new ArrayList<>();
   for(int k=0;k<tn;k++){ int L=d.readInt(); float[] f=new float[L]; for(int x=0;x<L;x++) f[x]=d.readFloat(); ts.add(f); } g.add(new User(id,name,c,ts)); } }catch(IOException e){ throw new RuntimeException(e); } return g; }
 synchronized List<User> load(){ if(!file.exists()) return new ArrayList<>();
  try{ byte[] all=read(file); ByteBuffer bb=ByteBuffer.wrap(all); int ivlen=bb.getInt(); byte[] iv=new byte[ivlen]; bb.get(iv); byte[] ct=new byte[bb.remaining()]; bb.get(ct);
   Cipher ci=Cipher.getInstance("AES/GCM/NoPadding"); ci.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,iv)); return dec(ci.doFinal(ct)); }catch(Exception e){ throw new RuntimeException(e); } }
 synchronized void save(List<User> g){ try{ Cipher ci=Cipher.getInstance("AES/GCM/NoPadding"); ci.init(Cipher.ENCRYPT_MODE,key()); byte[] iv=ci.getIV(); byte[] ct=ci.doFinal(enc(g));
   ByteBuffer bb=ByteBuffer.allocate(4+iv.length+ct.length); bb.putInt(iv.length); bb.put(iv); bb.put(ct); try(FileOutputStream f=new FileOutputStream(file)){ f.write(bb.array()); f.getFD().sync(); } }catch(Exception e){ throw new RuntimeException(e); } }
 private static byte[] read(File f) throws IOException { byte[] b=new byte[(int)f.length()]; try(DataInputStream d=new DataInputStream(new FileInputStream(f))){ d.readFully(b); } return b; }
 Map<String,List<float[]>> gallery(List<User> users){ Map<String,List<float[]>> m=new LinkedHashMap<>(); for(User u:users) m.put(u.id,u.templates); return m; }
}
