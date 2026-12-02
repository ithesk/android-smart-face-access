package lab.yunet;
import android.Manifest; import android.content.pm.PackageManager; import android.graphics.Color; import android.os.*; import android.view.*; import android.widget.*;
import androidx.activity.ComponentActivity; import androidx.annotation.NonNull; import androidx.camera.core.*; import androidx.camera.lifecycle.ProcessCameraProvider; import androidx.camera.view.PreviewView; import androidx.core.content.ContextCompat;
import com.google.common.util.concurrent.ListenableFuture;
import org.opencv.android.OpenCVLoader; import org.opencv.core.Mat;
import java.io.*; import java.nio.ByteBuffer; import java.util.concurrent.*;
public final class Main extends ComponentActivity {
 private PreviewView preview; private Overlay overlay; private TextView status; private Button toggle;
 private Executor ui; private ExecutorService analysis;
 private YuNet net; private String model; private volatile boolean hi=false; private int curW=0,curH=0; private long t0,frames; private ProcessCameraProvider provider;
 protected void onCreate(Bundle b){ super.onCreate(b); ui=ContextCompat.getMainExecutor(this);
  FrameLayout root=new FrameLayout(this); preview=new PreviewView(this); overlay=new Overlay(this);
  root.addView(preview,new FrameLayout.LayoutParams(-1,-1)); root.addView(overlay,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout bar=new LinearLayout(this); bar.setOrientation(LinearLayout.VERTICAL);
  status=new TextView(this); status.setTextColor(Color.WHITE); status.setBackgroundColor(0x99000000); status.setText("Iniciando OpenCV…");
  toggle=new Button(this); toggle.setText("Resolución: 640x480");
  bar.addView(status); bar.addView(toggle); root.addView(bar,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM)); setContentView(root); root.setOnApplyWindowInsetsListener((v,ins)->{ android.graphics.Insets s=ins.getInsets(android.view.WindowInsets.Type.systemBars()); bar.setPadding(24,16,24,s.bottom+16); return ins; });
  toggle.setOnClickListener(v->{ hi=!hi; toggle.setText(hi?"Resolución: 1280x720":"Resolución: 640x480"); bind(); });
  analysis=Executors.newSingleThreadExecutor();
  if(!OpenCVLoader.initLocal()){ status.setText("OpenCV no cargó"); return; }
  try{ model=copyModel(); }catch(IOException e){ status.setText("No se pudo preparar el modelo"); return; }
  net=new YuNet();
  if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)
   registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),g->{ if(g)start(); else status.setText("Sin permiso de cámara"); }).launch(Manifest.permission.CAMERA);
  else start();
 }
 private String copyModel() throws IOException { File f=new File(getFilesDir(),"yunet.onnx"); try(InputStream in=getAssets().open("yunet.onnx"); OutputStream out=new FileOutputStream(f)){ byte[] buf=new byte[8192]; int n; while((n=in.read(buf))>0) out.write(buf,0,n);} return f.getAbsolutePath(); }
 private void start(){ ListenableFuture<ProcessCameraProvider> fut=ProcessCameraProvider.getInstance(this); fut.addListener(()->{ try{ provider=fut.get(); bind(); }catch(Exception e){ status.setText("Cámara no disponible"); } }, ui); }
 private void bind(){ if(provider==null)return; provider.unbindAll(); t0=SystemClock.elapsedRealtime(); frames=0; curW=0;
  Preview pv=new Preview.Builder().build(); pv.setSurfaceProvider(preview.getSurfaceProvider());
  android.util.Size target=hi?new android.util.Size(1280,720):new android.util.Size(640,480);
  ImageAnalysis ia=new ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).setResolutionSelector(new androidx.camera.core.resolutionselector.ResolutionSelector.Builder().setResolutionStrategy(new androidx.camera.core.resolutionselector.ResolutionStrategy(target,androidx.camera.core.resolutionselector.ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build()).setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888).build();
  ia.setAnalyzer(analysis,this::analyze);
  try{ provider.bindToLifecycle(this,new CameraSelector.Builder().requireLensFacing(CameraSelector.LENS_FACING_FRONT).build(),pv,ia); }
  catch(Exception e){ status.setText("No se pudo abrir la cámara frontal"); } }
 private void analyze(@NonNull ImageProxy ip){ Mat bgr=null; try{
   int rot=ip.getImageInfo().getRotationDegrees(); ImageProxy.PlaneProxy[] pl=ip.getPlanes();
   bgr=YuNet.toBgr(pl[0].getBuffer(),pl[1].getBuffer(),pl[2].getBuffer(),pl[0].getRowStride(),pl[1].getRowStride(),pl[1].getPixelStride(),ip.getWidth(),ip.getHeight(),rot);
   int iw=bgr.cols(),ih=bgr.rows(); if(iw!=curW||ih!=curH){ if(curW==0) net.init(model,iw,ih,0.6f,0.3f,50); else net.setInput(iw,ih); curW=iw;curH=ih; }
   long s=System.nanoTime(); Mat out=net.detect(bgr); double ms=(System.nanoTime()-s)/1e6; frames++;
   int n=out.rows(); float[] all=new float[n*15]; if(n>0) out.get(0,0,all);
   int[] clip=null; if(n>0){ clip=Geometry.clip(new float[]{all[0],all[1],all[2],all[3]},iw,ih); }
   int luma=(int)YuNet.meanLuma(bgr); double lap=clip!=null?YuNet.lapVar(bgr,clip):0;
   int[] box=clip!=null?new int[]{(int)all[0],(int)all[1],(int)all[2],(int)all[3]}:null;
   String reason=Quality.reason(box,n,iw,ih,luma,lap); out.release();
   final float[] fa=all; final int fn=n,fiw=iw,fih=ih; final double fms=ms,flap=lap; final int fl=luma; final String fr=reason; final long ff=frames;
   ui.execute(()->{ overlay.update(fa,fiw,fih,fn);
     status.setText(String.format(java.util.Locale.US,"rostros %d · %s\n%dx%d · %.1f ms · %.1f FPS · luma %d · nitidez %.0f",fn,fr,fiw,fih,fms,ff*1000.0/Math.max(1,SystemClock.elapsedRealtime()-t0),fl,flap)); });
  }catch(Throwable t){ final String m=t.getClass().getSimpleName(); ui.execute(()->status.setText("Error de análisis: "+m)); }
  finally{ if(bgr!=null)bgr.release(); ip.close(); } }
 protected void onDestroy(){ super.onDestroy(); if(analysis!=null)analysis.shutdown(); }
}
