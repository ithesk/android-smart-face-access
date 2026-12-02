package lab.gate;
// Screen standby. Pure; monotonic nanoseconds. Asleep after `timeout` without a face, a touch or other activity;
// awake at once when any of them returns. A timeout of 0 means never.
final class Standby {
 private long timeoutNs, last=Long.MIN_VALUE; private boolean started;
 Standby(long timeoutNs){ this.timeoutNs=timeoutNs; }
 synchronized void setTimeout(long ns){ timeoutNs=ns; }
 synchronized void poke(long now){ last=now; started=true; }
 // Returns true while the screen should be in standby.
 synchronized boolean observe(boolean face,boolean touch,long now){ if(!started||face||touch){ last=now; started=true; return false; } return timeoutNs>0&&now-last>timeoutNs; }
}
