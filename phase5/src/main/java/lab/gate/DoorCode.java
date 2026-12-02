package lab.gate;
// Door code keyed on the phone that answered the intercom call (DTMF). Pure; monotonic nanoseconds; one per call.
// Digits older than a pause are discarded, an opening is followed by a cooldown, and too many digits without a
// match block the door until the call ends, so the code cannot be found by trying.
final class DoorCode {
 static final long GAP_NS=8_000_000_000L, COOLDOWN_NS=6_000_000_000L; static final int MAX_DIGITS=24;
 private final String code; private final StringBuilder buf=new StringBuilder(); private long last=Long.MIN_VALUE, quietUntil=Long.MIN_VALUE; private int wasted; private boolean blocked;
 DoorCode(String code){ this.code=code==null||!code.matches("\\d{1,8}")?"":code; }
 boolean blocked(){ return blocked; }
 // True exactly when this digit completes the code.
 boolean feed(char digit,long now){ if(code.isEmpty()||blocked||digit<'0'||digit>'9') return false; if(now<quietUntil) return false;
  if(last!=Long.MIN_VALUE&&now-last>GAP_NS) buf.setLength(0); last=now; buf.append(digit); if(buf.length()>code.length()) buf.deleteCharAt(0);
  if(buf.toString().equals(code)){ buf.setLength(0); wasted=0; quietUntil=now+COOLDOWN_NS; return true; }
  if(++wasted>=MAX_DIGITS) blocked=true; return false; }
}
