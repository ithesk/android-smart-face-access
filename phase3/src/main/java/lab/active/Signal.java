package lab.active;
final class Signal {
 final boolean present,quality,passiveRisk; final long token; final double blink,smile,yaw,pitch;
 Signal(boolean present,long token,boolean quality,boolean passiveRisk,double blink,double smile,double yaw,double pitch){
  this.present=present;this.token=token;this.quality=quality;this.passiveRisk=passiveRisk;this.blink=blink;this.smile=smile;this.yaw=yaw;this.pitch=pitch; }
}
