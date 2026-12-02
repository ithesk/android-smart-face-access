package lab.gate;
import java.time.*; import java.util.*;
public class RulesTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 static long at(String iso){ return LocalDateTime.parse(iso).atZone(ZoneId.of("America/Santo_Domingo")).toInstant().toEpochMilli(); }
 public static void main(String[] a) throws Exception {
  ZoneId z=ZoneId.of("America/Santo_Domingo"); long MIN=60_000;
  // --- attendance: entry/exit alternate, duplicates inside the interval are dropped, a new local day starts with an entry
  ok(Rules.nextAttendance(null,0,at("2026-11-27T08:00:00"),5*MIN,z)==Rules.Kind.ENTRY,"first is entry");
  ok(Rules.nextAttendance(Rules.Kind.ENTRY,at("2026-11-27T08:00:00"),at("2026-11-27T08:03:00"),5*MIN,z)==null,"duplicate dropped");
  ok(Rules.nextAttendance(Rules.Kind.ENTRY,at("2026-11-27T08:00:00"),at("2026-11-27T17:00:00"),5*MIN,z)==Rules.Kind.EXIT,"exit after entry");
  ok(Rules.nextAttendance(Rules.Kind.EXIT,at("2026-11-27T12:00:00"),at("2026-11-27T13:00:00"),5*MIN,z)==Rules.Kind.ENTRY,"entry after exit");
  ok(Rules.nextAttendance(Rules.Kind.ENTRY,at("2026-11-27T08:00:00"),at("2026-11-28T08:00:00"),5*MIN,z)==Rules.Kind.ENTRY,"forgotten exit: new day starts with entry");
  ok(Rules.nextAttendance(Rules.Kind.ENTRY,at("2026-11-27T23:58:00"),at("2026-11-28T00:01:00"),5*MIN,z)==null,"interval still applies across midnight");
  ok(Rules.nextAttendance(Rules.Kind.ENTRY,at("2026-11-27T10:00:00"),at("2026-11-27T09:00:00"),5*MIN,z)==null,"clock moved backwards: refuse to guess");
  // --- access: active user, permission, schedule (including overnight windows)
  Rules.UserPolicy day=new Rules.UserPolicy(true,true,0b0011111,8*60,18*60); // Mon-Fri 08:00-18:00
  ok(Rules.access(day,LocalDateTime.parse("2026-11-27T09:00:00")).equals("ok"),"friday in hours");
  ok(Rules.access(day,LocalDateTime.parse("2026-11-27T18:00:00")).equals("fuera_de_horario"),"end is exclusive");
  ok(Rules.access(day,LocalDateTime.parse("2026-11-28T09:00:00")).equals("fuera_de_horario"),"saturday");
  ok(Rules.access(new Rules.UserPolicy(false,true,0b1111111,0,1440),LocalDateTime.parse("2026-11-27T09:00:00")).equals("usuario_inactivo"),"inactive");
  ok(Rules.access(new Rules.UserPolicy(true,false,0b1111111,0,1440),LocalDateTime.parse("2026-11-27T09:00:00")).equals("sin_permiso"),"no permission");
  Rules.UserPolicy night=new Rules.UserPolicy(true,true,0b0010000,22*60,6*60); // Friday 22:00 -> Saturday 06:00
  ok(Rules.access(night,LocalDateTime.parse("2026-11-27T23:00:00")).equals("ok"),"night shift, same day");
  ok(Rules.access(night,LocalDateTime.parse("2026-11-28T05:00:00")).equals("ok"),"night shift, after midnight belongs to friday");
  ok(Rules.access(night,LocalDateTime.parse("2026-11-28T23:00:00")).equals("fuera_de_horario"),"saturday night not allowed");
  ok(Rules.access(night,LocalDateTime.parse("2026-11-27T05:00:00")).equals("fuera_de_horario"),"friday early morning belongs to thursday");
  ok(Rules.attendanceAllowed(new Rules.UserPolicy(false,false,0,0,0)).equals("usuario_inactivo")&&Rules.attendanceAllowed(new Rules.UserPolicy(true,false,0,0,0)).equals("ok"),"attendance needs an active user only");
  // --- PIN: format, salted slow hash, verification
  ok(Pin.valid("4821")&&Pin.valid("48210973")&&!Pin.valid("482")&&!Pin.valid("482109731")&&!Pin.valid("48a1")&&!Pin.valid(null),"format 4-8 digits");
  ok(!Pin.valid("1111")&&!Pin.valid("1234")&&!Pin.valid("4321")&&!Pin.valid("0000"),"trivial pins rejected");
  byte[] s1=Pin.salt(), s2=Pin.salt(); ok(s1.length==16&&!Arrays.equals(s1,s2),"random salt");
  byte[] h=Pin.hash("4821",s1); ok(h.length==32&&!Arrays.equals(h,Pin.hash("4821",s2))&&Arrays.equals(h,Pin.hash("4821",s1)),"salted and deterministic");
  ok(Pin.verify("4821",s1,h)&&!Pin.verify("4822",s1,h)&&!Pin.verify("",s1,h)&&!Pin.verify("4821",s1,null)&&!Pin.verify("4821",null,h),"verify");
  // --- PIN guard: three failures lock the user for a while (monotonic clock), success clears the count
  long S=1_000_000_000L; Pin.Guard g=new Pin.Guard(3,60*S);
  ok(!g.locked("u",0),"open"); g.failed("u",1*S); g.failed("u",2*S); ok(!g.locked("u",3*S)&&g.remaining("u")==1,"two failures");
  g.failed("u",3*S); ok(g.locked("u",4*S)&&g.locked("u",62*S)&&!g.locked("u",64*S),"locked for 60 s after the third");
  ok(!g.locked("other",4*S),"per user"); g.failed("u",70*S); g.succeeded("u"); ok(g.remaining("u")==3,"success clears");
  // --- second-factor window: bound to the identity that passed biometrics and short-lived
  Pin.Pending p=new Pin.Pending("u",10*S,20*S); ok(p.usable("u",15*S)&&!p.usable("v",15*S)&&!p.usable("u",31*S),"pending pin window");
  // --- export: CSV escaping and JSON
  List<Export.Row> rows=Arrays.asList(new Export.Row(1,"uuid-1","E-01",at("2026-11-27T08:00:00"),"ENTRY","ATTENDANCE","ok","dev-1","PENDING"),
                                      new Export.Row(2,"uuid-2","E,\"02\"",at("2026-11-27T08:05:00"),"ACCESS","ACCESS","pin_incorrecto","dev-1","PENDING"));
  String csv=Export.csv(rows,z); String[] lines=csv.split("\n");
  ok(lines[0].equals("id,user_uuid,employee_code,local_time,utc_time,kind,mode,result,device_id,sync"),"csv header");
  ok(lines[1].equals("1,uuid-1,E-01,2026-11-27T08:00:00-04:00,2026-11-27T12:00:00Z,ENTRY,ATTENDANCE,ok,dev-1,PENDING"),"csv row: "+lines[1]);
  ok(lines[2].contains(",\"E,\"\"02\"\"\","),"csv quoting: "+lines[2]);
  ok(Export.csv(Arrays.asList(new Export.Row(3,"u","=cmd()",0,"ENTRY","ATTENDANCE","ok","d","PENDING")),z).contains(",'=cmd(),"),"formula injection neutralised");
  String json=Export.json(rows,z); ok(json.startsWith("[{\"id\":1,\"user_uuid\":\"uuid-1\"")&&json.contains("\"employee_code\":\"E,\\\"02\\\"\"")&&json.endsWith("}]"),"json: "+json);
  // --- Odoo hr.attendance mapping: pairs entry/exit per employee, UTC without zone, open and orphan cases
  List<Export.Row> att=Arrays.asList(
   new Export.Row(1,"u1","E-01",at("2026-11-27T08:00:00"),"ENTRY","ATTENDANCE","ok","d","PENDING"),
   new Export.Row(2,"u2","E-02",at("2026-11-27T08:10:00"),"ENTRY","ATTENDANCE","ok","d","PENDING"),
   new Export.Row(3,"u1","E-01",at("2026-11-27T17:00:00"),"EXIT","ATTENDANCE","ok","d","PENDING"),
   new Export.Row(4,"u3","E-03",at("2026-11-27T17:30:00"),"EXIT","ATTENDANCE","ok","d","PENDING"),
   new Export.Row(5,"u1","E-01",at("2026-11-27T09:00:00"),"ACCESS","ACCESS","ok","d","PENDING"),
   new Export.Row(6,"u4","E-04",at("2026-11-27T09:30:00"),"ENTRY","ATTENDANCE","usuario_inactivo","d","PENDING"));
  Odoo.Result o=Odoo.map(att);
  ok(o.records.size()==2&&o.orphanExits.size()==1&&o.orphanExits.get(0)==4,"pairs and orphans");
  ok(o.records.get(0).employeeCode.equals("E-01")&&o.records.get(0).checkIn.equals("2026-11-27 12:00:00")&&"2026-11-27 21:00:00".equals(o.records.get(0).checkOut),"closed record in UTC");
  ok(o.records.get(1).employeeCode.equals("E-02")&&o.records.get(1).checkOut==null,"open record");
  ok(Odoo.json(o).equals("[{\"employee_barcode\":\"E-01\",\"check_in\":\"2026-11-27 12:00:00\",\"check_out\":\"2026-11-27 21:00:00\"},{\"employee_barcode\":\"E-02\",\"check_in\":\"2026-11-27 12:10:00\",\"check_out\":false}]"),"odoo json: "+Odoo.json(o));
  System.out.println("PASS rules");
 }}
