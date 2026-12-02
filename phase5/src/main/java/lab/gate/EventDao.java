package lab.gate;
import androidx.room.*; import java.util.List;
@Dao public interface EventDao {
 @Insert long insert(Event e);
 @Query("SELECT * FROM events WHERE userUuid=:uuid AND kind IN ('ENTRY','EXIT') AND result='ok' ORDER BY epochMs DESC, id DESC LIMIT 1") Event lastAttendance(String uuid);
 @Query("SELECT * FROM events ORDER BY id") List<Event> all();
 @Query("SELECT * FROM events ORDER BY id DESC LIMIT :n") List<Event> recent(int n);
 @Query("SELECT COUNT(*) FROM events") int count();
 @Query("SELECT * FROM events WHERE epochMs>=:fromMs ORDER BY id") List<Event> since(long fromMs);
}
