package lab.pad;
import java.util.Locale;
final class Lab {
 static final String HEADER="attempt_id,start_epoch_ms,label,light,state,score_mean_last3,threshold,duration_ms,frames,mean_inference_ms,processed_fps,battery_start_c,battery_end_c,ever_real_probable,real_probable_frames,peak_decision_score";
 String state="Esperando rostro"; final double[] samples=new double[3]; int valid,frames; double totalMs; int realFrames; Double peak;
 void frame(int faces,int luma,double score,double ms){
  frames++; totalMs+=ms;
  if(faces==0)state="Esperando rostro";else if(faces!=1)state="Múltiples rostros";else if(luma<35||luma>225)state="Calidad insuficiente";else if(!(score>=0&&score<=1))state="Inconcluso";
  else {samples[valid%3]=score;valid++;state=valid<3?"Analizando":score()>=.915?"Real probable":"Falso probable";if(valid>=3){double s=score();if(peak==null||s>peak)peak=s;if(state.equals("Real probable"))realFrames++;}return;}valid=0;
 }
 Double score(){if(valid==0)return null;int n=Math.min(valid,3);double sum=0;for(int i=0;i<n;i++)sum+=samples[i];return sum/n;}
 static String fmt(Double v){return v==null||Double.isNaN(v)?"":String.format(Locale.US,"%.4f",v);}
 String row(String id,long epoch,String label,String light,long duration,double before,double after){return String.join(",",id,""+epoch,label,light,state,fmt(score()),"0.915",""+duration,""+frames,fmt(frames>0?totalMs/frames:null),fmt(duration>0?frames*1000./duration:null),fmt(before),fmt(after),Boolean.toString(realFrames>0),Integer.toString(realFrames),fmt(peak));}
}
