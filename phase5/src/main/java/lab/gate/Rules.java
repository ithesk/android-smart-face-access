package lab.gate;
import java.time.*;
// Attendance and access rules. Pure. Wall-clock time is used only where the rule is about the calendar
// (day change, schedule); it is not trusted for intervals inside a session.
final class Rules {
 enum Kind { ENTRY, EXIT }
 // days: bit 0 = Monday ... bit 6 = Sunday. startMin/endMin: minutes from midnight, end exclusive; start > end is an overnight window.
 static final class UserPolicy { final boolean active, access; final int days, startMin, endMin;
  UserPolicy(boolean active,boolean access,int days,int startMin,int endMin){ this.active=active; this.access=access; this.days=days; this.startMin=startMin; this.endMin=endMin; } }
 // Next attendance mark, or null when it must not be recorded (repeat inside the interval, or a clock that went backwards).
 static Kind nextAttendance(Kind last,long lastMs,long nowMs,long minIntervalMs,ZoneId zone){
  if(last==null) return Kind.ENTRY;
  if(nowMs<lastMs||nowMs-lastMs<minIntervalMs) return null;
  LocalDate a=Instant.ofEpochMilli(lastMs).atZone(zone).toLocalDate(), b=Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate();
  if(!a.equals(b)) return Kind.ENTRY; // an exit that was never marked does not turn tomorrow's arrival into an exit
  return last==Kind.ENTRY?Kind.EXIT:Kind.ENTRY; }
 static String attendanceAllowed(UserPolicy u){ return u.active?"ok":"usuario_inactivo"; }
 static String access(UserPolicy u,LocalDateTime now){
  if(!u.active) return "usuario_inactivo"; if(!u.access) return "sin_permiso";
  int dow=now.getDayOfWeek().getValue()-1, prev=(dow+6)%7, min=now.getHour()*60+now.getMinute(); boolean today=(u.days>>dow&1)==1, yesterday=(u.days>>prev&1)==1, in;
  if(u.startMin<u.endMin) in=today&&min>=u.startMin&&min<u.endMin;
  else if(u.startMin>u.endMin) in=(today&&min>=u.startMin)||(yesterday&&min<u.endMin); // the part after midnight belongs to the day the shift started
  else in=false;
  return in?"ok":"fuera_de_horario"; }
}
