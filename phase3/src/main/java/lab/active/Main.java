package lab.active;
import android.Manifest; import android.content.pm.PackageManager; import android.graphics.*; import android.os.*; import android.view.*; import android.widget.*;
import androidx.activity.ComponentActivity; import androidx.annotation.NonNull; import androidx.camera.core.*; import androidx.camera.lifecycle.ProcessCameraProvider; import androidx.camera.view.PreviewView; import androidx.core.content.ContextCompat;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mediapipe.framework.image.*; import com.google.mediapipe.tasks.core.BaseOptions; import com.google.mediapipe.tasks.vision.core.RunningMode; import com.google.mediapipe.tasks.vision.facelandmarker.*;
import java.security.SecureRandom; import java.util.*; import java.util.concurrent.*;
public final class Main extends ComponentActivity {
 private PreviewView preview; private Overlay overlay; private TextView status; private Button btn;
 private ExecutorService analysis; private FaceLandmarker lm; private ProcessCameraProvider provider;
 private volatile Challenge challenge; private long token=1; private boolean hadFace=false; private final Random rng=new SecureRandom();
 protected void onCreate(Bundle b){ super.onCreate(b);
  FrameLayout root=new FrameLayout(this); preview=new PreviewView(this); overlay=new Overlay(this);
  root.addView(preview,new FrameLayout.LayoutParams(-1,-1)); root.addView(overlay,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout bar=new LinearLayout(this); bar.setOrientation(LinearLayout.VERTICAL);
  status=new TextView(this); status.setTextColor(Color.WHITE); status.setBackgroundColor(0x99000000); status.setText("Pulsa Iniciar desafío");
  btn=new Button(this); btn.setText("Iniciar desafío"); bar.addView(status); bar.addView(btn);
  root.addView(bar,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM)); setContentView(root); root.setOnApplyWindowInsetsListener((v,ins)->{ android.graphics.Insets s=ins.getInsets(android.view.WindowInsets.Type.systemBars()); bar.setPadding(24,16,24,s.bottom+16); return ins; });
  analysis=Executors.newSingleThreadExecutor();
  try{ FaceLandmarker.FaceLandmarkerOptions o=FaceLandmarker.FaceLandmarkerOptions.builder().setBaseOptions(BaseOptions.builder().setModelAssetPath("face_landmarker.task").build()).setRunningMode(RunningMode.IMAGE).setNumFaces(2).setOutputFaceBlendshapes(true).setOutputFacialTransformationMatrixes(true).build(); lm=FaceLandmarker.createFromOptions(this,o);
  }catch(Throwable t){ status.setText("No cargó MediaPipe: "+t.getClass().getSimpleName()); return; }
  btn.setOnClickListener(v->{ List<Challenge.Action> acts=Challenge.select(rng,3); challenge=new Challenge(acts,6_000_000_000L,System.nanoTime()); token++; hadFace=false; status.setText("Desafío: "+label(acts.get(0))); });
  if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)
   registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),g->{ if(g)start(); else status.setText("Sin permiso de cámara"); }).launch(Manifest.permission.CAMERA);
  else start(); }
 private static String label(Challenge.Action a){ switch(a){ case BLINK: return "parpadea"; case SMILE: return "sonríe"; case TURN_LEFT: return "gira a la izquierda"; case TURN_RIGHT: return "gira a la derecha"; default: return "mira hacia arriba"; } }
 private void start(){ ListenableFuture<ProcessCameraProvider> f=ProcessCameraProvider.getInstance(this); f.addListener(()->{ try{ provider=f.get(); bind(); }catch(Exception e){ status.setText("Cámara no disponible"); } }, ContextCompat.getMainExecutor(this)); }
 private void bind(){ provider.unbindAll(); Preview pv=new Preview.Builder().build(); pv.setSurfaceProvider(preview.getSurfaceProvider());
  ImageAnalysis ia=new ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888).build(); ia.setAnalyzer(analysis,this::analyze);
  try{ provider.bindToLifecycle(this,new CameraSelector.Builder().requireLensFacing(CameraSelector.LENS_FACING_FRONT).build(),pv,ia); }catch(Exception e){ status.setText("No se pudo abrir la cámara frontal"); } }
 private void analyze(@NonNull ImageProxy ip){ try{
   int rot=ip.getImageInfo().getRotationDegrees();
   Bitmap bm=Bitmap.createBitmap(ip.getWidth(),ip.getHeight(),Bitmap.Config.ARGB_8888); bm.copyPixelsFromBuffer(ip.getPlanes()[0].getBuffer());
   if(rot!=0){ Matrix mx=new Matrix(); mx.postRotate(rot); bm=Bitmap.createBitmap(bm,0,0,bm.getWidth(),bm.getHeight(),mx,true); }
   MPImage img=new BitmapImageBuilder(bm).build(); FaceLandmarkerResult r=lm.detect(img);
   int faces=r.faceLandmarks().size(); boolean present=faces>=1;
   if(present&&!hadFace) token++; hadFace=present;
   float[] overlayPts=new float[0]; double blink=0,smile=0,yaw=0,pitch=0; boolean quality=false;
   if(present){ List<com.google.mediapipe.tasks.components.containers.NormalizedLandmark> ls=r.faceLandmarks().get(0);
     float minx=1,miny=1,maxx=0,maxy=0; overlayPts=new float[ls.size()*2];
     for(int i=0;i<ls.size();i++){ float x=ls.get(i).x(),y=ls.get(i).y(); overlayPts[i*2]=x; overlayPts[i*2+1]=y; minx=Math.min(minx,x);maxx=Math.max(maxx,x);miny=Math.min(miny,y);maxy=Math.max(maxy,y); }
     quality=Math.min(maxx-minx,maxy-miny)>=0.18; // rostro ocupa parte razonable del encuadre
     if(r.faceBlendshapes().isPresent()){ Map<String,Float> mp=new HashMap<>(); for(com.google.mediapipe.tasks.components.containers.Category c:r.faceBlendshapes().get().get(0)) mp.put(c.categoryName(),c.score()); blink=Extract.blink(mp); smile=Extract.smile(mp); }
     if(r.facialTransformationMatrixes().isPresent()){ float[] m=r.facialTransformationMatrixes().get().get(0); yaw=Extract.yaw(m); pitch=Extract.pitch(m); }
   }
   final int fw=bm.getWidth(),fh=bm.getHeight(); final float[] fp=overlayPts;
   Challenge ch=challenge; String line; 
   if(ch!=null&&ch.state==Challenge.State.RUNNING){ ch.update(new Signal(present,token,quality,false,blink,smile,yaw,pitch),System.nanoTime());
     if(ch.state==Challenge.State.PASSED) line="DESAFÍO SUPERADO (laboratorio)"; else if(ch.state==Challenge.State.CANCELLED) line="Cancelado: "+ch.reason; else line="Desafío: "+label(ch.actions.get(ch.index)); }
   else line=ch==null?"Pulsa Iniciar desafío":(ch.state==Challenge.State.PASSED?"DESAFÍO SUPERADO (laboratorio)":"Cancelado: "+ch.reason);
   final String fl=line; final int ff=faces; final double fy=yaw;
   ContextCompat.getMainExecutor(this).execute(()->{ overlay.update(fp,fw,fh); status.setText(String.format(Locale.US,"%s\nrostros %d · yaw %.0f°",fl,ff,fy)); });
  }catch(Throwable t){ final String m=t.getClass().getSimpleName(); ContextCompat.getMainExecutor(this).execute(()->status.setText("Error: "+m)); }
  finally{ ip.close(); } }
 protected void onDestroy(){ super.onDestroy(); if(analysis!=null)analysis.shutdown(); if(lm!=null)lm.close(); }
}
