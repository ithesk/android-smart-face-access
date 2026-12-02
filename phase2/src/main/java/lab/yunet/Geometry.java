package lab.yunet;
final class Geometry {
 static int[] clip(float[] box,int w,int h){
  int left=Math.max(0,(int)Math.floor(box[0]));
  int top=Math.max(0,(int)Math.floor(box[1]));
  int right=Math.min(w,(int)Math.ceil(box[0]+box[2]));
  int bottom=Math.min(h,(int)Math.ceil(box[1]+box[3]));
  if(right<=left||bottom<=top)return null;
  return new int[]{left,top,right,bottom};
 }
}
