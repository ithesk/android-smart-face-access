package lab.gate;
// Debounces authorizations with a monotonic-clock cooldown so one session cannot emit duplicate
// authorization/open events. Pass System.nanoTime() as 'now'; never wall-clock time.
final class Gate {
 private final long cooldownNs; private String lastId; private long lastNs=Long.MIN_VALUE;
 Gate(long cooldownNs){ this.cooldownNs=cooldownNs; }
 // Returns true only for a NEW authorization event that should actuate once.
 boolean event(Policy.Decision d,long now){ if(d.status!=Policy.Status.AUTHORIZED) return false;
  if(d.id!=null&&d.id.equals(lastId)&&now-lastNs<cooldownNs) return false; lastId=d.id; lastNs=now; return true; }
}
