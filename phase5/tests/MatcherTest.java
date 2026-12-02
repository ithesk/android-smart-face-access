package lab.gate;
import java.util.*;
public class MatcherTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 static boolean near(double a,double x){ return Math.abs(a-x)<1e-6; }
 static float[] v(float...f){ return f; }
 public static void main(String[] a){
  // cosine: identical=1, orthogonal=0, opposite=-1 (magnitude-invariant)
  ok(near(Matcher.cosine(v(1,0,0),v(3,0,0)),1),"ident");
  ok(near(Matcher.cosine(v(1,0,0),v(0,2,0)),0),"orth");
  ok(near(Matcher.cosine(v(1,0,0),v(-1,0,0)),-1),"opp");
  // gallery: A along x, B along y
  Map<String,List<float[]>> g=new LinkedHashMap<>();
  g.put("A",Arrays.asList(v(1,0,0),v(0.98f,0.1f,0)));
  g.put("B",Arrays.asList(v(0,1,0),v(0.1f,0.98f,0)));
  // clear A
  Matcher.Result r=Matcher.identify(v(0.99f,0.05f,0),g,0.363,0.1);
  ok("A".equals(r.id)&&r.reason.equals("ok"),"identifyA");
  // unknown: far from both, below threshold
  ok(Matcher.identify(v(0,0,1),g,0.363,0.1).reason.equals("desconocido"),"unknown");
  // ambiguous: 45deg between A and B, both high, margin small
  ok(Matcher.identify(v(1,1,0),g,0.363,0.1).reason.equals("ambiguo"),"ambiguous");
  // empty gallery -> unknown
  ok(Matcher.identify(v(1,0,0),new HashMap<>(),0.363,0.1).reason.equals("desconocido"),"empty");
  // 1:1 verify against claimed id
  ok(Matcher.verify(v(0.99f,0.05f,0),g.get("A"),0.363),"verifyTrue");
  ok(!Matcher.verify(v(0,0,1),g.get("A"),0.363),"verifyFalse");
  // enrollment consistency: coherent samples pass, an outlier fails
  ok(Matcher.consistent(Arrays.asList(v(1,0,0),v(0.99f,0.1f,0),v(0.98f,0.15f,0)),0.5),"consistentOk");
  ok(!Matcher.consistent(Arrays.asList(v(1,0,0),v(0,1,0),v(0.98f,0.1f,0)),0.5),"consistentBad");
  System.out.println("PASS matcher");
 }}
