package lab.gate;
import android.Manifest; import android.app.AlertDialog; import android.content.SharedPreferences; import android.content.pm.PackageManager; import android.graphics.Bitmap; import android.graphics.Color; import android.graphics.Typeface; import android.media.AudioManager; import android.media.ToneGenerator; import android.os.*; import android.text.InputType; import android.view.*; import android.widget.*;
import androidx.activity.ComponentActivity; import androidx.annotation.NonNull; import androidx.camera.core.*; import androidx.camera.lifecycle.ProcessCameraProvider; import androidx.camera.view.PreviewView; import androidx.core.content.ContextCompat;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mediapipe.framework.image.BitmapImageBuilder; import com.google.mediapipe.tasks.components.containers.Category; import com.google.mediapipe.tasks.components.containers.NormalizedLandmark; import com.google.mediapipe.tasks.core.BaseOptions; import com.google.mediapipe.tasks.vision.core.RunningMode; import com.google.mediapipe.tasks.vision.facelandmarker.*;
import com.mv.engine.Engine;
import org.opencv.android.OpenCVLoader; import org.opencv.android.Utils; import org.opencv.core.*; import org.opencv.imgproc.Imgproc; import org.opencv.objdetect.FaceDetectorYN;
import java.io.*; import java.nio.ByteBuffer; import java.security.SecureRandom; import java.time.*; import java.time.format.DateTimeFormatter; import java.util.*; import java.util.concurrent.*;
// Terminal screen. Camera and engines -> Flow (biometric decision) -> Desk (attendance mark, or access rules + PIN).
// It shows and records results; it never actuates a door. Decision rules live in the pure classes, not here.
public final class Main extends ComponentActivity {
 static final double PASSIVE_THR=Flow.PASSIVE_THR, ID_THR=0.363, ID_MARGIN=0.12; static final long PIN_TIMEOUT_MS=20_000;
 static final List<Challenge.Action> GESTURES=Arrays.asList(Challenge.Action.BLINK,Challenge.Action.SMILE,Challenge.Action.TURN_SIDE,Challenge.Action.LOOK_UP);
 static final int GRAY=0xE6424242, YELLOW=0xE6A66F00, GREEN=0xE61B7A2F, RED=0xE6A02020, BLUE=0xE6303060;
 private static final DateTimeFormatter HM=DateTimeFormatter.ofPattern("HH:mm");
 private PreviewView preview; TerminalUi tui; private ToneGenerator tones;
 Executor ui; ExecutorService analysis, io; SharedPreferences prefs; Admin admin; final AdminGate[] gateRef=new AdminGate[1]; Vault adminVault; AuditDb auditDb; Web web; Intercom intercom; final Door door=new Door.Simulated(this);
 private Engine engine; private FaceDetectorYN det; private SFace sf; private FaceLandmarker lm; Store store; Db db; String deviceId; volatile List<User> users=new ArrayList<>();
 private ProcessCameraProvider provider; private int curW,curH;
 volatile Policy.Mode mode=Policy.Mode.ATTENDANCE; volatile boolean adminOpen, sound=true; volatile String lastMetrics="—", lastError="ninguno";
 private volatile String enrollName, enrollCode="";
 private final Random rng=new SecureRandom();
 // analysis-thread state
 final Standby standby=new Standby(0); volatile boolean touched; private boolean asleep; private long lastRestFrame; private volatile int dimPct=3, brightPct=0;
 final Flow flow=new Flow(()->Challenge.select(rng,2,GESTURES)); final Desk desk=new Desk();
 private long t0,frames,bannerUntil,quietUntil; private String bannerTitle, bannerSub; private int bannerColor; private Session.State lastLogged=Session.State.IDLE; private String lastLab="";
 final Handler handler=new Handler(Looper.getMainLooper()); private int pinSeq;
 AdminGate gate(){ return gateRef[0]; }
 protected void onCreate(Bundle b){ super.onCreate(b); ui=ContextCompat.getMainExecutor(this); getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE|WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  prefs=getSharedPreferences("settings",MODE_PRIVATE); deviceId=prefs.getString("device_id",null); if(deviceId==null){ deviceId=UUID.randomUUID().toString(); prefs.edit().putString("device_id",deviceId).apply(); } // random per install, not a hardware identifier
  preview=new PreviewView(this); preview.setScaleType(PreviewView.ScaleType.FILL_CENTER); preview.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE); tui=new TerminalUi(this,preview); final View gear=tui.gear; setContentView(tui.root);
  tui.root.setOnApplyWindowInsetsListener((v,ins)->{ android.graphics.Insets s=ins.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()); tui.insets(s.top,s.bottom); return ins; });
  analysis=Executors.newSingleThreadExecutor(); io=Executors.newSingleThreadExecutor(); admin=new Admin(this); gear.setOnClickListener(v->admin.enter());
  try{ mode=Policy.Mode.valueOf(prefs.getString("mode","ATTENDANCE")); if(mode==Policy.Mode.LAB&&!BuildConfig.LAB) mode=Policy.Mode.ATTENDANCE; }catch(IllegalArgumentException e){ mode=Policy.Mode.ATTENDANCE; } showMode();
  try{ engine=new Engine(getAssets()); if(!OpenCVLoader.initLocal()) throw new IllegalStateException("OpenCV");
   det=FaceDetectorYN.create(copy("yunet.onnx"),"",new Size(320,320),0.7f,0.3f,50); sf=new SFace(); sf.init(copy("sface.onnx"));
   lm=FaceLandmarker.createFromOptions(this,FaceLandmarker.FaceLandmarkerOptions.builder().setBaseOptions(BaseOptions.builder().setModelAssetPath("face_landmarker.task").build()).setRunningMode(RunningMode.IMAGE).setNumFaces(2).setOutputFaceBlendshapes(true).setOutputFacialTransformationMatrixes(true).build());
   store=new Store(this); users=store.load(); db=Db.open(this); auditDb=AuditDb.open(this);
   adminVault=new Vault(this,"admin.enc"); gateRef[0]=adminVault.exists()?AdminGate.restore(adminVault.load()):new AdminGate(); // unreadable credential -> start-up error, never "no password"
  }catch(Throwable t){ gear.setEnabled(false); fatal("Error al iniciar: "+t.getClass().getSimpleName()+(t.getMessage()==null?"":" · "+t.getMessage())); return; }
  flow.door=uid->{ User u=find(uid); return u!=null&&Rules.access(u.policy(),java.time.LocalDateTime.now()).equals("ok"); }; // combined mode: who gets the access-level check
  applySettings(); web=new Web(this); intercom=new Intercom(this); tui.call.setOnClickListener(v->intercom.dial()); intercom.apply();
  if(prefs.getBoolean("web_enabled",false)) io.execute(()->{ // a previous screen instance may still hold the port for a moment: retry instead of staying silently off
   for(int i=0;i<8;i++){ try{ web.start(); if(lastError.startsWith("web:")) lastError="ninguno"; return; }catch(java.net.BindException busy){ lastError="web: puerto ocupado"; try{ Thread.sleep(1500); }catch(InterruptedException e){ return; } }catch(Throwable t){ lastError="web: "+t.getClass().getSimpleName(); return; } } });
  if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)
   registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),g->{ if(g)start(); else fatal("Sin permiso de cámara"); }).launch(Manifest.permission.CAMERA);
  else start(); }
 // Full screen: system bars hidden; a swipe from the edge shows them briefly. This is not kiosk mode.
 private void immersive(){ WindowInsetsController c=getWindow().getInsetsController(); if(c!=null){ c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); c.hide(WindowInsets.Type.systemBars()); } }
 public void onWindowFocusChanged(boolean has){ super.onWindowFocusChanged(has); if(has) immersive(); }
 // Kiosk is re-applied every time the terminal comes to the front, so a restart or a crash returns to a locked screen.
 KioskRule.State applyKiosk(){ try{ return Kiosk.apply(this,prefs.getBoolean("kiosk",false)); }catch(Throwable t){ lastError="quiosco: "+t.getClass().getSimpleName(); return KioskRule.State.OFF; } }
 protected void onResume(){ super.onResume(); applyKiosk(); }
 @SuppressWarnings("deprecation") public void onBackPressed(){ if(prefs.getBoolean("kiosk",false)&&Kiosk.owner(this)) return; super.onBackPressed(); } // Back never leaves the kiosk
 // Standby: black screen at low brightness until a face or a touch. UI thread.
 private boolean asleepUi;
 private void brightness(boolean sleeping){ WindowManager.LayoutParams lp=getWindow().getAttributes(); lp.screenBrightness=sleeping?Math.max(0.01f,dimPct/100f):brightPct==0?WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE:brightPct/100f; getWindow().setAttributes(lp); }
 private void setSleep(boolean on){ asleepUi=on; tui.sleep(on); brightness(on); }
 @Override public boolean dispatchTouchEvent(MotionEvent e){ touched=true; return super.dispatchTouchEvent(e); }
 // ---- intercom support ----
 volatile boolean calling; // an intercom call is up: the screen stays awake, recognition keeps running
 boolean micReady(){ if(ContextCompat.checkSelfPermission(this,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) return true; requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},7); return false; }
 // A door request. Nothing is actuated: there is no controller yet. It is recorded as an event and in the audit history.
 void doorSimulated(final String via){ final Policy.Mode m=mode; io.execute(()->record(null,"DOOR",m,"simulada",Double.NaN,Double.NaN)); audit("puerta_simulada","",via); ui.execute(()->beep(true)); }
 private void fatal(String msg){ lastError=msg; render(RED,"Fuera de servicio",msg,null); }
 void showMode(){ Policy.Mode m=mode; tui.mode(m==Policy.Mode.ATTENDANCE?"Asistencia":m==Policy.Mode.ACCESS?"Acceso · piloto":m==Policy.Mode.COMBINED?"Asistencia + acceso":"Laboratorio"); tui.site(prefs.getString("site","")); }
 // UI thread
 private void render(int color,String t,String s,String m){ tui.render(color==GREEN?TerminalUi.OK:color==RED?TerminalUi.BAD:color==YELLOW?TerminalUi.BUSY:color==BLUE?TerminalUi.LAB:TerminalUi.IDLE,t,s,m!=null&&BuildConfig.LAB&&prefs.getBoolean("show_metrics",false)?m:null); }
 private void show(final int color,final String t,final String s,final String m){ ui.execute(()->render(color,t,s,m)); }
 private void beep(boolean ok){ if(!sound) return; try{ if(tones==null) tones=new ToneGenerator(AudioManager.STREAM_NOTIFICATION,70); tones.startTone(ok?ToneGenerator.TONE_PROP_ACK:ToneGenerator.TONE_PROP_NACK,ok?150:300); }catch(RuntimeException ignored){} }
 // Settings are read on the UI thread and applied on the analysis thread, which owns flow and desk.
 void applySettings(){ final long interval=Math.max(10,prefs.getInt("interval_s",60))*1000L; final boolean pin=prefs.getBoolean("require_pin",true); final double doubt=prefs.getFloat("doubt",0.97f); sound=prefs.getBoolean("sound",true);
  final boolean lp=prefs.getBoolean("lab_passive",true), la=prefs.getBoolean("lab_active",true), li=prefs.getBoolean("lab_identity",true);
  final long sb=prefs.getInt("standby_s",60)*1_000_000_000L; dimPct=prefs.getInt("dim",3); brightPct=prefs.getInt("bright",0); ui.execute(()->brightness(asleepUi));
  analysis.execute(()->{ standby.setTimeout(sb); desk.minIntervalMs=interval; desk.requirePin=pin; flow.doubtPassive=doubt; flow.lab.passive=lp; flow.lab.active=la; flow.lab.identity=li; }); }
 // Audit entries are written on the io thread, in order. A failure is surfaced, not hidden.
 void audit(final String action,final String target,final String detail){ final long ms=System.currentTimeMillis(); io.execute(()->{ try{ auditDb.append(ms,action,target,detail); }catch(Throwable t){ lastError="auditoría: "+t.getClass().getSimpleName(); ui.execute(()->toast("No se pudo escribir la auditoría")); } }); }
 private String copy(String n) throws IOException { File f=new File(getFilesDir(),n); long want; try(android.content.res.AssetFileDescriptor a=getAssets().openFd(n)){ want=a.getLength(); }
  if(f.length()!=want){ try(InputStream in=getAssets().open(n);OutputStream o=new FileOutputStream(f)){ byte[] bb=new byte[65536];int r; while((r=in.read(bb))>0)o.write(bb,0,r);} } return f.getAbsolutePath(); }
 // Enrollment is started from the administrator panel only.
 void askName(){ LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(48,0,48,0);
  EditText e=new EditText(this); e.setInputType(InputType.TYPE_CLASS_TEXT); e.setHint("Nombre o alias"); EditText c=new EditText(this); c.setInputType(InputType.TYPE_CLASS_TEXT); c.setHint("Código de empleado (opcional)"); box.addView(e); box.addView(c);
  new AlertDialog.Builder(this).setTitle("Registrar con prueba de vida").setMessage("Con consentimiento de la persona. El terminal guía a la persona: de frente, hacia un lado, hacia el otro y de frente otra vez. Se guardan "+Enroll.TOTAL+" muestras numéricas; no se guardan fotos. El usuario queda activo y SIN permiso de acceso. La sesión de administrador se cierra al comenzar.").setView(box)
   .setPositiveButton("Comenzar",(d,w)->{ String n=e.getText().toString().trim(); if(n.isEmpty()){ admin.reopen(); return; } enrollCode=c.getText().toString().trim(); admin.leave(); enrollName=n; })
   .setNegativeButton("Cancelar",(d,w)->admin.reopen()).setOnCancelListener(d->admin.reopen()).show(); }
 private void start(){ ListenableFuture<ProcessCameraProvider> f=ProcessCameraProvider.getInstance(this); f.addListener(()->{ try{ provider=f.get(); bind(); }catch(Exception e){ fatal("Cámara no disponible"); } }, ui); }
 private void bind(){ provider.unbindAll(); t0=SystemClock.elapsedRealtime(); frames=0; Preview pv=new Preview.Builder().build(); pv.setSurfaceProvider(preview.getSurfaceProvider());
  ImageAnalysis ia=new ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888).build(); ia.setAnalyzer(analysis,this::analyze);
  try{ provider.bindToLifecycle(this,new CameraSelector.Builder().requireLensFacing(CameraSelector.LENS_FACING_FRONT).build(),pv,ia); }catch(Exception e){ fatal("No se pudo abrir la cámara frontal"); } }
 private static byte[] nv21(ImageProxy ip){ int w=ip.getWidth(),h=ip.getHeight(); ImageProxy.PlaneProxy[] p=ip.getPlanes(); byte[] out=new byte[w*h*3/2];
  ByteBuffer y=p[0].getBuffer(),u=p[1].getBuffer(),v=p[2].getBuffer(); int ys=p[0].getRowStride(),us=p[1].getRowStride(),up=p[1].getPixelStride();
  for(int r=0;r<h;r++){ y.position(r*ys); y.get(out,r*w,w); }
  byte[] ub=new byte[u.remaining()],vb=new byte[v.remaining()]; u.get(ub); v.get(vb); int k=w*h;
  for(int r=0;r<h/2;r++) for(int c=0;c<w/2;c++){ int i=r*us+c*up; out[k++]=vb[i]; out[k++]=ub[i]; } return out; }
 private static String label(Challenge.Action a){ switch(a){ case BLINK: return "Parpadea"; case SMILE: return "Sonríe"; case TURN_LEFT: return "Gira a la izquierda"; case TURN_RIGHT: return "Gira a la derecha"; case TURN_SIDE: return "Gira la cabeza a un lado y vuelve"; default: return "Mira hacia arriba"; } }
 User find(String id){ if(id!=null) for(User u:users) if(u.id.equals(id)) return u; return null; }
 private String nameOf(String id){ User u=find(id); return u==null?"?":u.name; }
 private void analyze(@NonNull ImageProxy ip){ Mat yuv=null,bgr=null,faces=null; long now=System.nanoTime(); try{
   if(adminOpen||desk.awaitingPin()||enrollName!=null||calling){ standby.poke(now); if(asleep){ asleep=false; ui.execute(()->setSleep(false)); } }
   if(asleep&&!touched&&now-lastRestFrame<400_000_000L) return; lastRestFrame=now; // in standby look for a face a couple of times per second, not on every frame
   if(adminOpen){ if(admin.inSession&&!gate().active(now)) ui.execute(()->admin.expired()); else show(GRAY,"Terminal en administración",null,null); return; }
   if(desk.awaitingPin()||now<quietUntil){ showBanner(); return; } // the second factor is being entered, or its result is on screen
   int rot=ip.getImageInfo().getRotationDegrees(), w=ip.getWidth(), h=ip.getHeight(); byte[] nv=nv21(ip); frames++;
   // 1. passive liveness: the phase-1 engine, untouched (its own detector, crop and two MiniFASNet models)
   long a0=System.nanoTime(); final double[] pa=engine.analyze(nv,w,h,rot==270?7:rot==90?5:rot==180?4:2); final double msP=(System.nanoTime()-a0)/1e6; int luma=(int)pa[1];
   // 2. detection + quality on the upright frame
   yuv=new Mat(h+h/2,w,CvType.CV_8UC1); yuv.put(0,0,nv); bgr=new Mat(); Imgproc.cvtColor(yuv,bgr,Imgproc.COLOR_YUV2BGR_NV21);
   if(rot==90)Core.rotate(bgr,bgr,Core.ROTATE_90_CLOCKWISE); else if(rot==180)Core.rotate(bgr,bgr,Core.ROTATE_180); else if(rot==270)Core.rotate(bgr,bgr,Core.ROTATE_90_COUNTERCLOCKWISE);
   int iw=bgr.cols(),ih=bgr.rows(); if(iw!=curW||ih!=curH){ det.setInputSize(new Size(iw,ih)); curW=iw;curH=ih; }
   a0=System.nanoTime(); faces=new Mat(); det.detect(bgr,faces); final double msD=(System.nanoTime()-a0)/1e6; final int n=faces.rows();
   boolean was=asleep; asleep=standby.observe(n>0||pa[0]==1,touched,now); touched=false; if(asleep!=was){ final boolean z=asleep; ui.execute(()->setSleep(z)); } if(asleep) return;
   float[] bb=new float[15]; if(n>0) faces.get(0,0,bb);
   final boolean quality=n==1&&pa[0]==1&&Math.min(bb[2],bb[3])>=80&&luma>=35&&luma<=225;
   Guide.Hint hint=n==1?Guide.hint(bb[0],bb[1],bb[2],bb[3],iw,ih):Guide.Hint.NONE;
   Flow.Obs obs=new Flow.Obs(n,quality,pa[0]==1?pa[2]:Double.NaN); double pMean=flow.observe(obs,now);
   final Mat fbgr=bgr, ffaces=faces; final double[] ms=new double[2]; // [identity, active]
   // enrollment replaces the decision flow and demands passive liveness
   String name=enrollName; if(name!=null){ boolean one=n==1&&Math.min(bb[2],bb[3])>=80&&luma>=35&&luma<=225; Signal sg=one?signal(bgr,quality):null;
    String[] msg=enroll(name,new Enroll.Frame(one,quality,pa[0]==1?pa[2]:Double.NaN,sg!=null&&sg.present,sg==null?0:sg.yaw,one?sf.embed(bgr,faces.row(0)):null),now,n,luma,hint); show(YELLOW,msg[0],msg[1],null); return; }
   // 3-5. active liveness, identity, policy and session: lab.gate.Flow, covered by FlowTest
   final Policy.Mode m=mode;
   Session.State st=flow.step(m,obs,
     ()->{ long t=System.nanoTime(); Signal sg=signal(fbgr,quality); ms[1]=(System.nanoTime()-t)/1e6; return sg; },
     ()->{ long t=System.nanoTime(); Matcher.Result r=Matcher.identify(sf.embed(fbgr,ffaces.row(0)),Gallery.templates(users),ID_THR,ID_MARGIN); ms[0]=(System.nanoTime()-t)/1e6;
           return new Flow.Id(r.reason.equals("ok")?Policy.IdState.OK:r.reason.equals("ambiguo")?Policy.IdState.AMBIGUOUS:Policy.IdState.UNKNOWN,r.id,r.score); },now);
   pMean=flow.pMean; double sim=flow.sim;
   final String mt=String.format(Locale.US,"vida %s · sim %s · rostros %d · %.1f FPS · ms pasiva %.0f detección %.0f identidad %.0f activa %.0f",Double.isNaN(pMean)?"—":String.format(Locale.US,"%.3f",pMean),Double.isNaN(sim)?"—":String.format(Locale.US,"%.3f",sim),n,frames*1000.0/Math.max(1,SystemClock.elapsedRealtime()-t0),msP,msD,ms[0],ms[1]); lastMetrics=mt;
   if(BuildConfig.LAB){ if(flow.started) diag=new Diag(now,flow.challenge.actions,0);
    if(flow.lastSignal!=null&&diag!=null) diag.add(flow.lastSignal,quality,n,pa[0],flow.pMean,flow.lastSignal.token,flow.prompt==null?diag.gesture:flow.prompt);
    if(flow.ended!=null) logChallenge(flow.ended,flow.endedIndex,now);
    if(st!=lastLogged&&(st==Session.State.AUTHORIZED||st==Session.State.DENIED||st==Session.State.COOLDOWN)) log(m,st,flow.session.reason,pMean,sim,flow.session.id,msP+msD+ms[0]+ms[1],flow.challengeState,flow.poseKnown,flow.yaw,pa[2]);
    if(m==Policy.Mode.LAB){ String cur=flow.labDecision.status+":"+flow.labDecision.reason; if(!cur.equals(lastLab)&&flow.labDecision.status!=Policy.Status.PENDING) logLab(flow.labDecision,pMean,sim); lastLab=cur; } }
   // 6. what the biometric result means: lab.gate.Desk, covered by DeskTest
   if(flow.session.fired) onAuthorized(m,flow.session.id,now,pMean,sim);
   else if(st==Session.State.DENIED&&lastLogged!=Session.State.DENIED){ record(null,"DENIED",m,flow.session.reason,pMean,sim); ui.execute(()->beep(false)); } // audit trail of biometric rejections
   lastLogged=st;
   if(now<bannerUntil||desk.awaitingPin()){ showBanner(); return; }
   String t, s=null; int color=YELLOW; String gesture=flow.prompt!=null?label(Challenge.Action.valueOf(flow.prompt)):null;
   switch(st){ case AUTHORIZED: t="Verificado"; color=GREEN; break;
    case DENIED: t=m==Policy.Mode.ACCESS?"Acceso denegado":"No se registró"; s=cap(reasonText(flow.session.reason)); color=RED; break; // no name on a rejection
    case COOLDOWN: t="Ya registrado hace un momento"; color=GRAY; break;
    case ERROR: t="Error"; s="Inténtalo de nuevo"; color=RED; break;
    case IDLE: t=m==Policy.Mode.ACCESS?"Acércate para solicitar acceso":m==Policy.Mode.COMBINED?"Acércate para marcar o entrar":"Acércate para marcar asistencia"; color=GRAY; break;
    case QUALITY_CHECK: t=n>1?"Un solo rostro, por favor":luma<35?"Hay poca luz":luma>225?"Hay demasiada luz":hint==Guide.Hint.CLOSER?"Acércate":hint==Guide.Hint.FARTHER?"Aléjate un poco":hint==Guide.Hint.CENTRE?"Centra tu rostro en el óvalo":"Mira de frente"; break;
    case PASSIVE_LIVENESS: if(flow.challenge!=null&&flow.challenge.state==Challenge.State.PASSED){ t="Mira de frente"; s="Quédate quieto un momento"; } else if(gesture!=null){ t=gesture; s=step(); } else t="Verificando…"; break;
    case ACTIVE_CHALLENGE: if(gesture!=null){ t=gesture; s=step(); } else t="Prepárate"; break;
    default: t="Identificando…"; }
   if(m==Policy.Mode.LAB){ Policy.Decision d=flow.labDecision; color=BLUE; t="Laboratorio: "+(d.status==Policy.Status.AUTHORIZED?"autorizaría":d.status==Policy.Status.DENIED?"rechazaría":"pendiente");
    s=(d.status==Policy.Status.DENIED?cap(reasonText(d.reason))+" · ":d.status==Policy.Status.PENDING?d.reason+" · ":"")+"capas: vida "+(flow.lab.passive?"sí":"NO")+", gestos "+(flow.lab.active?"sí":"NO")+", identidad "+(flow.lab.identity?"sí":"NO")+(gesture!=null?"\n"+gesture:"")+"\nNo registra ni autoriza"; }
   show(color,t,s,mt);
  }catch(Throwable t){ flow.error(now); lastError="análisis: "+t.getClass().getSimpleName(); show(RED,"Error","Inténtalo de nuevo",null); }
  finally{ if(faces!=null)faces.release(); if(bgr!=null)bgr.release(); if(yuv!=null)yuv.release(); ip.close(); } }
 private String step(){ Challenge c=flow.challenge; return c==null?null:"Paso "+(Math.min(c.index,c.actions.size()-1)+1)+" de "+c.actions.size(); }
 private static String cap(String s){ return s==null||s.isEmpty()?s:Character.toUpperCase(s.charAt(0))+s.substring(1); }
 // ---- after biometrics (analysis thread) ----
 private void banner(String t,String s,int color,long now){ bannerTitle=t; bannerSub=s; bannerColor=color; bannerUntil=now+Flow.HOLD_NS; final boolean good=color==GREEN, bad=color==RED; if(good||bad) ui.execute(()->beep(good)); showBanner(); }
 private void showBanner(){ if(desk.awaitingPin()) show(YELLOW,"Esperando tu PIN",null,null); else if(bannerTitle!=null) show(bannerColor,bannerTitle,bannerSub,null); }
 private static Double num(double v){ return Double.isNaN(v)?null:v; }
 // Returns false when the event could not be stored; the caller must then not report success.
 private boolean record(User u,String kind,Policy.Mode m,String result,double pMean,double sim){ try{ Event e=new Event(); e.userUuid=u==null?"":u.id; e.employeeCode=u==null?"":u.employeeCode; e.kind=kind; e.mode=m.name(); e.result=result; e.deviceId=deviceId; e.sync="PENDING"; e.epochMs=System.currentTimeMillis(); e.passiveMean=num(pMean); e.similarity=num(sim); db.events().insert(e); return true; }catch(Throwable t){ lastError="eventos: "+t.getClass().getSimpleName(); return false; } }
 private void onAuthorized(Policy.Mode m,String uid,long now,double pMean,double sim){ User u=find(uid); Event last=null;
  try{ if((m==Policy.Mode.ATTENDANCE||m==Policy.Mode.COMBINED)&&u!=null) last=db.events().lastAttendance(uid); }catch(Throwable t){ lastError="eventos: "+t.getClass().getSimpleName(); banner("No se registró","No se pudo leer el registro",RED,now); return; }
  Desk.Outcome o=desk.authorized(m,u,System.currentTimeMillis(),now,ZoneId.systemDefault(),last==null?null:Rules.Kind.valueOf(last.kind),last==null?0:last.epochMs);
  String who=u==null?"":u.name, hm=LocalTime.now().format(HM);
  switch(o.type){
   case "ATTENDANCE": if(record(u,o.kind.name(),m,"ok",pMean,sim)) banner((o.kind==Rules.Kind.ENTRY?"ENTRADA":"SALIDA")+" registrada",who+" · "+hm,GREEN,now); else banner("No se registró","No se pudo guardar la marca",RED,now); break;
   case "DUPLICATE": banner("Ya marcaste "+("ENTRY".equals(last.kind)?"ENTRADA":"SALIDA"),"a las "+Instant.ofEpochMilli(last.epochMs).atZone(ZoneId.systemDefault()).toLocalTime().format(HM),GRAY,now); break;
   case "COMBINED": { // attendance for everyone; the door only for whoever may enter (lab.gate.Desk)
    String head; boolean marked=o.kind!=null;
    if(marked){ if(!record(u,o.kind.name(),m,"ok",pMean,sim)){ desk.cancelPin(); banner("No se registró","No se pudo guardar la marca",RED,now); break; } head=(o.kind==Rules.Kind.ENTRY?"ENTRADA":"SALIDA")+" registrada"; }
    else head="Ya marcaste "+("ENTRY".equals(last.kind)?"ENTRADA":"SALIDA");
    if(o.reason.equals("pin")){ pinNote=head; final User cu=u; final int cl=o.remaining; if(marked) ui.execute(()->beep(true)); ui.execute(()->askPin(cu,cl,pMean,sim)); }
    else if(o.reason.equals("ok")){ record(u,"ACCESS",m,"ok",pMean,sim); banner("Acceso autorizado",head+" · "+who,GREEN,now); }
    else if(o.reason.equals("none")) banner(head,who+" · "+hm,marked?GREEN:GRAY,now);
    else { record(u,"DENIED",m,o.reason,pMean,sim); banner(head,"Puerta: "+reasonText(o.reason),marked?GREEN:GRAY,now); }
    break; }
   case "ASK_PIN": pinNote=null; final User fu=u; final int left=o.remaining; ui.execute(()->askPin(fu,left,pMean,sim)); break;
   case "ACCESS": record(u,"ACCESS",m,"ok",pMean,sim); banner("Acceso autorizado",who+" · piloto sin apertura",GREEN,now); break;
   default: record(u,"DENIED",m,o.reason,pMean,sim); banner(m==Policy.Mode.ACCESS?"Acceso denegado":"No se registró",cap(reasonText(o.reason)),RED,now); } }
 // ---- second factor (UI thread for the dialog, analysis thread for the decision) ----
 private volatile String pinNote; // combined mode: what was already recorded, shown above the keypad
 private void askPin(final User u,int left,final double pMean,final double sim){ askPin(u,left,pMean,sim,false); }
 private void askPin(final User u,int left,final double pMean,final double sim,boolean retry){ final int seq=++pinSeq;
  tui.pad.show(u.name,retry?"PIN incorrecto. Intentos restantes: "+left:(pinNote!=null?pinNote+". PIN para entrar · intentos: ":"Segundo factor · intentos restantes: ")+left,retry,PIN_TIMEOUT_MS,new TerminalUi.PinPad.Listener(){
   public void onPin(final String pin){ pinSeq++; analysis.execute(()->pinResult(u,desk.pin(u,pin,System.nanoTime()),pMean,sim)); }
   public void onCancel(){ pinSeq++; analysis.execute(()->pinResult(u,desk.cancelPin(),pMean,sim)); } });
  handler.postDelayed(()->{ if(seq==pinSeq&&tui.pad.showing()){ tui.pad.hide(); pinSeq++; analysis.execute(()->pinResult(u,desk.expirePin(),pMean,sim)); } },PIN_TIMEOUT_MS); }
 private void pinResult(User u,Desk.Outcome o,double pMean,double sim){ long now=System.nanoTime();
  if(o.type.equals("RETRY")){ final int left=o.remaining; ui.execute(()->{ beep(false); askPin(u,left,pMean,sim,true); }); return; }
  quietUntil=now+Flow.HOLD_NS;
  final Policy.Mode pm=mode==Policy.Mode.COMBINED?Policy.Mode.COMBINED:Policy.Mode.ACCESS;
  if(o.type.equals("ACCESS")){ record(u,"ACCESS",pm,"ok",pMean,sim); banner("Acceso autorizado",u.name+" · piloto sin apertura",GREEN,now); }
  else { record(u,"DENIED",pm,o.reason,pMean,sim); banner("Acceso denegado",cap(reasonText(o.reason)),RED,now); } }
 // Diagnostic only: what happened during one challenge. No images, no identity.
 private static final class Diag { final long start; final String actions; int frames,qFalse,yuNot1,ncnnNot1,mpNot1,pNaN,pLow,tokens; long lastToken; double pMin=9,yawMin=999,yawMax=-999,pitchMin=999,pitchMax=-999,blinkMax,smileMax; String gesture="";
  Diag(long now,List<Challenge.Action> a,long tok){ start=now; actions=a.toString().replace(", ","+"); lastToken=tok; }
  void add(Signal s,boolean q,int yu,double ncnn,double p,long tok,String g){ frames++; gesture=g; if(!q)qFalse++; if(yu!=1)yuNot1++; if(ncnn!=1)ncnnNot1++; if(!s.present)mpNot1++; if(Double.isNaN(p))pNaN++; else { pMin=Math.min(pMin,p); if(p<PASSIVE_THR)pLow++; }
   if(tok!=lastToken){ tokens++; lastToken=tok; } if(s.present){ yawMin=Math.min(yawMin,s.yaw); yawMax=Math.max(yawMax,s.yaw); pitchMin=Math.min(pitchMin,s.pitch); pitchMax=Math.max(pitchMax,s.pitch); blinkMax=Math.max(blinkMax,s.blink); smileMax=Math.max(smileMax,s.smile); } } }
 private Diag diag;
 private void logChallenge(String outcome,int index,long now){ Diag d=diag; diag=null; if(d==null) return; File f=new File(getFilesDir(),"challenges.csv"); boolean header=f.length()==0;
  try(FileOutputStream o=new FileOutputStream(f,true)){ o.write(((header?"epoch_ms,actions,outcome,reached_index,pending_gesture,elapsed_ms,frames,quality_false,yunet_not1,ncnn_not1,mediapipe_not1,passive_nan,passive_low,passive_min,token_changes,yaw_min,yaw_max,pitch_min,pitch_max,blink_max,smile_max\n":"")
   +String.format(Locale.US,"%d,%s,%s,%d,%s,%d,%d,%d,%d,%d,%d,%d,%d,%.3f,%d,%.0f,%.0f,%.0f,%.0f,%.2f,%.2f\n",System.currentTimeMillis(),d.actions,outcome,index,d.gesture,(now-d.start)/1000000,d.frames,d.qFalse,d.yuNot1,d.ncnnNot1,d.mpNot1,d.pNaN,d.pLow,d.pMin,d.tokens,d.yawMin,d.yawMax,d.pitchMin,d.pitchMax,d.blinkMax,d.smileMax)).getBytes("UTF-8")); }catch(IOException ignored){} }
 static String reasonText(String r){ switch(r){ case "vida_pasiva": return "posible rostro falso"; case "vida_activa": return "gesto no completado"; case "desconocido": return "persona no registrada"; case "ambiguo": return "identidad ambigua";
  case "usuario_inactivo": return "usuario inactivo"; case "sin_permiso": return "sin permiso de acceso"; case "fuera_de_horario": return "fuera de horario"; case "sin_segundo_factor": return "sin PIN configurado";
  case "pin_bloqueado": return "PIN bloqueado temporalmente"; case "pin_tiempo": return "tiempo de PIN agotado"; case "pin_cancelado": return "PIN cancelado"; case "usuario_desconocido": return "usuario eliminado"; default: return r; } }
 private Signal signal(Mat bgr,boolean quality){ Mat rgba=new Mat(); Imgproc.cvtColor(bgr,rgba,Imgproc.COLOR_BGR2RGBA); Bitmap bm=Bitmap.createBitmap(rgba.cols(),rgba.rows(),Bitmap.Config.ARGB_8888); Utils.matToBitmap(rgba,bm); rgba.release();
  FaceLandmarkerResult r=lm.detect(new BitmapImageBuilder(bm).build()); boolean present=r.faceLandmarks().size()==1; double blink=0,smile=0,yaw=0,pitch=0;
  if(present){ if(r.faceBlendshapes().isPresent()){ Map<String,Float> mp=new HashMap<>(); for(Category c:r.faceBlendshapes().get().get(0)) mp.put(c.categoryName(),c.score()); blink=Extract.blink(mp); smile=Extract.smile(mp); }
   if(r.facialTransformationMatrixes().isPresent()){ float[] mx=r.facialTransformationMatrixes().get().get(0); List<NormalizedLandmark> ls=r.faceLandmarks().get(0);
    yaw=Extract.signedYaw(Extract.yaw(mx),ls.get(1).x(),Math.min(ls.get(234).x(),ls.get(454).x()),Math.max(ls.get(234).x(),ls.get(454).x())); pitch=Extract.pitch(mx); } }
  return new Signal(present,0,quality,false,blink,smile,yaw,pitch); }
 // Guided enrollment (lab.gate.Enroll, covered by EnrollTest): front, one side, the other, front again. Analysis thread.
 private Enroll enrollRun;
 private String[] enroll(String name,Enroll.Frame f,long now,int faces,int luma,Guide.Hint hint){
  if(enrollRun==null) enrollRun=new Enroll(PASSIVE_THR); Enroll e=enrollRun; Enroll.State st=e.feed(f,now); String prog="Registro de "+name+" · "+e.progress()+" de "+Enroll.TOTAL;
  if(st==Enroll.State.RUNNING){ String t;
   if(faces>1) t="Un solo rostro, por favor"; else if(faces==0) t="Colóquese frente a la cámara"; else if(luma<35) t="Hay poca luz"; else if(luma>225) t="Hay demasiada luz"; else if(hint==Guide.Hint.CLOSER) t="Acérquese"; else if(hint==Guide.Hint.FARTHER) t="Aléjese un poco";
   else t=e.step==Enroll.Step.FRONT?"Mire de frente y quédese quieto":e.step==Enroll.Step.SIDE?"Gire despacio la cabeza hacia un lado":e.step==Enroll.Step.OTHER_SIDE?"Ahora hacia el otro lado":"Vuelva a mirar de frente";
   return new String[]{t,prog}; }
  enrollRun=null; enrollName=null;
  if(st==Enroll.State.FAILED){ final String why=e.reason.equals("vida_pasiva")?"prueba de vida no superada":e.reason.equals("tiempo")?"se agotó el tiempo de un paso":e.reason.equals("rostro_perdido")?"el rostro salió de la cámara":e.reason.equals("otra_persona")?"el rostro cambió durante el registro":e.reason;
   audit("registro_fallido","",why); ui.execute(()->{ beep(false); toast("Registro cancelado: "+why); }); return new String[]{"Registro cancelado",cap(why)}; }
  List<float[]> s=new ArrayList<>(e.samples);
  Matcher.Result dup=Matcher.identify(s.get(0),Gallery.templates(users),0.5,0.0);
  if(dup.reason.equals("ok")){ ui.execute(()->toast("Esa persona ya está registrada")); audit("registro_fallido",dup.id,"duplicado"); return new String[]{"Registro cancelado","Esa persona ya está registrada"}; }
  try{ User nu1=new User(UUID.randomUUID().toString(),name,System.currentTimeMillis(),s).withProfile(enrollCode,""); List<User> nu=new ArrayList<>(users); nu.add(nu1); store.save(nu); users=nu; audit("usuario_registrado",nu1.id,"activo, sin permiso de acceso, "+s.size()+" muestras (frente y dos lados)"); }
  catch(Throwable x){ lastError="registro: "+x.getClass().getSimpleName(); audit("registro_fallido","","no se pudo guardar"); ui.execute(()->toast("No se pudo guardar el registro")); return new String[]{"Registro cancelado","No se pudo guardar"}; }
  ui.execute(()->{ beep(true); toast("Registrado: "+name); }); return new String[]{"Registrado",name}; }
 void toast(String s){ Toast.makeText(this,s,Toast.LENGTH_LONG).show(); }
 // One row per session result. No names, images or embeddings; the user is a random UUID.
 private void log(Policy.Mode m,Session.State st,String reason,double pMean,double sim,String uid,double ms,String ch,boolean pose,double yaw,double rawP){ File f=new File(getFilesDir(),"events-v2.csv"); boolean header=f.length()==0;
  try(FileOutputStream o=new FileOutputStream(f,true)){ o.write(((header?"epoch_ms,mode,result,reason,passive_mean,similarity,user_uuid,frame_ms,challenge,pose_known,yaw,passive_frame\n":"")+String.format(Locale.US,"%d,%s,%s,%s,%s,%s,%s,%.0f,"+ch+","+pose+","+(Double.isNaN(yaw)?"":String.format(Locale.US,"%.0f",yaw))+","+(Double.isNaN(rawP)?"":String.format(Locale.US,"%.4f",rawP))+"\n",System.currentTimeMillis(),m,st,reason,Double.isNaN(pMean)?"":String.format(Locale.US,"%.4f",pMean),Double.isNaN(sim)?"":String.format(Locale.US,"%.4f",sim),uid==null?"":uid,ms)).getBytes("UTF-8")); }catch(IOException ignored){} }
 private void logLab(Policy.Decision d,double pMean,double sim){ File f=new File(getFilesDir(),"lab.csv"); boolean header=f.length()==0;
  try(FileOutputStream o=new FileOutputStream(f,true)){ o.write(((header?"epoch_ms,passive_layer,active_layer,identity_layer,would,reason,passive_mean,similarity\n":"")+System.currentTimeMillis()+","+flow.lab.passive+","+flow.lab.active+","+flow.lab.identity+","+d.status+","+d.reason+","+(Double.isNaN(pMean)?"":String.format(Locale.US,"%.4f",pMean))+","+(Double.isNaN(sim)?"":String.format(Locale.US,"%.4f",sim))+"\n").getBytes("UTF-8")); }catch(IOException ignored){} }
 protected void onDestroy(){ super.onDestroy(); handler.removeCallbacksAndMessages(null); if(admin!=null) admin.dismissAll();
  for(ExecutorService x:new ExecutorService[]{analysis,io}) if(x!=null){ x.shutdown(); try{ x.awaitTermination(2,TimeUnit.SECONDS); }catch(InterruptedException ignored){} }
  if(intercom!=null) intercom.stop(); if(web!=null) web.stop();
  if(tones!=null)tones.release(); if(lm!=null)lm.close(); if(engine!=null)engine.close(); if(db!=null)db.close(); if(auditDb!=null)auditDb.close(); }
}
