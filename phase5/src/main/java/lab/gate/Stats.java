package lab.gate;
import java.time.*; import java.util.*;
// Today's activity for the administration dashboard. Pure. "Today" is the local calendar day of `nowMs`.
final class Stats {
 int entries, exits, access, denied; final int[] hours=new int[24]; final List<String> present=new ArrayList<>(); // user UUIDs, in order of arrival
 static Stats day(List<Export.Row> rows,long nowMs,ZoneId zone){ Stats s=new Stats(); LocalDate today=Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate();
  List<Export.Row> sorted=new ArrayList<>(rows); sorted.sort(Comparator.comparingLong((Export.Row r)->r.epochMs).thenComparingLong(r->r.id)); LinkedHashMap<String,Boolean> in=new LinkedHashMap<>();
  for(Export.Row r:sorted){ ZonedDateTime t=Instant.ofEpochMilli(r.epochMs).atZone(zone); if(!t.toLocalDate().equals(today)) continue; boolean ok="ok".equals(r.result);
   if("DENIED".equals(r.kind)||!ok){ s.denied++; continue; } s.hours[t.getHour()]++;
   if("ENTRY".equals(r.kind)){ s.entries++; in.remove(r.userUuid); in.put(r.userUuid,true); } else if("EXIT".equals(r.kind)){ s.exits++; in.remove(r.userUuid); } else if("ACCESS".equals(r.kind)) s.access++; }
  s.present.addAll(in.keySet()); return s; }
}
