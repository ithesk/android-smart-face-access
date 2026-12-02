package lab.gate;
import android.content.Context; import androidx.room.*; import java.util.*;
// Separate database file for the audit history, so the event schema can evolve independently.
@Database(entities={AuditRow.class},version=1,exportSchema=false)
public abstract class AuditDb extends RoomDatabase {
 public abstract AuditDao audit();
 static AuditDb open(Context c){ return Room.databaseBuilder(c.getApplicationContext(),AuditDb.class,"audit.db").build(); }
 // Appends one chained entry. Callers serialise this on a single thread.
 synchronized void append(long epochMs,String action,String target,String detail){ AuditRow last=audit().last(); AuditChain.Entry e=AuditChain.next(last==null?AuditChain.GENESIS:last.hash,epochMs,action,target==null?"":target,detail==null?"":detail);
  AuditRow r=new AuditRow(); r.epochMs=e.epochMs; r.action=e.action; r.target=e.target; r.detail=e.detail; r.prevHash=e.prevHash; r.hash=e.hash; audit().insert(r); }
 List<AuditChain.Entry> chain(){ List<AuditChain.Entry> l=new ArrayList<>(); for(AuditRow r:audit().all()) l.add(r.entry()); return l; }
}
