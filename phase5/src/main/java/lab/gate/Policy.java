package lab.gate;
// Authorization policy. All mandatory conditions for the mode must pass; a good identity match can
// NEVER compensate a failed passive liveness. Pure and side-effect-free; the caller actuates nothing.
final class Policy {
 enum Mode { ATTENDANCE, ACCESS, LAB, COMBINED } // COMBINED: attendance for everyone, plus the door for whoever may enter
 enum Active { NOT_REQUIRED, PENDING, PASSED, FAILED }
 enum IdState { OK, AMBIGUOUS, UNKNOWN, NONE }
 enum Status { PENDING, AUTHORIZED, DENIED }
 static final class Decision { final Status status; final String reason,id; Decision(Status s,String r,String id){ status=s;reason=r;this.id=id; } }
 static final double FRONTAL_YAW=10;
 // MiniFASNet is only validated near-frontal. With a known pose beyond FRONTAL_YAW the passive score is
 // "not evaluated" (NaN -> pending). It can never count as passed, and it is required again when frontal.
 static final double STILL_YAW=5;
 // While a challenge is in progress an unknown pose is NOT assumed frontal, and a moving head is not evaluated.
 static double passiveFor(double mean,boolean poseKnown,double absYawDeg,double absYawDeltaDeg){ return poseKnown&&absYawDeg<=FRONTAL_YAW&&absYawDeltaDeg<=STILL_YAW?mean:Double.NaN; }
 static Decision decide(Mode m,boolean faces,boolean quality,double passive,double passiveThr,Active active,IdState id,String idName){
  if(m==Mode.LAB) return new Decision(Status.PENDING,"laboratorio",null);
  if(!faces) return new Decision(Status.PENDING,"sin_rostro",null);
  if(!quality) return new Decision(Status.PENDING,"calidad",null);
  if(Double.isNaN(passive)) return new Decision(Status.PENDING,"vida_pasiva_pendiente",null); // inconclusive never authorizes
  if(passive<passiveThr) return new Decision(Status.DENIED,"vida_pasiva",null);
  // an unrecognised face is rejected before any challenge is offered
  if(id==IdState.UNKNOWN) return new Decision(Status.DENIED,"desconocido",null);
  if(id==IdState.AMBIGUOUS) return new Decision(Status.DENIED,"ambiguo",null);
  if(m==Mode.ACCESS){ if(active==Active.FAILED) return new Decision(Status.DENIED,"vida_activa",null);
   if(active==Active.PENDING||active==Active.NOT_REQUIRED) return new Decision(Status.PENDING,"desafio",null); }
  if(id==IdState.NONE) return new Decision(Status.PENDING,"identificando",null);
  return new Decision(Status.AUTHORIZED,"ok",idName); }
}
