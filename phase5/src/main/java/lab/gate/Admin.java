package lab.gate;
import android.app.AlertDialog; import android.content.DialogInterface; import android.text.InputType; import android.view.WindowManager; import android.widget.*;
import java.io.*; import java.time.*; import java.time.format.DateTimeFormatter; import java.util.*;
// Administrator panel. Nothing here opens without the administrator password (lab.gate.AdminGate, covered by AdminTest);
// the session closes after two idle minutes, and every change is written to the audit history.
// While the panel is open the terminal does not process faces. UI thread unless noted.
final class Admin {
 private final Main a; Admin(Main a){ this.a=a; }
 private static final String[] DAYS={"L","M","X","J","V","S","D"};
 private final List<AlertDialog> open=new ArrayList<>(); volatile boolean inSession; private int entry; static final long PROMPT_MS=60_000;
 private static final DateTimeFormatter DT=DateTimeFormatter.ofPattern("dd/MM HH:mm");
 // ---- session ----
 private AlertDialog show(AlertDialog.Builder b){ final AlertDialog d=b.create(); d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE); d.setOnDismissListener(x->open.remove(d)); open.add(d); d.show(); return d; }
 void dismissAll(){ for(AlertDialog d:new ArrayList<>(open)) if(d.isShowing()) d.dismiss(); open.clear(); }
 private void persistGate(){ final byte[] blob=a.gate().export(); a.io.execute(()->{ try{ a.adminVault.save(blob); }catch(Throwable t){ a.lastError="credencial: "+t.getClass().getSimpleName(); a.ui.execute(()->a.toast("No se pudo guardar la credencial")); } }); }
 // True when the session is still open; it also counts as activity.
 private boolean alive(){ long now=System.nanoTime(); if(!a.gate().active(now)){ expired(); return false; } a.gate().touch(now); return true; }
 void leave(){ a.gate().lock(); dismissAll(); inSession=false; entry++; a.adminOpen=false; }
 private void cancelPrompt(){ entry++; a.adminOpen=false; }
 void expired(){ if(!a.adminOpen||!inSession) return; leave(); a.audit("sesion_caducada","",""); a.toast("Sesión de administrador cerrada por inactividad"); }
 void reopen(){ if(alive()) menu(); }
 void enter(){ if(a.adminOpen) return; a.adminOpen=true; final int e=++entry;
  // An unanswered password prompt must not keep the terminal out of service.
  a.handler.postDelayed(()->{ if(e==entry&&a.adminOpen&&!inSession){ dismissAll(); cancelPrompt(); } },PROMPT_MS); if(!a.gate().configured()) setup(); else if(a.gate().active(System.nanoTime())) menu(); else login(null); }
 private EditText secret(LinearLayout box,String hint){ EditText e=new EditText(a); e.setHint(hint); e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD); box.addView(e); return e; }
 private LinearLayout box(){ LinearLayout b=new LinearLayout(a); b.setOrientation(LinearLayout.VERTICAL); b.setPadding(48,8,48,8); return b; }
 private static String take(EditText e){ String s=e.getText().toString(); e.setText(""); return s; }
 private static String why(String r){ switch(r){ case "debil": return "Contraseña demasiado débil: mínimo 8 caracteres, no trivial"; case "no_coinciden": return "Las dos contraseñas no coinciden"; case "incorrecta": return "Contraseña actual incorrecta"; case "sin_sesion": return "Sesión cerrada"; default: return r; } }
 private void setup(){ LinearLayout b=box(); final EditText p1=secret(b,"Contraseña nueva (mínimo 8 caracteres)"), p2=secret(b,"Repítela");
  show(new AlertDialog.Builder(a).setTitle("Crear contraseña de administrador").setMessage("Protege usuarios, permisos, PIN, ajustes y exportación. No hay contraseña por defecto ni recuperación: si se pierde hay que borrar los datos de la app.").setView(b).setCancelable(false)
   .setPositiveButton("Crear",(d,w)->{ final String s1=take(p1), s2=take(p2); a.io.execute(()->{ final String r=a.gate().setup(s1,s2,System.nanoTime()); if(r.equals("ok")){ persistGate(); a.audit("admin_creado","",""); }
     a.ui.execute(()->{ if(r.equals("ok")) menu(); else { a.toast(why(r)); setup(); } }); }); })
   .setNegativeButton("Cancelar",(d,w)->cancelPrompt())); }
 private void login(String note){ LinearLayout b=box(); final EditText p=secret(b,"Contraseña");
  show(new AlertDialog.Builder(a).setTitle("Administrador").setMessage(note==null?"Introduce la contraseña de administrador.":note).setView(b).setCancelable(false)
   .setPositiveButton("Entrar",(d,w)->{ final String s=take(p); a.io.execute(()->{ final String r=a.gate().login(s,System.nanoTime()); persistGate(); // the failure count must survive a restart
     a.audit(r.equals("ok")?"admin_entrada":r.equals("bloqueado")?"admin_bloqueado":"admin_clave_incorrecta","","");
     a.ui.execute(()->{ if(r.equals("ok")) menu(); else if(r.equals("bloqueado")){ cancelPrompt(); a.toast("Administración bloqueada 5 minutos por intentos fallidos"); } else login("Contraseña incorrecta. Intentos restantes: "+r.substring(r.indexOf(':')+1)); }); }); })
   .setNegativeButton("Cancelar",(d,w)->cancelPrompt())); }
 void menu(){ inSession=true; if(!alive()) return; final List<String> items=new ArrayList<>(Arrays.asList("Registrar usuario","Usuarios","Eventos y exportación","Modo de funcionamiento","Ajustes","Historial de auditoría","Diagnóstico","Administración web","Modo quiosco","Cambiar contraseña","Salir de la app","Cerrar sesión (volver al terminal)"));
  show(new AlertDialog.Builder(a).setTitle("Administración").setItems(items.toArray(new String[0]),(d,w)->{ if(!alive()) return; switch(w){ case 0: a.askName(); break; case 1: users(); break; case 2: events(); break; case 3: mode(); break; case 4: settings(); break; case 5: auditLog(); break; case 6: diagnostics(); break; case 7: web(); break; case 8: kiosk(); break; case 9: changePassword(); break; case 10: exitApp(); break; default: a.audit("admin_salida","",""); leave(); } })
   .setOnCancelListener(d->{ a.audit("admin_salida","",""); leave(); })); }
 private final DialogInterface.OnClickListener back=(d,w)->reopen(); private final DialogInterface.OnCancelListener backC=d->reopen();
 private void changePassword(){ LinearLayout b=box(); final EditText cur=secret(b,"Contraseña actual"), p1=secret(b,"Contraseña nueva"), p2=secret(b,"Repítela");
  show(new AlertDialog.Builder(a).setTitle("Cambiar contraseña").setView(b).setOnCancelListener(backC).setNegativeButton("Volver",back)
   .setPositiveButton("Cambiar",(d,w)->{ final String c=take(cur), s1=take(p1), s2=take(p2); a.io.execute(()->{ final String r=a.gate().change(c,s1,s2,System.nanoTime()); if(r.equals("ok")){ persistGate(); a.web.revokeSessions(); } a.audit(r.equals("ok")?"admin_clave_cambiada":"admin_cambio_rechazado","",r.equals("ok")?"":r);
     a.ui.execute(()->{ a.toast(r.equals("ok")?"Contraseña cambiada":why(r)); reopen(); }); }); })); }
 // ---- mode ----
 private void mode(){ final List<Policy.Mode> ms=new ArrayList<>(Arrays.asList(Policy.Mode.ATTENDANCE,Policy.Mode.ACCESS,Policy.Mode.COMBINED)); if(BuildConfig.LAB) ms.add(Policy.Mode.LAB);
  String[] names=new String[ms.size()]; for(int i=0;i<names.length;i++) names[i]=modeName(ms.get(i));
  show(new AlertDialog.Builder(a).setTitle("Modo de funcionamiento").setSingleChoiceItems(names,ms.indexOf(a.mode),(d,w)->{ if(!alive()) return; Policy.Mode old=a.mode, m=ms.get(w); if(m!=old){ a.mode=m; a.prefs.edit().putString("mode",m.name()).apply(); a.showMode(); a.audit("modo","",modeName(old)+" → "+modeName(m)); } d.dismiss(); reopen(); })
   .setOnCancelListener(backC).setNegativeButton("Volver",back)); }
 private static String modeName(Policy.Mode m){ return m==Policy.Mode.ATTENDANCE?"asistencia":m==Policy.Mode.ACCESS?"acceso":m==Policy.Mode.COMBINED?"asistencia + acceso":"laboratorio"; }
 // ---- users ----
 private static String hm(int min){ return String.format(Locale.US,"%02d:%02d",min/60%24,min%60); }
 private static int parse(String s){ String[] p=s.trim().split(":"); if(p.length!=2) return -1; try{ int h=Integer.parseInt(p[0]),m=Integer.parseInt(p[1]); return h<0||h>24||m<0||m>59||(h==24&&m!=0)?-1:h*60+m; }catch(NumberFormatException e){ return -1; } }
 void users(){ final List<User> us=a.users; if(us.isEmpty()){ a.toast("Sin usuarios registrados"); reopen(); return; } String[] items=new String[us.size()];
  for(int i=0;i<items.length;i++){ User u=us.get(i); items[i]=u.name+(u.employeeCode.isEmpty()?"":" ["+u.employeeCode+"]")+"\n"+(u.active?"activo":"INACTIVO")+" · acceso "+(u.access?"sí":"no")+" · PIN "+(u.pinHash!=null?"sí":"no"); }
  show(new AlertDialog.Builder(a).setTitle("Usuarios: "+us.size()).setItems(items,(d,w)->{ if(alive()) edit(us.get(w)); }).setOnCancelListener(backC).setNegativeButton("Volver",back)); }
 private EditText field(LinearLayout box,String hint,String value,int type){ EditText e=new EditText(a); e.setHint(hint); e.setText(value); e.setInputType(type); box.addView(e); return e; }
 private CheckBox check(LinearLayout box,String text,boolean on){ CheckBox c=new CheckBox(a); c.setText(text); c.setChecked(on); box.addView(c); return c; }
 private static String yn(boolean b){ return b?"sí":"no"; }
 private static String days(int mask){ StringBuilder s=new StringBuilder(); for(int i=0;i<7;i++) if((mask>>i&1)==1) s.append(DAYS[i]); return s.length()==0?"ninguno":s.toString(); }
 // What changed, for the audit history. Never the PIN itself.
 static String diff(User o,User n,boolean pinSet,boolean pinRemoved){ return Edits.diff(o,n,pinSet,pinRemoved); }
 private void edit(final User u){ LinearLayout box=box(); ScrollView sv=new ScrollView(a); sv.addView(box);
  final EditText code=field(box,"Código de empleado",u.employeeCode,InputType.TYPE_CLASS_TEXT), dept=field(box,"Departamento",u.department,InputType.TYPE_CLASS_TEXT);
  final CheckBox active=check(box,"Usuario activo",u.active), access=check(box,"Permiso de acceso",u.access);
  final EditText from=field(box,"Acceso desde (HH:MM)",hm(u.startMin),InputType.TYPE_CLASS_DATETIME|InputType.TYPE_DATETIME_VARIATION_TIME), to=field(box,"Acceso hasta (HH:MM, 24:00 = fin del día)",u.endMin==1440?"24:00":hm(u.endMin),InputType.TYPE_CLASS_DATETIME|InputType.TYPE_DATETIME_VARIATION_TIME);
  LinearLayout row=new LinearLayout(a); final CheckBox[] days=new CheckBox[7]; for(int i=0;i<7;i++){ days[i]=new CheckBox(a); days[i].setText(DAYS[i]); days[i].setChecked((u.days>>i&1)==1); row.addView(days[i]); } HorizontalScrollView hs=new HorizontalScrollView(a); hs.addView(row); box.addView(hs);
  final EditText pin=field(box,u.pinHash!=null?"Nuevo PIN (vacío = conservar)":"PIN de 4 a 8 dígitos (obligatorio para acceso)","",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD); final CheckBox noPin=check(box,"Quitar el PIN",false);
  show(new AlertDialog.Builder(a).setTitle(u.name).setView(sv).setOnCancelListener(backC).setNegativeButton("Volver",back).setPositiveButton("Guardar",(d,w)->{ if(!alive()) return;
    int s=parse(from.getText().toString()), e=parse(to.getText().toString()); final String p=take(pin);
    if(s<0||e<0||s>=1440){ a.toast("Horario no válido: no se guardó"); reopen(); return; }
    if(!p.isEmpty()&&!Pin.valid(p)){ a.toast("PIN no válido (4 a 8 dígitos, no repetidos ni consecutivos): no se guardó"); reopen(); return; }
    int mask=0; for(int i=0;i<7;i++) if(days[i].isChecked()) mask|=1<<i; final int fm=mask, fs=s, fe=e; final boolean fa=active.isChecked(), fx=access.isChecked(), rm=noPin.isChecked(); final String fc=code.getText().toString().trim(), fd=dept.getText().toString().trim();
    a.analysis.execute(()->{ try{ User n=u.withProfile(fc,fd).withPolicy(fa,fx,fm,fs,fe); boolean set=false; if(rm) n=n.withPin(null,null); else if(!p.isEmpty()){ byte[] salt=Pin.salt(); n=n.withPin(salt,Pin.hash(p,salt)); set=true; }
       replace(u.id,n); a.audit("usuario_editado",u.id,diff(u,n,set,rm&&u.pinHash!=null)); a.ui.execute(()->{ a.toast("Guardado: "+u.name); reopen(); });
      }catch(Throwable t){ a.lastError="usuarios: "+t.getClass().getSimpleName(); a.ui.execute(()->{ a.toast("No se pudo guardar"); reopen(); }); } }); })
   .setNeutralButton("Eliminar",(d,w)->{ if(!alive()) return; show(new AlertDialog.Builder(a).setTitle("¿Eliminar a "+u.name+"?").setMessage("Se borran sus plantillas biométricas y su PIN. Los eventos ya registrados conservan solo su identificador aleatorio y su código.").setOnCancelListener(backC).setNegativeButton("Volver",back)
     .setPositiveButton("Eliminar",(d2,w2)->{ if(!alive()) return; a.analysis.execute(()->{ try{ replace(u.id,null); a.audit("usuario_eliminado",u.id,""); a.ui.execute(()->{ a.toast("Eliminado: "+u.name); reopen(); }); }catch(Throwable t){ a.ui.execute(()->{ a.toast("No se pudo eliminar"); reopen(); }); } }); })); })); }
 // analysis thread
 void replace(String id,User n){ List<User> nu=new ArrayList<>(); for(User x:a.users){ if(!x.id.equals(id)) nu.add(x); else if(n!=null) nu.add(n); } a.store.save(nu); a.users=nu; }
 // ---- events ----
 void events(){ a.io.execute(()->{ final StringBuilder sb=new StringBuilder(); int count; try{ count=a.db.events().count();
    for(Event e:a.db.events().recent(15)){ User u=a.find(e.userUuid); sb.append(Instant.ofEpochMilli(e.epochMs).atZone(ZoneId.systemDefault()).format(DT)).append("  ").append(kind(e.kind)).append("  ").append(u==null?(e.userUuid.isEmpty()?"—":"(eliminado)"):u.name).append(e.result.equals("ok")?"":"  · "+Main.reasonText(e.result)).append("\n"); }
   }catch(Throwable t){ a.ui.execute(()->{ a.toast("No se pudo leer el registro"); reopen(); }); return; }
   final int c=count; a.ui.execute(()->{ if(!alive()) return; show(new AlertDialog.Builder(a).setTitle("Eventos: "+c).setMessage(sb.length()==0?"Sin eventos.":sb.toString()).setOnCancelListener(backC).setPositiveButton("Volver",back)
    .setNeutralButton("Exportar",(d,w)->{ if(!alive()) return; show(new AlertDialog.Builder(a).setTitle("Exportar eventos").setMessage("Se escriben CSV, JSON y el formato para Odoo fuera del almacenamiento privado de la app, legibles por USB. Contienen códigos de empleado e identificadores, sin nombres ni datos biométricos.").setOnCancelListener(backC).setPositiveButton("Exportar",(d2,w2)->export()).setNegativeButton("Volver",back)); })); }); }); }
 private static String kind(String k){ switch(k){ case "ENTRY": return "ENTRADA"; case "EXIT": return "SALIDA"; case "ACCESS": return "ACCESO"; default: return "RECHAZO"; } }
 private void export(){ a.io.execute(()->{ try{ List<Export.Row> rows=new ArrayList<>(); for(Event e:a.db.events().all()) rows.add(e.row()); File dir=a.getExternalFilesDir("export"); if(dir==null||(!dir.isDirectory()&&!dir.mkdirs())) throw new IOException("sin almacenamiento");
    String stamp=LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")); ZoneId z=ZoneId.systemDefault(); Odoo.Result o=Odoo.map(rows);
    write(new File(dir,"eventos-"+stamp+".csv"),Export.csv(rows,z)); write(new File(dir,"eventos-"+stamp+".json"),Export.json(rows,z)); write(new File(dir,"odoo-asistencia-"+stamp+".json"),Odoo.json(o));
    a.audit("exportacion","",rows.size()+" eventos");
    final String msg=rows.size()+" eventos · "+o.records.size()+" registros Odoo"+(o.orphanExits.isEmpty()?"":" · "+o.orphanExits.size()+" salidas sin entrada")+"\n"+dir.getPath(); a.ui.execute(()->{ a.toast(msg); reopen(); });
   }catch(Throwable t){ a.ui.execute(()->{ a.toast("No se pudo exportar: "+t.getClass().getSimpleName()); reopen(); }); } }); }
 private static void write(File f,String s) throws IOException { try(FileOutputStream o=new FileOutputStream(f)){ o.write(s.getBytes("UTF-8")); o.getFD().sync(); } }
 // ---- audit history ----
 private void auditLog(){ a.io.execute(()->{ final StringBuilder sb=new StringBuilder(); final int bad, n; try{ List<AuditChain.Entry> chain=a.auditDb.chain(); n=chain.size(); bad=AuditChain.verify(chain);
    for(int i=n-1;i>=Math.max(0,n-30);i--){ AuditChain.Entry e=chain.get(i); User u=e.target.isEmpty()?null:a.find(e.target);
     sb.append(Instant.ofEpochMilli(e.epochMs).atZone(ZoneId.systemDefault()).format(DT)).append("  ").append(e.action).append(e.target.isEmpty()?"":"  "+(u==null?e.target.substring(0,Math.min(8,e.target.length())):u.name)).append(e.detail.isEmpty()?"":"\n      "+e.detail).append("\n"); }
   }catch(Throwable t){ a.ui.execute(()->{ a.toast("No se pudo leer la auditoría"); reopen(); }); return; }
   a.ui.execute(()->{ if(!alive()) return; show(new AlertDialog.Builder(a).setTitle("Auditoría: "+n+" entradas").setMessage((bad<0?"Cadena íntegra.":"⚠ CADENA ALTERADA a partir de la entrada "+(bad+1)+".")+"\n\n"+(sb.length()==0?"Sin entradas.":sb.toString())).setOnCancelListener(backC).setPositiveButton("Volver",back)); }); }); }
 // ---- diagnostics ----
 // Any thread.
 String diagText(){ String ev,au; try{ ev=String.valueOf(a.db.events().count()); }catch(Throwable t){ ev="error"; } try{ List<AuditChain.Entry> c=a.auditDb.chain(); au=c.size()+(AuditChain.verify(c)<0?" (cadena íntegra)":" (CADENA ALTERADA)"); }catch(Throwable t){ au="error"; }
  android.content.Intent bat=a.registerReceiver(null,new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)); android.os.PowerManager pm=(android.os.PowerManager)a.getSystemService(android.content.Context.POWER_SERVICE);
  android.app.ActivityManager.MemoryInfo mi=new android.app.ActivityManager.MemoryInfo(); ((android.app.ActivityManager)a.getSystemService(android.content.Context.ACTIVITY_SERVICE)).getMemoryInfo(mi); Runtime rt=Runtime.getRuntime();
  String[] th={"normal","ligero","moderado","severo","crítico","emergencia","apagado"}; int ts=pm.getCurrentThermalStatus(); int plugged=bat==null?-1:bat.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED,-1);
  return "Versión: "+BuildConfig.VERSION_NAME+" ("+(BuildConfig.LAB?"laboratorio":"terminal")+", depuración)\nModo: "+modeName(a.mode)+"\nUsuarios: "+a.users.size()+"\nEventos: "+ev+"\nAuditoría: "+au
   +"\n\nBatería: "+(bat==null?"—":bat.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL,-1)+" % · "+bat.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE,0)/10.0+" °C · "+(plugged>0?"enchufado":"SIN ALIMENTACIÓN"))
   +"\nEstado térmico: "+(ts>=0&&ts<th.length?th[ts]:String.valueOf(ts))+"\nMemoria de la app: "+(rt.totalMemory()-rt.freeMemory())/1048576+" MB Java + "+android.os.Debug.getNativeHeapAllocatedSize()/1048576+" MB nativa\nMemoria libre del equipo: "+mi.availMem/1048576+" MB"+(mi.lowMemory?" (BAJA)":"")
   +"\n\nÚltimo fotograma: "+a.lastMetrics+"\nÚltimo error: "+a.lastError+"\n\nInstalación: "+a.deviceId.substring(0,8)+"…\nQuiosco: "+(KioskRule.state(a.prefs.getBoolean("kiosk",false),Kiosk.owner(a))==KioskRule.State.ON?(Kiosk.locked(a)?"activo y bloqueado":"activo, SIN BLOQUEAR"):Kiosk.owner(a)?"apagado":"no disponible (la app no es propietaria del dispositivo)")+"\nAdministración web: "+(a.web!=null&&a.web.running()?"ACTIVA en el puerto "+Web.PORT:"apagada"); }
 private void diagnostics(){ a.io.execute(()->{ final String msg=diagText(); a.ui.execute(()->{ if(!alive()) return; show(new AlertDialog.Builder(a).setTitle("Diagnóstico").setMessage(msg).setOnCancelListener(backC).setPositiveButton("Volver",back)); }); }); }
 // ---- web panel: off by default, switched on only here, at the device ----
 private void web(){ a.io.execute(()->{ final boolean on=a.web.running(); final List<String> ips=Web.addresses(); final String fp=a.web.fingerprint;
   final StringBuilder m=new StringBuilder(on?"ACTIVA.\n\nAbre en un navegador de la misma red:\n":"Apagada.\n\nAl activarla, la app escucha en la red local (puerto "+Web.PORT+", HTTPS) y cualquiera en esa red puede intentar entrar con la contraseña de administrador. El alta facial y el cambio de contraseña siguen solo en el terminal.\n");
   if(on){ if(ips.isEmpty()) m.append("(sin dirección de red: ¿Wi-Fi apagado?)\n"); for(String ip:ips) m.append("https://").append(ip).append(":").append(Web.PORT).append("\n");
    m.append("\nEl navegador avisará de un certificado no reconocido: es propio de este terminal. Antes de aceptar, comprueba que su huella SHA-256 es:\n\n").append(fp.replaceAll("((?:[0-9A-F]{2}:){8})","$1\n")); }
   a.ui.execute(()->{ if(!alive()) return; show(new AlertDialog.Builder(a).setTitle("Administración web").setMessage(m.toString()).setOnCancelListener(backC).setNegativeButton("Volver",back)
    .setPositiveButton(on?"Desactivar":"Activar",(d,w)->{ if(!alive()) return; a.io.execute(()->{ String err=null; try{ if(on) a.web.stop(); else a.web.start(); a.prefs.edit().putBoolean("web_enabled",!on).commit(); a.audit(on?"web_desactivada":"web_activada","",""); }catch(Throwable t){ err=t.getClass().getSimpleName(); a.lastError="web: "+err; }
      final String e=err; a.ui.execute(()->{ if(e!=null){ a.toast("No se pudo iniciar: "+e); reopen(); } else if(alive()) web(); }); }); })); }); }); }
 // ---- leaving the terminal ----
 void exitApp(){ final boolean kiosk=a.prefs.getBoolean("kiosk",false)&&Kiosk.owner(a);
  show(new AlertDialog.Builder(a).setTitle("¿Salir de la app?").setMessage(kiosk?"Se desactiva el modo quiosco y se vuelve a la pantalla de inicio del teléfono. El terminal deja de registrar hasta que se abra la app otra vez.\n\nPara volver a bloquearlo: abrir la app → ⚙ → Modo quiosco → Activar.":"Se vuelve a la pantalla de inicio del teléfono. El terminal deja de registrar hasta que se abra la app otra vez.")
   .setOnCancelListener(backC).setNegativeButton("Volver",back).setPositiveButton("Salir",(d,w)->{ if(!alive()) return; doExit(); })); }
 void doExit(){ boolean was=a.prefs.getBoolean("kiosk",false); a.prefs.edit().putBoolean("kiosk",false).commit(); a.audit("app_salida","",was?"quiosco desactivado":""); leave();
  try{ Kiosk.exit(a); }catch(Throwable t){ a.lastError="quiosco: "+t.getClass().getSimpleName(); a.toast("No se pudo salir: "+t.getClass().getSimpleName()); } }
 // ---- kiosk ----
 private void kiosk(){ final boolean wanted=a.prefs.getBoolean("kiosk",false), owner=Kiosk.owner(a); KioskRule.State st=KioskRule.state(wanted,owner); String cmd="adb shell dpm set-device-owner "+a.getPackageName()+"/lab.gate.KioskAdmin";
  String msg=st==KioskRule.State.ON?"ACTIVO.\n\nEl terminal ocupa toda la pantalla. Inicio, Recientes, Atrás y la barra de estado no sacan de la app, y vuelve sola tras un reinicio. Solo se sale desde aquí, con la contraseña de administrador."
   :owner?"Apagado.\n\nAl activarlo no se podrá salir de la app sin la contraseña de administrador, y la app pasará a ser la pantalla de inicio del teléfono."
   :"No disponible todavía.\n\nAndroid solo permite un quiosco real a la app «propietaria del dispositivo». Se concede una sola vez por cable, sin cuentas configuradas en el teléfono:\n\n"+cmd+"\n\nSin eso, cualquiera puede salir con los botones del sistema."+(wanted?"\n\n(El quiosco está pedido en los ajustes y se armará en cuanto la app sea propietaria.)":"");
  AlertDialog.Builder b=new AlertDialog.Builder(a).setTitle("Modo quiosco").setMessage(msg).setOnCancelListener(backC).setNegativeButton("Volver",back);
  if(owner){ b.setPositiveButton(wanted?"Desactivar y permitir salir":"Activar",(d,w)->{ if(!alive()) return; a.prefs.edit().putBoolean("kiosk",!wanted).commit(); KioskRule.State r=a.applyKiosk(); a.audit(wanted?"quiosco_desactivado":"quiosco_activado","",""); a.toast(r==KioskRule.State.ON?"Quiosco activo":"Quiosco apagado: ya se puede salir de la app"); reopen(); });
   b.setNeutralButton("Renunciar a propietario",(d,w)->{ if(!alive()) return; show(new AlertDialog.Builder(a).setTitle("¿Renunciar a propietario del dispositivo?").setMessage("El quiosco se apaga y no podrá volver a activarse sin repetir el comando por cable.").setOnCancelListener(backC).setNegativeButton("Volver",back)
     .setPositiveButton("Renunciar",(d2,w2)->{ if(!alive()) return; try{ a.prefs.edit().putBoolean("kiosk",false).commit(); Kiosk.release(a); a.audit("propietario_retirado","",""); a.toast("La app ya no es propietaria del dispositivo"); }catch(Throwable t){ a.lastError="quiosco: "+t.getClass().getSimpleName(); a.toast("No se pudo: "+t.getClass().getSimpleName()); } reopen(); })); }); }
  show(b); }
 // ---- settings ----
 void settings(){ LinearLayout box=box(); ScrollView sv=new ScrollView(a); sv.addView(box);
  final int i0=a.prefs.getInt("interval_s",60); final boolean pin0=a.prefs.getBoolean("require_pin",true), snd0=a.prefs.getBoolean("sound",true), met0=a.prefs.getBoolean("show_metrics",false); final float d0=a.prefs.getFloat("doubt",0.97f);
  final boolean lp0=a.prefs.getBoolean("lab_passive",true), la0=a.prefs.getBoolean("lab_active",true), li0=a.prefs.getBoolean("lab_identity",true);
  TextView t1=new TextView(a); t1.setText("Intervalo mínimo entre marcas de asistencia (segundos)"); box.addView(t1); final EditText interval=field(box,"60",String.valueOf(i0),InputType.TYPE_CLASS_NUMBER);
  final CheckBox pin=check(box,"Exigir PIN en modo acceso (obligatorio durante el piloto)",pin0);
  TextView t2=new TextView(a); t2.setText("Asistencia: pedir un gesto si la vida pasiva queda por debajo de (0 = nunca)"); box.addView(t2); final EditText doubt=field(box,"0.97",String.valueOf(d0),InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
  final CheckBox snd=check(box,"Señales sonoras",snd0);
  final CheckBox met,lp,la,li; if(BuildConfig.LAB){ met=check(box,"Mostrar métricas en pantalla",met0); TextView t3=new TextView(a); t3.setText("\nCapas en modo laboratorio (solo comparación; no afectan a asistencia ni acceso)"); box.addView(t3);
   lp=check(box,"Vida pasiva",lp0); la=check(box,"Gestos",la0); li=check(box,"Identidad",li0); } else { met=lp=la=li=null; }
  show(new AlertDialog.Builder(a).setTitle("Ajustes").setView(sv).setOnCancelListener(backC).setNegativeButton("Volver",back).setPositiveButton("Guardar",(d,w)->{ if(!alive()) return; int s; float dv; try{ s=Integer.parseInt(interval.getText().toString().trim()); dv=Float.parseFloat(doubt.getText().toString().trim().replace(',','.')); }catch(NumberFormatException e){ a.toast("Valores no válidos: no se guardó"); reopen(); return; }
    if(s<10||s>86400||dv<0||dv>1||(dv>0&&dv<Flow.PASSIVE_THR)){ a.toast("Fuera de rango (intervalo 10–86400 s; duda 0 o entre "+Flow.PASSIVE_THR+" y 1): no se guardó"); reopen(); return; }
    List<String> c=new ArrayList<>(); if(s!=i0) c.add("intervalo: "+i0+"→"+s+" s"); if(pin.isChecked()!=pin0) c.add("exigir PIN: "+yn(pin0)+"→"+yn(pin.isChecked())); if(dv!=d0) c.add("duda: "+d0+"→"+dv); if(snd.isChecked()!=snd0) c.add("sonido: "+yn(snd0)+"→"+yn(snd.isChecked()));
    android.content.SharedPreferences.Editor ed=a.prefs.edit().putInt("interval_s",s).putBoolean("require_pin",pin.isChecked()).putFloat("doubt",dv).putBoolean("sound",snd.isChecked());
    if(lp!=null){ ed.putBoolean("show_metrics",met.isChecked()).putBoolean("lab_passive",lp.isChecked()).putBoolean("lab_active",la.isChecked()).putBoolean("lab_identity",li.isChecked()); if(lp.isChecked()!=lp0||la.isChecked()!=la0||li.isChecked()!=li0) c.add("capas de laboratorio: vida "+yn(lp.isChecked())+", gestos "+yn(la.isChecked())+", identidad "+yn(li.isChecked())); }
    ed.apply(); a.applySettings(); if(!c.isEmpty()) a.audit("ajustes","",String.join("; ",c)); a.toast("Ajustes guardados"); reopen(); })); }
}
