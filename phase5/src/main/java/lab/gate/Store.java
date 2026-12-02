package lab.gate;
import android.content.Context; import java.util.*;
// Encrypted user store: templates, user attributes and the PIN hash; never images.
// The plaintext layout is lab.gate.Gallery; the encryption is lab.gate.Vault.
// An unreadable file stops start-up; it is never replaced by an empty gallery.
final class Store {
 private final Vault vault;
 Store(Context c){ this(c,"gallery.enc"); }
 Store(Context c,String name){ vault=new Vault(c,name); }
 List<User> load(){ return vault.exists()?Gallery.decode(vault.load()):new ArrayList<>(); }
 void save(List<User> g){ vault.save(Gallery.encode(g)); }
 boolean delete(){ return vault.delete(); }
}
