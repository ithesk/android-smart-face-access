package lab.gate;
// Session state machine over per-frame policy decisions. Monotonic ns only.
// - Authorization needs `streak` consecutive AUTHORIZED frames for the same identity.
// - A liveness failure denies at once and latches for `holdNs`; later good frames cannot rescue it.
// - Identity rejections need the same streak before a denial latches.
// - The Gate suppresses a second authorization of the same identity inside its cooldown.
final class Session {
 enum State { IDLE, QUALITY_CHECK, PASSIVE_LIVENESS, ACTIVE_CHALLENGE, IDENTITY_MATCHING, AUTHORIZED, DENIED, COOLDOWN, ERROR }
 private final int streak; private final long holdNs; private final Gate gate;
 State state=State.IDLE; String reason="", id; boolean fired;
 private int okRun, denyRun; private String runId, denyReason; private long holdUntil=Long.MIN_VALUE;
 Session(int streak,long holdNs,Gate gate){ this.streak=streak; this.holdNs=holdNs; this.gate=gate; }
 private void clear(){ okRun=0; denyRun=0; runId=null; denyReason=null; }
 private State hold(State s,String r,String who,long now){ state=s; reason=r; id=who; holdUntil=now+holdNs; clear(); return s; }
 boolean holding(long now){ return now<holdUntil; }
 State error(long now){ fired=false; return hold(State.ERROR,"error",null,now); }
 State feed(Policy.Decision d,long now){ fired=false;
  if(now<holdUntil) return state;
  if(d.status==Policy.Status.AUTHORIZED){ denyRun=0; denyReason=null;
   if(d.id!=null&&d.id.equals(runId)) okRun++; else { runId=d.id; okRun=1; }
   if(okRun<streak){ reason="confirmando"; id=null; return state=State.IDENTITY_MATCHING; }
   if(gate.event(d,now)){ State s=hold(State.AUTHORIZED,"ok",d.id,now); fired=true; return s; }
   return hold(State.COOLDOWN,"reciente",d.id,now); }
  okRun=0; runId=null; id=null;
  if(d.status==Policy.Status.DENIED){
   if(d.reason.equals("vida_pasiva")||d.reason.equals("vida_activa")) return hold(State.DENIED,d.reason,null,now);
   if(d.reason.equals(denyReason)) denyRun++; else { denyReason=d.reason; denyRun=1; }
   if(denyRun>=streak) return hold(State.DENIED,d.reason,null,now);
   reason="confirmando"; return state=State.IDENTITY_MATCHING; }
  denyRun=0; denyReason=null; reason=d.reason;
  switch(d.reason){ case "calidad": return state=State.QUALITY_CHECK; case "vida_pasiva_pendiente": return state=State.PASSIVE_LIVENESS;
   case "desafio": return state=State.ACTIVE_CHALLENGE; case "identificando": return state=State.IDENTITY_MATCHING; default: return state=State.IDLE; } }
}
