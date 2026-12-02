package lab.gate;
import java.util.*;
// Identity matching over face embeddings. Cosine similarity is magnitude-invariant and is NOT a
// probability of being the person. Thresholds here are defaults, not calibrated for this device or
// product; calibrate on data independent from enrollment before trusting any accept.
final class Matcher {
 static final class Result { final String id; final double score,margin; final String reason;
  Result(String id,double score,double margin,String reason){ this.id=id;this.score=score;this.margin=margin;this.reason=reason; } }
 static double cosine(float[] a,float[] b){ double d=0,na=0,nb=0; for(int i=0;i<a.length;i++){ d+=a[i]*b[i]; na+=a[i]*a[i]; nb+=b[i]*b[i]; } if(na==0||nb==0) return 0; return d/Math.sqrt(na*nb); }
 static double best(float[] q,List<float[]> templates){ double m=-1; for(float[] t:templates) m=Math.max(m,cosine(q,t)); return m; }
 static boolean verify(float[] q,List<float[]> templates,double threshold){ return templates!=null&&!templates.isEmpty()&&best(q,templates)>=threshold; }
 // 1:N: accept only above threshold AND with enough margin over the runner-up identity.
 static Result identify(float[] q,Map<String,List<float[]>> gallery,double threshold,double margin){
  String bestId=null; double bestS=-2,secondS=-2;
  for(Map.Entry<String,List<float[]>> e:gallery.entrySet()){ double s=best(q,e.getValue());
   if(s>bestS){ secondS=bestS; bestS=s; bestId=e.getKey(); } else if(s>secondS){ secondS=s; } }
  if(bestId==null||bestS<threshold) return new Result(null,bestS,0,"desconocido");
  double m=bestS-(secondS<-1?bestS:secondS);
  if(secondS>=-1&&m<margin) return new Result(null,bestS,m,"ambiguo");
  return new Result(bestId,bestS,m,"ok");
 }
 // Enrollment sanity: every pair of samples must agree at least minSim (rejects bad/mixed captures).
 static boolean consistent(List<float[]> samples,double minSim){ for(int i=0;i<samples.size();i++) for(int k=i+1;k<samples.size();k++) if(cosine(samples.get(i),samples.get(k))<minSim) return false; return samples.size()>=2; }
}
