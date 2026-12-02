package lab.gate;
import android.content.Context; import androidx.room.*;
@Database(entities={Event.class},version=1,exportSchema=false)
public abstract class Db extends RoomDatabase {
 public abstract EventDao events();
 static Db open(Context c){ return Room.databaseBuilder(c.getApplicationContext(),Db.class,"events.db").build(); }
}
