package lab.yunet;
public class QualityTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 public static void main(String[] a){
  // reason() ranks failures deterministically; null box => no face
  ok(Quality.reason(null,0,640,480,200,500).equals("sin_rostro"),"noface");
  // tiny face (min side < 64) rejected for size even if well lit/sharp/centered
  int[] small={300,220,40,40};
  ok(Quality.reason(small,1,640,480,200,500).equals("rostro_pequeno"),"small");
  int[] good={270,190,120,120};
  // too dark
  ok(Quality.reason(good,1,640,480,20,500).equals("poca_luz"),"dark");
  // too bright
  ok(Quality.reason(good,1,640,480,245,500).equals("sobreexpuesto"),"bright");
  // blurry (lapVar below floor)
  ok(Quality.reason(good,1,640,480,128,30).equals("desenfoque"),"blur");
  // off-center (box fully in a corner)
  int[] corner={0,0,90,90};
  ok(Quality.reason(corner,1,640,480,128,500).equals("descentrado"),"offcenter");
  // multiple faces
  ok(Quality.reason(good,2,640,480,128,500).equals("multiples_rostros"),"multi");
  // all good
  ok(Quality.reason(good,1,640,480,128,500).equals("ok"),"ok");
  System.out.println("PASS quality gating");
 }}
