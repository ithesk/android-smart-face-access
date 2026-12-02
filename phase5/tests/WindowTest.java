package lab.gate;
public class WindowTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 public static void main(String[] a){
  Window w=new Window(3); ok(Double.isNaN(w.add(0.9)),"1 not ready"); ok(Double.isNaN(w.add(0.9)),"2 not ready");
  ok(Math.abs(w.add(0.6)-0.8)<1e-9,"mean of 3"); ok(Math.abs(w.add(0.3)-0.6)<1e-9,"sliding");
  ok(Double.isNaN(w.add(Double.NaN)),"invalid frame resets"); ok(Double.isNaN(w.add(0.9)),"needs 3 again");
  ok(Double.isNaN(w.add(1.5)),"out of range resets");
  Session s=new Session(1,5,new Gate(1)); ok(!s.holding(0),"not holding"); s.feed(new Policy.Decision(Policy.Status.DENIED,"vida_pasiva",null),10); ok(s.holding(12)&&!s.holding(15),"holding window");
  System.out.println("PASS window");
 }}
