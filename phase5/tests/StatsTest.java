package lab.gate;
import java.time.*; import java.util.*;
public class StatsTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 static long at(int d,int h,int m){ return LocalDateTime.of(2026,11,d,h,m).atZone(ZoneId.of("America/Santo_Domingo")).toInstant().toEpochMilli(); }
 static Export.Row r(long id,String u,long ms,String kind,String result){ return new Export.Row(id,u,"E"+u,ms,kind,kind.equals("ACCESS")||kind.equals("DENIED")&&!result.equals("ok")&&u.isEmpty()?"ACCESS":"ATTENDANCE",result,"dev","PENDING"); }
 public static void main(String[] a){ ZoneId z=ZoneId.of("America/Santo_Domingo"); List<Export.Row> rows=Arrays.asList(
   r(1,"ana",at(27,8,0),"ENTRY","ok"),                 // yesterday, never left: must not count as present today
   r(2,"ana",at(28,7,58),"ENTRY","ok"), r(3,"luis",at(28,8,5),"ENTRY","ok"), r(4,"",at(28,8,6),"DENIED","desconocido"),
   r(5,"luis",at(28,12,1),"EXIT","ok"), r(6,"luis",at(28,13,2),"ENTRY","ok"), r(7,"eva",at(28,13,30),"ENTRY","ok"), r(8,"eva",at(28,17,0),"EXIT","ok"),
   r(9,"ana",at(28,9,0),"ACCESS","ok"), r(10,"ana",at(28,9,1),"DENIED","pin_bloqueado"));
  Stats s=Stats.day(rows,at(28,18,0),z);
  ok(s.entries==4&&s.exits==2&&s.access==1&&s.denied==2,"counts for today only: "+s.entries+" "+s.exits+" "+s.access+" "+s.denied);
  ok(s.present.equals(Arrays.asList("ana","luis")),"present = last mark today is an entry, in order of arrival: "+s.present);
  ok(s.hours.length==24&&s.hours[7]==1&&s.hours[8]==1&&s.hours[9]==1&&s.hours[12]==1&&s.hours[13]==2&&s.hours[17]==1&&s.hours[0]==0,"accepted marks per local hour (rejections are not activity)");
  Stats e=Stats.day(new ArrayList<>(),at(28,18,0),z); ok(e.entries==0&&e.present.isEmpty(),"empty day");
  ok(Stats.day(rows,at(29,0,30),z).entries==0,"a new day starts empty");
  System.out.println("PASS stats");
 }}
