package lab.gate;
// Passive-liveness smoothing, same rule validated in phase 1: the decision value is the mean of the
// last n consecutive valid scores; any invalid frame resets it. NaN means "no decision yet".
final class Window {
 private final double[] v; private int count;
 Window(int n){ v=new double[n]; }
 void reset(){ count=0; }
 double add(double score){ if(!(score>=0&&score<=1)){ count=0; return Double.NaN; }
  v[count%v.length]=score; count++; if(count<v.length) return Double.NaN; double s=0; for(double x:v) s+=x; return s/v.length; }
}
