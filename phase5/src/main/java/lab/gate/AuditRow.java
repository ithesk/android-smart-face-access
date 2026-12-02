package lab.gate;
import androidx.room.*;
// One audited administrative action. Never contains a password, a PIN or biometric data.
@Entity(tableName="audit")
public class AuditRow {
 @PrimaryKey(autoGenerate=true) public long id;
 public long epochMs; public String action, target, detail, prevHash, hash;
 AuditChain.Entry entry(){ return new AuditChain.Entry(epochMs,action,target,detail,prevHash,hash); }
}
