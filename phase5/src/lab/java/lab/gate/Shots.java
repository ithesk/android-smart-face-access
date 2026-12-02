package lab.gate;
import android.app.Activity; import android.os.Bundle; import android.view.*;
// Lab build only. Shows the terminal screen in one made-up state (intent extra "s") so the design can be reviewed
// and captured without a camera or real data. It never opens the camera and reads nothing from storage.
public final class Shots extends Activity {
 protected void onCreate(Bundle b){ super.onCreate(b); final TerminalUi u=new TerminalUi(this,null); setContentView(u.root); u.mode("Asistencia");
  u.root.setOnApplyWindowInsetsListener((v,ins)->{ android.graphics.Insets s=ins.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()); u.insets(s.top,s.bottom); return ins; });
  WindowInsetsController c=getWindow().getInsetsController(); if(c!=null){ c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); c.hide(WindowInsets.Type.systemBars()); }
  String s=String.valueOf(getIntent().getStringExtra("s"));
  switch(s){ case "busy": u.render(TerminalUi.BUSY,"Parpadea","Paso 1 de 2",null); break; case "ok": u.render(TerminalUi.OK,"ENTRADA registrada","Persona de ejemplo · 08:02",null); break;
   case "bad": u.mode("Acceso · piloto"); u.render(TerminalUi.BAD,"Acceso denegado","Fuera de horario",null); break;
   case "pin": u.mode("Acceso · piloto"); u.render(TerminalUi.BUSY,"Esperando tu PIN",null,null); u.pad.show("Persona de ejemplo","Segundo factor · intentos restantes: 3",false,20000,null); break;
   case "metrics": u.render(TerminalUi.BUSY,"Verificando…",null,"vida 0.998 · sim 0.812 · rostros 1 · 7.4 FPS · ms pasiva 61 detección 18 identidad 44 activa 0"); break;
   case "rest": u.sleep(true); break;
   case "bell": u.site("Oficina central"); u.connection("EN LÍNEA",TerminalUi.GOOD); u.callButton(true); u.render(TerminalUi.IDLE,"Mire a la cámara para marcar.",null,null); break;
   case "ring": u.site("Oficina central"); u.connection("EN LÍNEA",TerminalUi.GOOD); u.ringing("Recepción","14:32:05"); u.rang("14:32:06"); u.ringTick(12,0.4f,18); u.render(TerminalUi.IDLE,"Mire a la cámara para marcar.",null,null); break;
   case "call": u.site("Oficina central"); u.connection("EN LÍNEA",TerminalUi.GOOD); u.inCall("Recepción","Intercomunicador · ext. 200"); for(int i=0;i<44;i++) u.callTick("00:42",(float)Math.abs(Math.sin(i*1.7)*Math.cos(i*0.37)),"RECEPCIÓN ESTÁ HABLANDO"); u.render(TerminalUi.IDLE,"Mire a la cámara para marcar.",null,null); break;
   case "callok": u.site("Oficina central"); u.connection("EN LÍNEA",TerminalUi.GOOD); u.inCall("Recepción","Intercomunicador · ext. 200"); for(int i=0;i<44;i++) u.callTick("01:07",(float)Math.abs(Math.sin(i*0.9)*Math.cos(i*0.21)),""); u.render(TerminalUi.OK,"ENTRADA registrada","Persona de ejemplo · 08:02",null); break;
   default: u.render(TerminalUi.IDLE,"Acércate para marcar asistencia",null,null); }
  u.gear.setOnClickListener(v->finish()); }
}
