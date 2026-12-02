package lab.gate;
// Battery care for a terminal that is always plugged in: stop charging at an upper level, resume at a lower one.
// Pure. Every doubtful case falls back to normal charging. Heat stops charging at any level.
final class ChargeRule {
 enum Action { KEEP, STOP, RESUME }
 static final double COOL_C=3;
 static Action decide(boolean enabled,boolean plugged,int level,double tempC,int low,int high,int maxTempC,boolean stopped){
  if(!enabled||!plugged||level<0) return stopped?Action.RESUME:Action.KEEP;
  if(tempC>=maxTempC) return stopped?Action.KEEP:Action.STOP;
  if(stopped&&tempC>maxTempC-COOL_C&&level>low) return Action.KEEP;
  if(level>=high) return stopped?Action.KEEP:Action.STOP;
  if(level<=low) return stopped&&tempC<=maxTempC-COOL_C?Action.RESUME:Action.KEEP;
  return Action.KEEP; }
}
