package lab.gate;
import android.content.Context; import android.security.keystore.*;
import javax.crypto.*; import javax.crypto.spec.GCMParameterSpec; import java.io.*; import java.nio.*; import java.security.KeyStore;
// A file encrypted with AES-256-GCM under a non-exportable Android Keystore key.
// An unreadable file is an error for the caller to handle; it is never treated as "empty".
final class Vault {
 private static final String KEY="lab.gate.key"; private final File file;
 Vault(Context c,String name){ file=new File(c.getFilesDir(),name); }
 private SecretKey key() throws Exception { KeyStore ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
  if(ks.containsAlias(KEY)) return ((KeyStore.SecretKeyEntry)ks.getEntry(KEY,null)).getSecretKey();
  KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
  kg.init(new KeyGenParameterSpec.Builder(KEY,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
  return kg.generateKey(); }
 synchronized boolean exists(){ return file.exists(); }
 synchronized byte[] load(){ try{ byte[] all=new byte[(int)file.length()]; try(DataInputStream d=new DataInputStream(new FileInputStream(file))){ d.readFully(all); }
   ByteBuffer bb=ByteBuffer.wrap(all); int ivlen=bb.getInt(); if(ivlen<12||ivlen>16) throw new IOException("iv"); byte[] iv=new byte[ivlen]; bb.get(iv); byte[] ct=new byte[bb.remaining()]; bb.get(ct);
   Cipher ci=Cipher.getInstance("AES/GCM/NoPadding"); ci.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,iv)); return ci.doFinal(ct); }catch(Exception e){ throw new IllegalStateException(file.getName()+" ilegible",e); } }
 // Temporary file + rename: a crash mid-write cannot leave a truncated file.
 synchronized void save(byte[] plain){ try{ Cipher ci=Cipher.getInstance("AES/GCM/NoPadding"); ci.init(Cipher.ENCRYPT_MODE,key()); byte[] iv=ci.getIV(); byte[] ct=ci.doFinal(plain);
   ByteBuffer bb=ByteBuffer.allocate(4+iv.length+ct.length); bb.putInt(iv.length); bb.put(iv); bb.put(ct); File tmp=new File(file.getPath()+".tmp");
   try(FileOutputStream f=new FileOutputStream(tmp)){ f.write(bb.array()); f.getFD().sync(); } if(!tmp.renameTo(file)) throw new IOException("rename"); }catch(Exception e){ throw new IllegalStateException(e); } }
 synchronized boolean delete(){ return file.delete(); }
}
