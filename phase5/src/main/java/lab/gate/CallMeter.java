package lab.gate;
import java.util.Locale;
// Pure arithmetic behind the call screens: timer text, voice level bars and the ring timeout.
final class CallMeter {
 static final float FLOOR_DB=-50f, SPEAK_DB=-35f;
 private CallMeter(){}
 static String mmss(long s){ if(s<0) s=0; return String.format(Locale.US,"%02d:%02d",s/60,s%60); }
 static float level(float db){ if(Float.isNaN(db)||db<=FLOOR_DB) return 0f; if(db>=0f) return 1f; return 1f-db/FLOOR_DB; }
 static boolean speaking(float db){ return !Float.isNaN(db)&&db>SPEAK_DB; }
 static int ringLeft(long startMs,long nowMs,int ringS){ long left=ringS*1000L-(nowMs-startMs); return left<=0?0:(int)Math.min(ringS,(left+999)/1000); }
 static boolean ringExpired(long startMs,long nowMs,int ringS,boolean answered){ return !answered&&nowMs-startMs>=ringS*1000L; }
 static float ringFraction(long startMs,long nowMs,int ringS){ float f=(nowMs-startMs)/(ringS*1000f); return f<0?0:f>1?1:f; }
}
