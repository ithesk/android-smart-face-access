package lab.yunet;
final class Quality {
 static final int MIN_SIDE=64, LUMA_LOW=35, LUMA_HIGH=225; static final double LAP_FLOOR=50;
 // Ranked, deterministic gating. Heuristics for a lab overlay, not a validated quality metric.
 static String reason(int[] box,int faces,int w,int h,int meanLuma,double lapVar){
  if(box==null||faces<1)return "sin_rostro";
  if(faces>1)return "multiples_rostros";
  int side=Math.min(box[2],box[3]);
  if(side<MIN_SIDE)return "rostro_pequeno";
  if(meanLuma<LUMA_LOW)return "poca_luz";
  if(meanLuma>LUMA_HIGH)return "sobreexpuesto";
  if(lapVar<LAP_FLOOR)return "desenfoque";
  double cx=box[0]+box[2]/2.0, cy=box[1]+box[3]/2.0;
  if(cx<0.2*w||cx>0.8*w||cy<0.2*h||cy>0.8*h)return "descentrado";
  return "ok";
 }
}
