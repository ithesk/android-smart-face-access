package lab.gate;
// Continuity token for "same face throughout the session". It survives an absence of up to maxGapNs
// (detectors lose a turned or blurred head) and changes when a face returns after a longer one.
// Time-based on purpose: a frame count means a different duration at every frame rate.
final class Continuity {
 private final long maxGapNs; private long token=1, lastSeen; private boolean seen;
 Continuity(long maxGapNs){ this.maxGapNs=maxGapNs; }
 long feed(boolean face,long now){ if(face){ if(seen&&now-lastSeen>maxGapNs) token++; seen=true; lastSeen=now; } return token; }
}
