package lab.gate;
import androidx.room.*; import java.util.List;
@Dao public interface AuditDao {
 @Insert long insert(AuditRow r);
 @Query("SELECT * FROM audit ORDER BY id DESC LIMIT 1") AuditRow last();
 @Query("SELECT * FROM audit ORDER BY id") List<AuditRow> all();
 @Query("SELECT COUNT(*) FROM audit") int count();
}
