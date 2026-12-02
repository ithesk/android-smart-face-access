package lab.id;
import android.Manifest; import android.app.AlertDialog; import android.content.pm.PackageManager; import android.graphics.Color; import android.os.*; import android.text.InputType; import android.view.*; import android.widget.*;
import androidx.activity.ComponentActivity; import androidx.annotation.NonNull; import androidx.camera.core.*; import androidx.camera.lifecycle.ProcessCameraProvider; import androidx.camera.view.PreviewView; import androidx.core.content.ContextCompat;
import com.google.common.util.concurrent.ListenableFuture;
import org.opencv.android.OpenCVLoader; import org.opencv.core.*; import org.opencv.objdetect.FaceDetectorYN;
import java.io.*; import java.util.*; import java.util.concurrent.*;
public final class Main extends ComponentActivity {
 enum Mode { IDENTIFY, REGISTER }
 private PreviewView preview; private TextView status; private Executor ui; private ExecutorService analysis;
 private FaceDetectorYN det; private SFace sf; private Store store; private List<Store.User> users;
 private ProcessCameraProvider provider; private int curW=0,curH=0;
 private volatile Mode mode=Mode.IDENTIFY; private volatile String enrollName; private final List<float[]> enrollSamples=new ArrayList<>();
 static final double THR=0.363, MARGIN=0.12; static final int ENROLL_N=5;
 protected void onCreate(Bundle b){ super.onCreate(b); ui=ContextCompat.getMainExecutor(this);
  FrameLayout root=new FrameLayout(this); preview=new PreviewView(this); root.addView(preview,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout bar=new LinearLayout(this); bar.setOrientation(LinearLayout.VERTICAL);
  status=new TextView(this); status.setTextColor(Color.WHITE); status.setBackgroundColor(0x99000000); status.setText("Iniciando…");
  LinearLayout btns=new LinearLayout(this); btns.setOrientation(LinearLayout.HORIZONTAL);
  Button bId=new Button(this),bReg=new Button(this),bUsers=new Button(this); bId.setText("Identificar"); bReg.setText("Registrar"); bUsers.setText("Usuarios");
  btns.addView(bId); btns.addView(bReg); btns.addView(bUsers); bar.addView(status); bar.addView(btns);
  root.addView(bar,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM)); setContentView(root); root.setOnApplyWindowInsetsListener((v,ins)->{ android.graphics.Insets s=ins.getInsets(android.view.WindowInsets.Type.systemBars()); bar.setPadding(24,16,24,s.bottom+16); return ins; });
  bId.setOnClickListener(v->{ mode=Mode.IDENTIFY; synchronized(enrollSamples){ enrollSamples.clear(); } });
  bReg.setOnClickListener(v->askName()); bUsers.setOnClickListener(v->showUsers());
  analysis=Executors.newSingleThreadExecutor();
  if(!OpenCVLoader.initLocal()){ status.setText("OpenCV no cargó"); return; }
  try{ String yn=copy("yunet.onnx"), sfp=copy("sface.onnx"); det=FaceDetectorYN.create(yn,"",new Size(320,320),0.7f,0.3f,50); sf=new SFace(); sf.init(sfp);
   store=new Store(this); users=store.load(); }catch(Throwable t){ status.setText("Error init: "+t.getClass().getSimpleName()); return; }
  if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)
   registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),g->{ if(g)start(); else status.setText("Sin permiso de cámara"); }).launch(Manifest.permission.CAMERA);
  else start(); }
 private String copy(String n) throws IOException { File f=new File(getFilesDir(),n); if(f.length()<1000){ try(InputStream in=getAssets().open(n);OutputStream o=new FileOutputStream(f)){ byte[] bb=new byte[8192];int r; while((r=in.read(bb))>0)o.write(bb,0,r);} } return f.getAbsolutePath(); }
 private void askName(){ EditText e=new EditText(this); e.setInputType(InputType.TYPE_CLASS_TEXT); e.setHint("Nombre o alias");
  new AlertDialog.Builder(this).setTitle("Registrar: capturará "+ENROLL_N+" muestras").setView(e).setPositiveButton("Comenzar",(d,w)->{ String n=e.getText().toString().trim(); if(n.isEmpty())return; enrollName=n; synchronized(enrollSamples){ enrollSamples.clear(); } mode=Mode.REGISTER; }).setNegativeButton("Cancelar",null).show(); }
 private void showUsers(){ StringBuilder sb=new StringBuilder(); for(Store.User u:users) sb.append("• ").append(u.name).append(" (").append(u.templates.size()).append(" muestras)\n"); if(users.isEmpty())sb.append("Sin usuarios.");
  new AlertDialog.Builder(this).setTitle("Usuarios: "+users.size()).setMessage(sb.toString()).setPositiveButton("Cerrar",null).setNegativeButton("Borrar todos",(d,w)->{ users=new ArrayList<>(); store.save(users); }).show(); }
 private void start(){ ListenableFuture<ProcessCameraProvider> f=ProcessCameraProvider.getInstance(this); f.addListener(()->{ try{ provider=f.get(); bind(); }catch(Exception e){ status.setText("Cámara no disponible"); } }, ui); }
 private void bind(){ provider.unbindAll(); Preview pv=new Preview.Builder().build(); pv.setSurfaceProvider(preview.getSurfaceProvider());
  ImageAnalysis ia=new ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888).build(); ia.setAnalyzer(analysis,this::analyze);
  try{ provider.bindToLifecycle(this,new CameraSelector.Builder().requireLensFacing(CameraSelector.LENS_FACING_FRONT).build(),pv,ia); }catch(Exception e){ status.setText("No se pudo abrir la cámara frontal"); } }
 private void analyze(@NonNull ImageProxy ip){ Mat bgr=null,faces=null; try{ bgr=Img.toBgr(ip); int iw=bgr.cols(),ih=bgr.rows();
   if(iw!=curW||ih!=curH){ det.setInputSize(new Size(iw,ih)); curW=iw;curH=ih; }
   faces=new Mat(); det.detect(bgr,faces); int n=faces.rows();
   String line;
   if(n==0){ line="Sin rostro"; }
   else if(n>1){ line="Múltiples rostros: acércate uno solo"; }
   else { Mat row=faces.row(0); float[] bb=new float[15]; row.get(0,0,bb);
     int side=Math.min((int)bb[2],(int)bb[3]);
     if(side<80){ line="Rostro pequeño: acércate"; }
     else { float[] emb=sf.embed(bgr,row);
      if(mode==Mode.REGISTER){ line=enroll(emb); }
      else { Matcher.Result r=Matcher.identify(emb,store.gallery(users),THR,MARGIN);
       if(r.reason.equals("ok")) line="✔ "+nameOf(r.id)+String.format(Locale.US,"  sim %.3f",r.score);
       else if(r.reason.equals("ambiguo")) line=String.format(Locale.US,"Ambiguo (sim %.3f) — rechazado",r.score);
       else line=String.format(Locale.US,"Desconocido (sim %.3f)",Math.max(0,r.score)); } } }
   final String fl=line; final int fn=n; ui.execute(()->status.setText(fl+"\nmodo "+(mode==Mode.REGISTER?"REGISTRO "+enrollSamples.size()+"/"+ENROLL_N:"identificación")+" · usuarios "+users.size()));
  }catch(Throwable t){ final String m=t.getClass().getSimpleName(); ui.execute(()->status.setText("Error: "+m)); }
  finally{ if(faces!=null)faces.release(); if(bgr!=null)bgr.release(); ip.close(); } }
 private String nameOf(String id){ for(Store.User u:users) if(u.id.equals(id)) return u.name; return id; }
 // enrollment on the analysis thread: collect consistent samples, reject duplicates, then persist.
 private String enroll(float[] emb){ synchronized(enrollSamples){
   if(!enrollSamples.isEmpty()&&Matcher.cosine(emb,enrollSamples.get(enrollSamples.size()-1))<0.5) return "Captura inestable, mantén el rostro";
   enrollSamples.add(emb);
   if(enrollSamples.size()<ENROLL_N) return "Capturando muestra "+enrollSamples.size()+"/"+ENROLL_N;
   List<float[]> s=new ArrayList<>(enrollSamples); enrollSamples.clear(); mode=Mode.IDENTIFY;
   if(!Matcher.consistent(s,0.5)) return "Muestras inconsistentes: repite el registro";
   Matcher.Result dup=Matcher.identify(s.get(0),store.gallery(users),0.5,0.0);
   if(dup.reason.equals("ok")) return "Ya registrado como "+nameOf(dup.id)+" — no duplicado";
   Store.User u=new Store.User(UUID.randomUUID().toString(),enrollName,System.currentTimeMillis(),s); users.add(u); store.save(users);
   return "Registrado: "+enrollName; } }
 protected void onDestroy(){ super.onDestroy(); if(analysis!=null)analysis.shutdown(); }
}
