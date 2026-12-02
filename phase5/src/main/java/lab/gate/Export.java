package lab.gate;
import java.time.*; import java.time.format.DateTimeFormatter; import java.util.List;
// Event export. No names, images or biometric values: the person is a random UUID plus the employee code.
final class Export {
 static final class Row { final long id, epochMs; final String userUuid, employeeCode, kind, mode, result, deviceId, sync;
  Row(long id,String userUuid,String employeeCode,long epochMs,String kind,String mode,String result,String deviceId,String sync){ this.id=id; this.userUuid=userUuid; this.employeeCode=employeeCode; this.epochMs=epochMs; this.kind=kind; this.mode=mode; this.result=result; this.deviceId=deviceId; this.sync=sync; } }
 private static final DateTimeFormatter LOCAL=DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssxxx"), UTC=DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'");
 static String local(long ms,ZoneId z){ return LOCAL.format(Instant.ofEpochMilli(ms).atZone(z)); }
 static String utc(long ms){ return UTC.format(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC)); }
 // Quotes when needed and neutralises cells a spreadsheet would run as a formula.
 static String cell(String s){ if(s==null) s=""; if(!s.isEmpty()&&"=+-@".indexOf(s.charAt(0))>=0) s="'"+s;
  return s.contains(",")||s.contains("\"")||s.contains("\n")||s.contains("\r")?"\""+s.replace("\"","\"\"")+"\"":s; }
 static String csv(List<Row> rows,ZoneId z){ StringBuilder b=new StringBuilder("id,user_uuid,employee_code,local_time,utc_time,kind,mode,result,device_id,sync\n");
  for(Row r:rows) b.append(r.id).append(',').append(cell(r.userUuid)).append(',').append(cell(r.employeeCode)).append(',').append(local(r.epochMs,z)).append(',').append(utc(r.epochMs)).append(',')
   .append(cell(r.kind)).append(',').append(cell(r.mode)).append(',').append(cell(r.result)).append(',').append(cell(r.deviceId)).append(',').append(cell(r.sync)).append('\n'); return b.toString(); }
 static String q(String s){ if(s==null) s=""; StringBuilder b=new StringBuilder("\""); for(char c:s.toCharArray()){ if(c=='"'||c=='\\') b.append('\\').append(c); else if(c<0x20) b.append(String.format("\\u%04x",(int)c)); else b.append(c); } return b.append('"').toString(); }
 static String json(List<Row> rows,ZoneId z){ StringBuilder b=new StringBuilder("["); boolean first=true;
  for(Row r:rows){ if(!first) b.append(','); first=false; b.append("{\"id\":").append(r.id).append(",\"user_uuid\":").append(q(r.userUuid)).append(",\"employee_code\":").append(q(r.employeeCode)).append(",\"local_time\":").append(q(local(r.epochMs,z)))
   .append(",\"utc_time\":").append(q(utc(r.epochMs))).append(",\"kind\":").append(q(r.kind)).append(",\"mode\":").append(q(r.mode)).append(",\"result\":").append(q(r.result)).append(",\"device_id\":").append(q(r.deviceId)).append(",\"sync\":").append(q(r.sync)).append('}'); }
  return b.append(']').toString(); }
}
