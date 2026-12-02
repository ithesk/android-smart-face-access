package lab.gate;
import java.time.*; import java.time.format.DateTimeFormatter; import java.util.*;
// Shapes attendance marks for Odoo HR Attendance (hr.attendance: employee, check_in, check_out as UTC without zone).
// Mapping only. This app has no network permission; a separate, authenticated component would send it.
// The employee is matched by badge/barcode = employee code; resolving it to employee_id is the receiver's job.
final class Odoo {
 static final class Record { final String employeeCode, checkIn; String checkOut; Record(String e,String in){ employeeCode=e; checkIn=in; } }
 static final class Result { final List<Record> records=new ArrayList<>(); final List<Long> orphanExits=new ArrayList<>(); }
 private static final DateTimeFormatter F=DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
 static String utc(long ms){ return F.format(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC)); }
 static Result map(List<Export.Row> rows){ List<Export.Row> s=new ArrayList<>(rows); s.sort(Comparator.comparingLong((Export.Row r)->r.epochMs).thenComparingLong(r->r.id));
  Result out=new Result(); Map<String,Record> open=new HashMap<>();
  for(Export.Row r:s){ if(!"ok".equals(r.result)) continue;
   if("ENTRY".equals(r.kind)){ Record rec=new Record(r.employeeCode,utc(r.epochMs)); out.records.add(rec); open.put(r.userUuid,rec); } // an earlier unclosed entry stays open
   else if("EXIT".equals(r.kind)){ Record rec=open.remove(r.userUuid); if(rec==null) out.orphanExits.add(r.id); else rec.checkOut=utc(r.epochMs); } }
  return out; }
 static String json(Result r){ StringBuilder b=new StringBuilder("["); boolean first=true;
  for(Record x:r.records){ if(!first) b.append(','); first=false; b.append("{\"employee_barcode\":").append(Export.q(x.employeeCode)).append(",\"check_in\":").append(Export.q(x.checkIn)).append(",\"check_out\":").append(x.checkOut==null?"false":Export.q(x.checkOut)).append('}'); }
  return b.append(']').toString(); }
}
