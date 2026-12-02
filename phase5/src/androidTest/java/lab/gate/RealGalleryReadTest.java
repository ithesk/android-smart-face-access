package lab.gate;
import android.content.Context; import androidx.test.core.app.ApplicationProvider; import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.*; import org.junit.runner.RunWith; import java.util.List;
// Read-only check that the gallery already on the device still opens after an update. Prints counts only.
@RunWith(AndroidJUnit4.class)
public class RealGalleryReadTest {
 @Test public void existingGalleryStillOpens(){ Context c=ApplicationProvider.getApplicationContext(); List<User> us=new Store(c).load(); int t=0,pins=0,access=0; for(User u:us){ t+=u.templates.size(); if(u.pinHash!=null) pins++; if(u.access) access++; }
  System.out.println("GALLERY users="+us.size()+" templates="+t+" with_pin="+pins+" with_access="+access); }
}
