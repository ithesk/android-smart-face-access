package lab.gate;
import androidx.room.*;
// One attendance or access result. The person is a random UUID plus the employee code; no name, image or template.
@Entity(tableName="events",indices={@Index({"userUuid","epochMs"})})
public class Event {
 @PrimaryKey(autoGenerate=true) public long id;
 public String userUuid, employeeCode, kind, mode, result, deviceId, sync; // kind: ENTRY, EXIT, ACCESS, DENIED; result: ok or the reason
 public long epochMs; public Double passiveMean, similarity;
 Export.Row row(){ return new Export.Row(id,userUuid,employeeCode,epochMs,kind,mode,result,deviceId,sync); }
}
