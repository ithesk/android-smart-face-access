package lab.gate;
import javax.net.ssl.*; import java.io.*; import java.net.*; import java.nio.charset.StandardCharsets; import java.time.*; import java.time.format.DateTimeFormatter; import java.util.*; import java.util.concurrent.*;
// HTTPS administration panel served by the terminal itself, on the local network. Off unless the administrator
// turns it on at the terminal. Access rules are lab.gate.WebGuard and parsing is lab.gate.Http (both covered by WebTest).
// Enrollment and the administrator password are NOT available here: they stay on the device.
final class Web {
 static int PORT=8443; // not final only so the device test can run beside a live terminal
 private final Main a; private final WebSessions sessions=new WebSessions(); private final Pin.Guard throttle=new Pin.Guard(WebGuard.LOGIN_MAX,WebGuard.LOGIN_LOCK_NS);
 private volatile SSLServerSocket server; private ThreadPoolExecutor pool; volatile String fingerprint="";
 Web(Main a){ this.a=a; }
 boolean running(){ SSLServerSocket s=server; return s!=null&&!s.isClosed(); }
 synchronized void start() throws Exception { if(running()) return; SSLContext ctx=WebTls.context(); fingerprint=WebTls.fingerprint(WebTls.certificate());
  SSLServerSocket s=(SSLServerSocket)ctx.getServerSocketFactory().createServerSocket(); s.setReuseAddress(true); s.bind(new InetSocketAddress(PORT),8);
  List<String> ps=new ArrayList<>(); for(String p:s.getSupportedProtocols()) if(p.equals("TLSv1.2")||p.equals("TLSv1.3")) ps.add(p); s.setEnabledProtocols(ps.toArray(new String[0]));
  pool=new ThreadPoolExecutor(4,4,30,TimeUnit.SECONDS,new ArrayBlockingQueue<>(8),new ThreadPoolExecutor.AbortPolicy()); server=s;
  Thread t=new Thread(()->{ while(!s.isClosed()){ try{ final Socket c=s.accept(); try{ pool.execute(()->serve(c)); }catch(RejectedExecutionException full){ close(c); } }catch(IOException e){ if(s.isClosed()) break; } } },"web-accept"); t.setDaemon(true); t.start(); }
 synchronized void stop(){ sessions.revokeAll(); SSLServerSocket s=server; server=null; if(s!=null) try{ s.close(); }catch(IOException ignored){} if(pool!=null){ pool.shutdownNow(); pool=null; } }
 void revokeSessions(){ sessions.revokeAll(); }
 static List<String> addresses(){ List<String> l=new ArrayList<>(); try{ for(NetworkInterface n:Collections.list(NetworkInterface.getNetworkInterfaces())){ if(!n.isUp()||n.isLoopback()) continue; for(InetAddress i:Collections.list(n.getInetAddresses())) if(i instanceof Inet4Address) l.add(i.getHostAddress()); } }catch(Exception ignored){} return l; }
 private static void close(Socket c){ try{ c.close(); }catch(IOException ignored){} }
 // ---- one request per connection ----
 private static final class Reply { int status=200; String type="application/json; charset=utf-8"; byte[] body=new byte[0]; final List<String> extra=new ArrayList<>();
  static Reply json(String s){ Reply r=new Reply(); r.body=s.getBytes(StandardCharsets.UTF_8); return r; } static Reply error(int st,String code){ Reply r=json(Json.obj("error",code)); r.status=st; return r; } }
 private void serve(Socket c){ try{ c.setSoTimeout(10_000); Reply r; Http.Request q=null;
   try{ q=Http.parse(new BufferedInputStream(c.getInputStream())); q.remote=c.getInetAddress().getHostAddress(); r=route(q); }
   catch(Http.Bad e){ r=Reply.error(e.status,"peticion_no_valida"); }
   catch(SocketTimeoutException|SSLException e){ return; }
   catch(Throwable t){ a.lastError="web: "+t.getClass().getSimpleName(); r=Reply.error(500,"error_interno"); }
   StringBuilder h=new StringBuilder("HTTP/1.1 ").append(r.status).append(r.status==200?" OK":" Error").append("\r\nContent-Type: ").append(r.type).append("\r\nContent-Length: ").append(r.body.length)
    .append("\r\nConnection: close\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\nReferrer-Policy: no-referrer\r\nContent-Security-Policy: default-src 'none'; script-src 'self'; style-src 'self'; connect-src 'self'; form-action 'self'; frame-ancestors 'none'; base-uri 'none'\r\n");
   for(String x:r.extra) h.append(x).append("\r\n"); h.append("\r\n"); OutputStream o=c.getOutputStream(); o.write(h.toString().getBytes(StandardCharsets.ISO_8859_1)); o.write(r.body); o.flush();
  }catch(IOException ignored){} finally{ close(c); } }
 private Reply asset(String name,String type) throws IOException { try(InputStream in=a.getAssets().open("web/"+name)){ ByteArrayOutputStream bo=new ByteArrayOutputStream(); byte[] buf=new byte[8192]; int n; while((n=in.read(buf))>0) bo.write(buf,0,n); Reply r=new Reply(); r.type=type; r.body=bo.toByteArray(); return r; } }
 private void audit(Http.Request q,String action,String target,String detail){ a.audit("web_"+action,target,(detail==null||detail.isEmpty()?"":detail+" · ")+"desde "+q.remote); }
 private Reply route(Http.Request q) throws Exception { long now=System.nanoTime(); WebGuard.Result g=WebGuard.check(q,sessions,now);
  if(g.status!=200) return Reply.error(g.status,g.status==401?"sin_sesion":"prohibido");
  String p=q.path; boolean get=q.method.equals("GET");
  if(get&&p.equals("/")) return asset("index.html","text/html; charset=utf-8"); if(get&&p.equals("/app.js")) return asset("app.js","text/javascript; charset=utf-8"); if(get&&p.equals("/app.css")) return asset("app.css","text/css; charset=utf-8");
  if(!get&&p.equals("/api/login")) return login(q,now);
  if(!get&&p.equals("/api/logout")){ sessions.revoke(g.session.token); audit(q,"salida","",""); Reply r=Reply.json("{}"); r.extra.add("Set-Cookie: sid=; Path=/; Max-Age=0; HttpOnly; Secure; SameSite=Strict"); return r; }
  if(get&&p.equals("/api/state")) return state(g.session); if(get&&p.equals("/api/summary")) return summary(); if(get&&p.equals("/api/users")) return users(); if(get&&p.equals("/api/events")) return events(); if(get&&p.equals("/api/audit")) return auditLog(); if(get&&p.equals("/api/export")) return export(q);
  if(!get&&p.equals("/api/user")) return editUser(q); if(!get&&p.equals("/api/user/delete")) return deleteUser(q); if(!get&&p.equals("/api/mode")) return mode(q); if(!get&&p.equals("/api/kiosk")) return kiosk(q); if(!get&&p.equals("/api/power")) return power(q); if(!get&&p.equals("/api/sip")) return sip(q); if(!get&&p.equals("/api/settings")) return settings(q);
  return Reply.error(404,"no_existe"); }
 private Reply login(Http.Request q,long now){ if(!a.gate().configured()) return Reply.error(403,"sin_configurar");
  synchronized(throttle){ if(throttle.locked("web",now)){ return Reply.error(429,"bloqueado"); }
   if(!a.gate().matches(q.form.get("password"))){ throttle.failed("web",now); boolean locked=throttle.locked("web",now); audit(q,locked?"bloqueado":"clave_incorrecta","",""); return Reply.error(locked?429:401,locked?"bloqueado":"incorrecta"); }
   throttle.succeeded("web"); }
  WebSessions.S s=sessions.create(now); audit(q,"entrada","",""); Reply r=Reply.json(Json.obj("csrf",s.csrf)); r.extra.add("Set-Cookie: sid="+s.token+"; Path=/; HttpOnly; Secure; SameSite=Strict"); return r; }
 private static String modeName(Policy.Mode m){ return m==Policy.Mode.ATTENDANCE?"asistencia":m==Policy.Mode.ACCESS?"acceso":m==Policy.Mode.COMBINED?"asistencia + acceso":"laboratorio"; }
 private Reply state(WebSessions.S s){ android.content.SharedPreferences p=a.prefs;
  return Reply.json(Json.obj("csrf",s.csrf,"version",BuildConfig.VERSION_NAME,"lab",BuildConfig.LAB,"mode",a.mode.name(),"users",a.users.size(),"diag",a.admin.diagText(),"kiosk",KioskRule.state(p.getBoolean("kiosk",false),Kiosk.owner(a)).name(),"kiosk_owner",Kiosk.owner(a),"kiosk_locked",Kiosk.locked(a),"package",a.getPackageName(),
   "settings",new Json.Raw(Json.obj("interval_s",p.getInt("interval_s",60),"doubt",p.getFloat("doubt",0.97f),"require_pin",p.getBoolean("require_pin",true),"sound",p.getBoolean("sound",true),"show_metrics",p.getBoolean("show_metrics",false),"lab_passive",p.getBoolean("lab_passive",true),"lab_active",p.getBoolean("lab_active",true),"lab_identity",p.getBoolean("lab_identity",true),"standby_s",p.getInt("standby_s",60),"dim",p.getInt("dim",3),"bright",p.getInt("bright",0),"charge_on",p.getBoolean("charge_on",false),"charge_low",p.getInt("charge_low",45),"charge_high",p.getInt("charge_high",50),"charge_temp",p.getInt("charge_temp",42))),"charge",new Json.Raw(chargeJson()),"sip",new Json.Raw(sipJson()))); }
 // The SIP password and the door code are never sent back: only whether they are set.
 private String sipJson(){ Edits.Sip s=Intercom.load(a); return Json.obj("on",s.on,"server",s.server,"port",s.port,"transport",s.transport,"user",s.user,"target",s.target,"max_s",s.maxS,"has_password",!s.password.isEmpty(),"has_code",!s.doorCode.isEmpty(),"state",a.intercom==null?"apagado":a.intercom.state); }
 private Reply sip(Http.Request q) throws Exception { Edits.Sip n=Edits.sip(q.form); if(n.error!=null) return Reply.error(400,n.error); Edits.Sip old=Intercom.load(a);
  if(n.password.isEmpty()) n.password=old.password; boolean clearCode=q.form.containsKey("clear_code"); if(n.doorCode.isEmpty()&&!clearCode) n.doorCode=old.doorCode;
  if(n.on&&n.password.isEmpty()) return Reply.error(400,"sip_sin_clave");
  List<String> c=new ArrayList<>(); if(n.on!=old.on) c.add(n.on?"activado":"desactivado"); if(!n.server.equals(old.server)||n.port!=old.port||!n.transport.equals(old.transport)) c.add("servidor "+n.server+":"+n.port+" "+n.transport); if(!n.user.equals(old.user)) c.add("extensión propia "+n.user); if(!n.target.equals(old.target)) c.add("llama a "+n.target);
  if(!n.password.equals(old.password)) c.add("contraseña cambiada"); if(!n.doorCode.equals(old.doorCode)) c.add(n.doorCode.isEmpty()?"código de puerta quitado":"código de puerta cambiado"); if(n.maxS!=old.maxS) c.add("duración máxima "+n.maxS+" s");
  Intercom.save(a,n); final FutureTask<Boolean> f=new FutureTask<>(()->{ a.intercom.apply(); return true; }); a.ui.execute(f); f.get(10,TimeUnit.SECONDS); if(!c.isEmpty()) audit(q,"intercomunicador","",String.join("; ",c)); return Reply.json("{}"); }
 private String chargeJson(){ Map<String,String> s=Charge.status(a); List<Object> kv=new ArrayList<>(); for(Map.Entry<String,String> e:s.entrySet()){ kv.add(e.getKey()); kv.add(e.getValue()); } return Json.obj(kv.toArray()); }
 // Screen standby, brightness and charge limit. The charge limits are only written to a file; a root script outside the app applies them.
 private Reply power(Http.Request q){ Edits.Power n=Edits.power(q.form); if(n.error!=null) return Reply.error(400,n.error); android.content.SharedPreferences p=a.prefs; List<String> c=new ArrayList<>();
  if(n.standbyS!=p.getInt("standby_s",60)) c.add("reposo: "+p.getInt("standby_s",60)+"→"+n.standbyS+" s"); if(n.dim!=p.getInt("dim",3)) c.add("brillo en reposo: "+n.dim+" %"); if(n.bright!=p.getInt("bright",0)) c.add("brillo: "+(n.bright==0?"del sistema":n.bright+" %"));
  boolean chargeChanged=n.chargeOn!=p.getBoolean("charge_on",false)||n.low!=p.getInt("charge_low",45)||n.high!=p.getInt("charge_high",50)||n.maxTemp!=p.getInt("charge_temp",42);
  if(chargeChanged){ c.add("límite de carga: "+(n.chargeOn?n.low+"–"+n.high+" %, corte a "+n.maxTemp+" °C":"desactivado")); try{ Charge.write(a,n.chargeOn,n.low,n.high,n.maxTemp); }catch(IOException e){ return Reply.error(500,"error_interno"); } }
  p.edit().putInt("standby_s",n.standbyS).putInt("dim",n.dim).putInt("bright",n.bright).putBoolean("charge_on",n.chargeOn).putInt("charge_low",n.low).putInt("charge_high",n.high).putInt("charge_temp",n.maxTemp).commit();
  a.ui.execute(a::applySettings); if(!c.isEmpty()) audit(q,"energia","",String.join("; ",c)); return Reply.json("{}"); }
 // Dashboard: today's activity (lab.gate.Stats, covered by StatsTest), who is in, and the device's health.
 private Reply summary(){ long now=System.currentTimeMillis(); ZoneId z=ZoneId.systemDefault(); long dayStart=Instant.ofEpochMilli(now).atZone(z).toLocalDate().atStartOfDay(z).toInstant().toEpochMilli();
  List<Export.Row> rows=new ArrayList<>(); Map<String,Long> lastEntry=new HashMap<>(); for(Event e:a.db.events().since(dayStart)){ rows.add(e.row()); if("ENTRY".equals(e.kind)&&"ok".equals(e.result)) lastEntry.put(e.userUuid,e.epochMs); }
  Stats s=Stats.day(rows,now,z); List<String> hours=new ArrayList<>(); for(int h:s.hours) hours.add(String.valueOf(h));
  List<String> present=new ArrayList<>(); DateTimeFormatter hm=DateTimeFormatter.ofPattern("HH:mm"); for(String id:s.present){ User u=a.find(id); Long t=lastEntry.get(id); present.add(Json.obj("name",u==null?"(eliminado)":u.name,"code",u==null?"":u.employeeCode,"dept",u==null?"":u.department,"since",t==null?"":Instant.ofEpochMilli(t).atZone(z).format(hm))); }
  android.content.Intent bat=a.registerReceiver(null,new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)); android.os.PowerManager pm=(android.os.PowerManager)a.getSystemService(android.content.Context.POWER_SERVICE);
  android.app.ActivityManager.MemoryInfo mi=new android.app.ActivityManager.MemoryInfo(); ((android.app.ActivityManager)a.getSystemService(android.content.Context.ACTIVITY_SERVICE)).getMemoryInfo(mi);
  boolean chainOk; int auditCount; try{ List<AuditChain.Entry> c=a.auditDb.chain(); auditCount=c.size(); chainOk=AuditChain.verify(c)<0; }catch(Throwable t){ auditCount=-1; chainOk=false; }
  String device=Json.obj("battery",bat==null?null:bat.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL,-1),"temp_c",bat==null?null:bat.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE,0)/10.0,"plugged",bat!=null&&bat.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED,0)>0,
   "thermal",pm.getCurrentThermalStatus(),"free_mb",mi.availMem/1048576,"low_memory",mi.lowMemory,"kiosk",KioskRule.state(a.prefs.getBoolean("kiosk",false),Kiosk.owner(a)).name(),"locked",Kiosk.locked(a),"mode",a.mode.name(),"last_error",a.lastError,"audit_ok",chainOk,"audit_count",auditCount,"health",new Json.Raw(health(bat)));
  return Reply.json(Json.obj("time",when(now),"users",a.users.size(),"events_total",a.db.events().count(),"today",new Json.Raw(Json.obj("entries",s.entries,"exits",s.exits,"access",s.access,"denied",s.denied,"hours",Json.arr(hours))),"present",Json.arr(present),"recent",Json.arr(eventRows(12)),"device",new Json.Raw(device))); }
 // What an operator needs to see at a glance: power, heat, network, storage and the services of the terminal.
 private String health(android.content.Intent bat){ android.content.Context c=a;
  int plug=bat==null?0:bat.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED,0), st=bat==null?0:bat.getIntExtra(android.os.BatteryManager.EXTRA_STATUS,0), hl=bat==null?0:bat.getIntExtra(android.os.BatteryManager.EXTRA_HEALTH,0);
  String source=plug==android.os.BatteryManager.BATTERY_PLUGGED_AC?"cargador de pared":plug==android.os.BatteryManager.BATTERY_PLUGGED_USB?"USB":plug==android.os.BatteryManager.BATTERY_PLUGGED_WIRELESS?"inalámbrico":plug!=0?"conectado":"sin alimentación";
  String status=st==android.os.BatteryManager.BATTERY_STATUS_CHARGING?"cargando":st==android.os.BatteryManager.BATTERY_STATUS_FULL?"completa":st==android.os.BatteryManager.BATTERY_STATUS_NOT_CHARGING?"sin cargar (enchufado)":st==android.os.BatteryManager.BATTERY_STATUS_DISCHARGING?"descargando":"desconocido";
  String healthS=hl==android.os.BatteryManager.BATTERY_HEALTH_GOOD?"buena":hl==android.os.BatteryManager.BATTERY_HEALTH_OVERHEAT?"sobrecalentada":hl==android.os.BatteryManager.BATTERY_HEALTH_COLD?"fría":hl==android.os.BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE?"sobretensión":hl==android.os.BatteryManager.BATTERY_HEALTH_DEAD?"agotada":hl==android.os.BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE?"fallo":"desconocida";
  Integer ma=null; try{ int ua=((android.os.BatteryManager)c.getSystemService(android.content.Context.BATTERY_SERVICE)).getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CURRENT_NOW); if(ua!=Integer.MIN_VALUE&&ua!=0) ma=Math.abs(ua)>100000?ua/1000:ua; }catch(RuntimeException ignored){} // most phones report microamperes, a few milliamperes
  Map<String,Object> hs=Health.sample(c);
  List<String> ips=addresses(); long freeMb=-1,totalMb=-1; try{ android.os.StatFs fs=new android.os.StatFs(c.getFilesDir().getPath()); freeMb=fs.getAvailableBytes()/1048576; totalMb=fs.getTotalBytes()/1048576; }catch(RuntimeException ignored){}
  Map<String,String> ch=Charge.status(c); android.content.SharedPreferences p=a.prefs; long lastEvent=0; try{ List<Event> r=a.db.events().recent(1); if(!r.isEmpty()) lastEvent=r.get(0).epochMs; }catch(Throwable ignored){}
  return Json.obj("source",source,"status",status,"battery_health",healthS,"voltage_mv",bat==null?null:bat.getIntExtra(android.os.BatteryManager.EXTRA_VOLTAGE,0),"current_ma",ma,
   "wifi",hs.get("wifi"),"wifi_dbm",hs.get("wifi_dbm"),"wifi_mbps",hs.get("wifi_mbps"),"ram_total_mb",hs.get("ram_total_mb"),"ram_free_mb",hs.get("ram_free_mb"),"app_mb",hs.get("app_mb"),"cores",hs.get("cores"),"app_cpu_pct",hs.get("app_cpu_pct"),"cpu_pct",hs.get("cpu_pct"),"cpu_temp_c",hs.get("cpu_temp_c"),"ip",ips.isEmpty()?"":ips.get(0),"storage_free_mb",freeMb,"storage_total_mb",totalMb,"uptime_h",android.os.SystemClock.elapsedRealtime()/3600000.0,"app_uptime_h",(android.os.SystemClock.elapsedRealtime()-android.os.Process.getStartElapsedRealtime())/3600000.0,
   "charge_limit",p.getBoolean("charge_on",false),"charge_low",p.getInt("charge_low",45),"charge_high",p.getInt("charge_high",50),"charge_agent","1".equals(ch.get("fresh")),
   "sip",a.intercom==null?"apagado":a.intercom.state,"in_call",a.intercom!=null&&a.intercom.inCall(),"standby_s",p.getInt("standby_s",60),"last_event",lastEvent==0?"":when(lastEvent),"camera_ok",!"Cámara no disponible".equals(a.lastError)); }
 private List<String> eventRows(int n){ List<String> l=new ArrayList<>(); for(Event e:a.db.events().recent(n)){ User u=a.find(e.userUuid);
   l.add(Json.obj("id",e.id,"time",when(e.epochMs),"kind",e.kind,"mode",e.mode,"ok",e.result.equals("ok"),"result",e.result.equals("ok")?"":Main.reasonText(e.result),"user",u==null?(e.userUuid.isEmpty()?"":"(eliminado)"):u.name,"code",e.employeeCode)); } return l; }
 private Reply users(){ List<String> l=new ArrayList<>(); for(User u:a.users) l.add(Json.obj("id",u.id,"name",u.name,"code",u.employeeCode,"dept",u.department,"active",u.active,"access",u.access,"days",u.days==0?"":Edits.days(u.days),"from",Edits.hm(u.startMin),"to",Edits.hm(u.endMin),"pin",u.pinHash!=null,"templates",u.templates.size(),"created",u.created));
  return Reply.json(Json.obj("users",Json.arr(l))); }
 private <T> T onAnalysis(Callable<T> c) throws Exception { return a.analysis.submit(c).get(8,TimeUnit.SECONDS); } // the analysis thread owns the user list
 private Reply editUser(final Http.Request q) throws Exception { final String id=q.form.get("id");
  String err=onAnalysis(()->{ User u=a.find(id); if(u==null) return "usuario_desconocido"; Edits.UserEdit e=Edits.user(u,q.form); if(e.error!=null) return e.error; a.admin.replace(u.id,e.user); audit(q,"usuario_editado",u.id,e.detail); return null; });
  return err==null?Reply.json("{}"):Reply.error(err.equals("usuario_desconocido")?404:400,err); }
 private Reply deleteUser(final Http.Request q) throws Exception { final String id=q.form.get("id");
  boolean ok=onAnalysis(()->{ User u=a.find(id); if(u==null) return false; a.admin.replace(u.id,null); audit(q,"usuario_eliminado",u.id,""); return true; }); return ok?Reply.json("{}"):Reply.error(404,"usuario_desconocido"); }
 private Reply mode(Http.Request q){ Policy.Mode m; try{ m=Policy.Mode.valueOf(String.valueOf(q.form.get("mode"))); }catch(IllegalArgumentException e){ return Reply.error(400,"modo_no_valido"); }
  if(m==Policy.Mode.LAB&&!BuildConfig.LAB) return Reply.error(400,"modo_no_valido"); Policy.Mode old=a.mode; if(m!=old){ a.mode=m; a.prefs.edit().putString("mode",m.name()).apply(); a.ui.execute(a::showMode); audit(q,"modo","",modeName(old)+" → "+modeName(m)); } return Reply.json("{}"); }
 // Arming or disarming the kiosk remotely. The change is applied on the UI thread; the reply reports what was actually achieved.
 private Reply kiosk(Http.Request q) throws Exception { final boolean on="1".equals(q.form.get("on")), was=a.prefs.getBoolean("kiosk",false); a.prefs.edit().putBoolean("kiosk",on).commit();
  final FutureTask<KioskRule.State> f=new FutureTask<>(a::applyKiosk); a.ui.execute(f); KioskRule.State s=f.get(8,TimeUnit.SECONDS); if(on!=was) audit(q,on?"quiosco_activado":"quiosco_desactivado","",s.name());
  return Reply.json(Json.obj("kiosk",s.name())); }
 private Reply settings(Http.Request q){ Edits.Settings s=Edits.settings(q.form); if(s.error!=null) return Reply.error(400,s.error); android.content.SharedPreferences p=a.prefs; List<String> c=new ArrayList<>();
  if(s.intervalS!=p.getInt("interval_s",60)) c.add("intervalo: "+p.getInt("interval_s",60)+"→"+s.intervalS+" s"); if(s.requirePin!=p.getBoolean("require_pin",true)) c.add("exigir PIN: "+(s.requirePin?"no→sí":"sí→no")); if(s.doubt!=p.getFloat("doubt",0.97f)) c.add("duda: "+p.getFloat("doubt",0.97f)+"→"+s.doubt); if(s.sound!=p.getBoolean("sound",true)) c.add("sonido: "+(s.sound?"no→sí":"sí→no"));
  android.content.SharedPreferences.Editor ed=p.edit().putInt("interval_s",s.intervalS).putBoolean("require_pin",s.requirePin).putFloat("doubt",s.doubt).putBoolean("sound",s.sound);
  if(BuildConfig.LAB){ if(s.labPassive!=p.getBoolean("lab_passive",true)||s.labActive!=p.getBoolean("lab_active",true)||s.labIdentity!=p.getBoolean("lab_identity",true)) c.add("capas de laboratorio: vida "+(s.labPassive?"sí":"no")+", gestos "+(s.labActive?"sí":"no")+", identidad "+(s.labIdentity?"sí":"no"));
   ed.putBoolean("show_metrics",s.showMetrics).putBoolean("lab_passive",s.labPassive).putBoolean("lab_active",s.labActive).putBoolean("lab_identity",s.labIdentity); }
  ed.commit(); a.applySettings(); if(!c.isEmpty()) audit(q,"ajustes","",String.join("; ",c)); return Reply.json("{}"); }
 private static final DateTimeFormatter DT=DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
 private static String when(long ms){ return Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DT); }
 private Reply events(){ return Reply.json(Json.obj("count",a.db.events().count(),"events",Json.arr(eventRows(1000)))); }
 private Reply auditLog(){ List<AuditChain.Entry> chain=a.auditDb.chain(); int bad=AuditChain.verify(chain); List<String> l=new ArrayList<>();
  for(int i=chain.size()-1;i>=Math.max(0,chain.size()-300);i--){ AuditChain.Entry e=chain.get(i); User u=e.target.isEmpty()?null:a.find(e.target); l.add(Json.obj("n",i+1,"time",when(e.epochMs),"action",e.action,"target",e.target.isEmpty()?"":u==null?e.target.substring(0,Math.min(8,e.target.length())):u.name,"detail",e.detail)); }
  return Reply.json(Json.obj("count",chain.size(),"broken_at",bad<0?null:bad+1,"entries",Json.arr(l))); }
 private Reply export(Http.Request q){ String kind=String.valueOf(q.query.get("kind")); List<Export.Row> rows=new ArrayList<>(); for(Event e:a.db.events().all()) rows.add(e.row()); ZoneId z=ZoneId.systemDefault();
  String stamp=LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")), body, name, type;
  if(kind.equals("csv")){ body=Export.csv(rows,z); name="eventos-"+stamp+".csv"; type="text/csv; charset=utf-8"; } else if(kind.equals("json")){ body=Export.json(rows,z); name="eventos-"+stamp+".json"; type="application/json; charset=utf-8"; }
  else if(kind.equals("odoo")){ body=Odoo.json(Odoo.map(rows)); name="odoo-asistencia-"+stamp+".json"; type="application/json; charset=utf-8"; } else return Reply.error(400,"formato_no_valido");
  audit(q,"exportacion","",kind+", "+rows.size()+" eventos"); Reply r=new Reply(); r.type=type; r.body=body.getBytes(StandardCharsets.UTF_8); r.extra.add("Content-Disposition: attachment; filename=\""+name+"\""); return r; }
}
