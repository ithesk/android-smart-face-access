package lab.gate;
import android.graphics.Color; import android.graphics.Typeface; import android.graphics.drawable.GradientDrawable; import android.view.*; import android.widget.*;
import org.linphone.core.*;
import java.nio.charset.StandardCharsets; import java.util.Locale;
// Intercom: the bell button on the terminal rings one fixed extension on the PBX (SIP, Linphone SDK) with two-way audio.
// Audio only: the camera never leaves the recognition pipeline, so people keep marking in and out during a call.
// Incoming calls are refused. All methods run on the UI thread.
final class Intercom {
 static final int RING_S=30; // an unanswered ring is cancelled after this long
 private final Main a; private Core core; private Call call; private DoorCode code; private long startedMs, answeredMs; private boolean noAnswer, muted; private String note=""; private Edits.Sip cfg=new Edits.Sip();
 volatile String state="apagado"; private static LoggingServiceListener logger; private int oldMode=-2;
 Intercom(Main a){ this.a=a; }
 boolean enabled(){ return cfg.on&&core!=null; } boolean inCall(){ return call!=null; }
 // Settings: everything but the secrets lives in preferences; the SIP password and the door code are in an encrypted file.
 static Edits.Sip load(Main a){ Edits.Sip s=new Edits.Sip(); android.content.SharedPreferences p=a.prefs; s.on=p.getBoolean("sip_on",false); s.server=p.getString("sip_server",""); s.port=p.getInt("sip_port",5060); s.transport=p.getString("sip_transport","UDP"); s.user=p.getString("sip_user",""); s.target=p.getString("sip_target",""); s.maxS=p.getInt("sip_max",120);
  try{ Vault v=new Vault(a,"sip.enc"); if(v.exists()){ String[] x=new String(v.load(),StandardCharsets.UTF_8).split("\n",-1); s.password=x.length>0?x[0]:""; s.doorCode=x.length>1?x[1]:""; } }catch(RuntimeException e){ a.lastError="intercomunicador: secreto ilegible"; } return s; }
 static void save(Main a,Edits.Sip s){ a.prefs.edit().putBoolean("sip_on",s.on).putString("sip_server",s.server).putInt("sip_port",s.port).putString("sip_transport",s.transport).putString("sip_user",s.user).putString("sip_target",s.target).putInt("sip_max",s.maxS).commit();
  new Vault(a,"sip.enc").save((s.password+"\n"+s.doorCode).getBytes(StandardCharsets.UTF_8)); }
 private String who(){ String l=a.prefs.getString("sip_label","").trim(); return l.isEmpty()?"ext. "+cfg.target:l; }
 private static String clock(){ return new java.text.SimpleDateFormat("HH:mm:ss",Locale.US).format(new java.util.Date()); }
 private void hang(){ Call k=call; if(k!=null){ try{ k.terminate(); }catch(RuntimeException ignored){} } }
 void apply(){ stop(); cfg=load(a); a.tui.callButton(false); a.tui.onHang=this::hang; a.tui.onCancel=this::hang;
  a.tui.onMute=()->{ Call k=call; if(k!=null){ muted=!muted; k.setMicrophoneMuted(muted); a.tui.muted(muted); } };
  a.tui.onVolume=()->{ android.media.AudioManager am=(android.media.AudioManager)a.getSystemService(android.content.Context.AUDIO_SERVICE); int s=android.media.AudioManager.STREAM_VOICE_CALL, max=am.getStreamMaxVolume(s), cur=am.getStreamVolume(s), next=cur>=max?Math.max(1,max/2):Math.min(max,cur+Math.max(1,max/4)); am.setStreamVolume(s,next,0); note="VOLUMEN "+Math.round(next*100f/max)+" %"; a.handler.postDelayed(()->{ if(note.startsWith("VOLUMEN")) note=""; },1500); };
  if(!cfg.on){ state="apagado"; a.tui.connection(null,0); return; }
  try{ Factory f=Factory.instance(); f.enableLogcatLogs(false);
   if(BuildConfig.LAB){ // lab builds keep the SIP stack's own log in a private file so a failed call can be diagnosed afterwards
    final java.io.File lf=new java.io.File(a.getFilesDir(),"intercom.log"); f.getLoggingService().setLogLevel(LogLevel.Message);
    if(logger==null){ logger=new LoggingServiceListener(){ @Override public void onLogMessageWritten(LoggingService s,String domain,LogLevel lev,String msg){ synchronized(Intercom.class){ try{ if(lf.length()>1_500_000){ java.io.File old=new java.io.File(lf.getPath()+".1"); old.delete(); lf.renameTo(old); }
        try(java.io.FileWriter w=new java.io.FileWriter(lf,true)){ w.write(new java.text.SimpleDateFormat("HH:mm:ss.SSS ",Locale.US).format(new java.util.Date())+lev+" "+domain+" "+msg+"\n"); } }catch(java.io.IOException ignored){} } } }; f.getLoggingService().addListener(logger); } }
   core=f.createCore(null,null,a); core.setVideoCaptureEnabled(false); core.setVideoDisplayEnabled(false);
   core.setUseRfc2833ForDtmf(true); core.setUseInfoForDtmf(false); core.setUserAgent("TerminalFacial",BuildConfig.VERSION_NAME);
   core.addListener(new CoreListenerStub(){
    @Override public void onAccountRegistrationStateChanged(Core c,Account acc,RegistrationState st,String msg){ state=st==RegistrationState.Ok?"registrado":st==RegistrationState.Progress?"registrando":st==RegistrationState.Failed?"fallo de registro: "+msg:"sin registrar"; note(); a.tui.callButton(st==RegistrationState.Ok&&call==null); if(st==RegistrationState.Ok) a.tui.connection("EN LÍNEA",TerminalUi.GOOD); else if(st==RegistrationState.Progress) a.tui.connection("CONECTANDO",TerminalUi.SIGNAL); else a.tui.connection("SIN CENTRALITA",TerminalUi.DANGER); }
    @Override public void onCallStateChanged(Core c,Call k,Call.State st,String msg){ onCall(k,st,msg); }
    @Override public void onDtmfReceived(Core c,Call k,int dtmf){ onDtmf(k,(char)dtmf); } });
   core.start(); String tr=cfg.transport.toLowerCase(Locale.ROOT);
   core.addAuthInfo(f.createAuthInfo(cfg.user,null,cfg.password,null,null,cfg.server,null));
   AccountParams ap=core.createAccountParams(); ap.setIdentityAddress(f.createAddress("sip:"+cfg.user+"@"+cfg.server)); ap.setServerAddress(f.createAddress("sip:"+cfg.server+":"+cfg.port+";transport="+tr)); ap.setRegisterEnabled(true); ap.setExpires(300);
   Account acc=core.createAccount(ap); core.addAccount(acc); core.setDefaultAccount(acc); state="registrando"; a.tui.connection("CONECTANDO",TerminalUi.SIGNAL);
  }catch(Throwable t){ state="error: "+t.getClass().getSimpleName()+(t.getMessage()==null?"":" "+t.getMessage()); a.lastError="intercomunicador: "+t.getClass().getSimpleName(); core=null; a.tui.connection("SIN CENTRALITA",TerminalUi.DANGER); } note(); }
 private void note(){ android.util.Log.i("INTERCOM",state); } // state only; never credentials
 void stop(){ if(call!=null){ try{ call.terminate(); }catch(RuntimeException ignored){} ended("cerrado"); } if(core!=null){ try{ core.stop(); }catch(RuntimeException ignored){} core=null; } }
 // The bell button.
 void dial(){ if(core==null||call!=null||!cfg.on) return; if(!a.micReady()){ a.toast("Falta el permiso de micrófono"); return; }
  try{ Address to=core.interpretUrl(cfg.target,false); if(to==null){ a.toast("Extensión no válida"); return; } CallParams cp=core.createCallParams(null); cp.setVideoEnabled(false);
   call=core.inviteAddressWithParams(to,cp); if(call==null){ a.toast("No se pudo llamar"); return; }
   code=new DoorCode(cfg.doorCode); startedMs=System.currentTimeMillis(); answeredMs=0; noAnswer=false; muted=false; note=""; a.calling=true; a.tui.callButton(false); a.tui.ringing(who(),clock()); a.audit("intercomunicador_llamada","",cfg.target);
   final Call mine=call; a.handler.postDelayed(()->{ if(call==mine){ try{ mine.terminate(); }catch(RuntimeException ignored){} } },cfg.maxS*1000L); // a forgotten call does not stay open
   a.handler.removeCallbacks(ticker); a.handler.post(ticker);
  }catch(Throwable t){ a.lastError="intercomunicador: "+t.getClass().getSimpleName(); ended("error"); } }
 // Ten times a second while a call exists: ring countdown before the answer, timer and voice level after it.
 private final Runnable ticker=new Runnable(){ @Override public void run(){ final Call k=call; if(k==null) return; long now=System.currentTimeMillis();
  if(answeredMs==0){ if(CallMeter.ringExpired(startedMs,now,RING_S,false)){ noAnswer=true; try{ k.terminate(); }catch(RuntimeException ignored){} a.handler.postDelayed(()->{ if(call==k) ended("sin respuesta"); },3000); return; }
   a.tui.ringTick((now-startedMs)/1000,CallMeter.ringFraction(startedMs,now,RING_S),CallMeter.ringLeft(startedMs,now,RING_S)); }
  else { float db; try{ db=k.getPlayVolume(); }catch(RuntimeException e){ db=Float.NaN; }
   a.tui.callTick(CallMeter.mmss((now-answeredMs)/1000),CallMeter.level(db),!note.isEmpty()?note:muted?"MICRÓFONO SILENCIADO":CallMeter.speaking(db)?who().toUpperCase(new Locale("es"))+" ESTÁ HABLANDO":""); }
  a.handler.postDelayed(this,100); } };
 private void onCall(Call k,Call.State st,String msg){
  if(st==Call.State.IncomingReceived||st==Call.State.IncomingEarlyMedia){ try{ k.decline(Reason.Declined); }catch(RuntimeException ignored){} return; } // this terminal only calls out
  if(k!=call) return;
  if(st==Call.State.OutgoingRinging){ if(answeredMs==0) a.tui.rang(clock()); }
  else if(st==Call.State.Connected||st==Call.State.StreamsRunning){ if(answeredMs==0){ answeredMs=System.currentTimeMillis(); k.setMicrophoneMuted(false); k.setSpeakerMuted(false); a.tui.inCall(who(),"Intercomunicador · ext. "+cfg.target); } route(k); }
  else if(st==Call.State.End||st==Call.State.Error||st==Call.State.Released) ended(noAnswer||st==Call.State.Error?"sin respuesta":"finalizada"); }
 private void onDtmf(Call k,char digit){ if(k!=call||code==null) return; Call.State st=k.getState(); boolean connected=st==Call.State.Connected||st==Call.State.StreamsRunning;
  String remote=k.getRemoteAddress()==null?null:k.getRemoteAddress().getUsername();
  if(!IntercomRule.mayOpen(cfg.on,k.getDir()==Call.Dir.Outgoing,connected,remote,cfg.target)) return;
  if(code.feed(digit,System.nanoTime())){ a.door.open("intercomunicador, extensión "+cfg.target); setStatus("Puerta: orden registrada (simulada)"); } else if(code.blocked()) setStatus("Código bloqueado en esta llamada"); }
 private void ended(String why){ if(call==null) return; boolean answered=answeredMs!=0; long secs=answered?(System.currentTimeMillis()-answeredMs)/1000:0; call=null; code=null; startedMs=0; answeredMs=0; a.calling=false; a.handler.removeCallbacks(ticker); unroute(); a.tui.home();
  if(!answered&&!"cerrado".equals(why)) a.toast(noAnswer?"Nadie respondió":"Llamada cancelada"); a.audit("intercomunicador_fin","",(answered?why:"sin contestar")+", "+secs+" s"); a.tui.callButton(core!=null&&"registrado".equals(state)); }
 // A wall terminal talks through the loudspeaker, never the earpiece. Both the SIP stack and Android are told so.
 private void route(Call k){ StringBuilder seen=new StringBuilder();
  for(AudioDevice d:core.getExtendedAudioDevices()){ seen.append(d.getType()).append('/').append(d.getCapabilities()).append(' ');
   if(d.getType()==AudioDevice.Type.Speaker&&d.hasCapability(AudioDevice.Capabilities.CapabilityPlay)) k.setOutputAudioDevice(d);
   if(d.getType()==AudioDevice.Type.Microphone&&d.hasCapability(AudioDevice.Capabilities.CapabilityRecord)) k.setInputAudioDevice(d); }
  android.media.AudioManager am=(android.media.AudioManager)a.getSystemService(android.content.Context.AUDIO_SERVICE); if(oldMode==-2) oldMode=am.getMode(); am.setMode(android.media.AudioManager.MODE_IN_COMMUNICATION);
  for(android.media.AudioDeviceInfo i:am.getAvailableCommunicationDevices()) if(i.getType()==android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER){ am.setCommunicationDevice(i); break; }
  int max=am.getStreamMaxVolume(android.media.AudioManager.STREAM_VOICE_CALL); if(am.getStreamVolume(android.media.AudioManager.STREAM_VOICE_CALL)<max*3/4) am.setStreamVolume(android.media.AudioManager.STREAM_VOICE_CALL,max*3/4,0);
  android.util.Log.i("INTERCOM","audio: "+seen+"| mic permiso="+(a.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==android.content.pm.PackageManager.PERMISSION_GRANTED)+" mute="+am.isMicrophoneMute()+" vol="+am.getStreamVolume(android.media.AudioManager.STREAM_VOICE_CALL)+"/"+max); }
 private void unroute(){ if(oldMode==-2) return; android.media.AudioManager am=(android.media.AudioManager)a.getSystemService(android.content.Context.AUDIO_SERVICE); am.clearCommunicationDevice(); am.setMode(oldMode); oldMode=-2; }
 private void setStatus(String s){ note=s.toUpperCase(new Locale("es")); }
}
