package lab.gate;
import java.time.*;
// What happens after biometrics succeed: attendance mark, or access rules plus the second factor.
// Pure. It decides and reports; it never actuates anything.
final class Desk {
 static final class Outcome { final String type, reason; final Rules.Kind kind; final int remaining; // type: ATTENDANCE, DUPLICATE, ASK_PIN, RETRY, ACCESS, DENIED, COMBINED (kind = mark to record or null; reason = door: none, ok, pin, or why not)
  Outcome(String type,String reason,Rules.Kind kind,int remaining){ this.type=type; this.reason=reason; this.kind=kind; this.remaining=remaining; } }
 private static Outcome denied(String r){ return new Outcome("DENIED",r,null,0); }
 long minIntervalMs=60_000, pinWindowNs=20_000_000_000L; boolean requirePin=true;
 private final Pin.Guard guard=new Pin.Guard(3,60_000_000_000L); private Pin.Pending pending;
 Outcome authorized(Policy.Mode m,User u,long wallMs,long nowNs,ZoneId zone,Rules.Kind lastKind,long lastMs){ pending=null;
  if(u==null) return denied("usuario_desconocido");
  if(m==Policy.Mode.ATTENDANCE){ String r=Rules.attendanceAllowed(u.policy()); if(!r.equals("ok")) return denied(r);
   Rules.Kind k=Rules.nextAttendance(lastKind,lastMs,wallMs,minIntervalMs,zone); return k==null?new Outcome("DUPLICATE","reciente",null,0):new Outcome("ATTENDANCE","ok",k,0); }
  if(m==Policy.Mode.COMBINED){ String r=Rules.attendanceAllowed(u.policy()); if(!r.equals("ok")) return denied(r);
   Rules.Kind k=Rules.nextAttendance(lastKind,lastMs,wallMs,minIntervalMs,zone); // null: a repeat, nothing to record
   String door=Rules.access(u.policy(),Instant.ofEpochMilli(wallMs).atZone(zone).toLocalDateTime()); int left=0;
   if(door.equals("sin_permiso")) door="none"; // not everyone is meant to enter: no message, no denial
   else if(door.equals("ok")&&requirePin){ if(u.pinHash==null||u.pinSalt==null) door="sin_segundo_factor"; else if(guard.locked(u.id,nowNs)) door="pin_bloqueado"; else { pending=new Pin.Pending(u.id,nowNs,pinWindowNs); door="pin"; left=guard.remaining(u.id); } }
   return new Outcome("COMBINED",door,k,left); }
  if(m!=Policy.Mode.ACCESS) return denied("modo");
  String r=Rules.access(u.policy(),Instant.ofEpochMilli(wallMs).atZone(zone).toLocalDateTime()); if(!r.equals("ok")) return denied(r);
  if(!requirePin) return new Outcome("ACCESS","ok",null,0);
  if(u.pinHash==null||u.pinSalt==null) return denied("sin_segundo_factor");
  if(guard.locked(u.id,nowNs)) return denied("pin_bloqueado");
  pending=new Pin.Pending(u.id,nowNs,pinWindowNs); return new Outcome("ASK_PIN","pin",null,guard.remaining(u.id)); }
 boolean awaitingPin(){ return pending!=null; }
 Outcome pin(User u,String entered,long nowNs){
  if(pending==null||u==null||!pending.usable(u.id,nowNs)){ pending=null; return denied("pin_tiempo"); }
  if(guard.locked(u.id,nowNs)){ pending=null; return denied("pin_bloqueado"); }
  if(Pin.verify(entered,u.pinSalt,u.pinHash)){ guard.succeeded(u.id); pending=null; return new Outcome("ACCESS","ok",null,0); }
  guard.failed(u.id,nowNs); if(guard.locked(u.id,nowNs)){ pending=null; return denied("pin_bloqueado"); }
  return new Outcome("RETRY","pin_incorrecto",null,guard.remaining(u.id)); }
 Outcome cancelPin(){ pending=null; return denied("pin_cancelado"); }
 Outcome expirePin(){ pending=null; return denied("pin_tiempo"); }
}
