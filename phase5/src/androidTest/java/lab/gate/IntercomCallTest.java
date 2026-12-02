package lab.gate;
import static org.junit.Assert.*; import static org.junit.Assume.*;
import androidx.test.core.app.ActivityScenario; import androidx.test.ext.junit.runners.AndroidJUnit4; import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test; import org.junit.runner.RunWith;
// Places a real call through the app's intercom to a test PBX on the lab network (scripts/test-pbx), which answers,
// keys a door code and echoes the media back. Run only on request: -e pbx <ip> -e pbxpw <password>.
// It saves and then restores the intercom settings; the simulated door request stays in the event and audit logs.
@RunWith(AndroidJUnit4.class) public class IntercomCallTest {
 interface Check { boolean ok(Main a); }
 static boolean await(ActivityScenario<Main> sc,long ms,Check c) throws Exception { long end=System.currentTimeMillis()+ms; final boolean[] r=new boolean[1]; while(System.currentTimeMillis()<end){ sc.onActivity(a->r[0]=c.ok(a)); if(r[0]) return true; Thread.sleep(400); } return false; }
 int doors(Main a){ int n=0; for(Event e:a.db.events().all()) if("DOOR".equals(e.kind)) n++; return n; }
 @Test public void callAndDoorCode() throws Exception { android.os.Bundle args=InstrumentationRegistry.getArguments(); final String pbx=args.getString("pbx"), pw=args.getString("pbxpw"); assumeNotNull(pbx,pw);
  try(ActivityScenario<Main> sc=ActivityScenario.launch(Main.class)){ final Edits.Sip[] old=new Edits.Sip[1]; final int[] before=new int[1]; final String[] log=new String[6];
   sc.onActivity(a->{ old[0]=Intercom.load(a); Edits.Sip s=new Edits.Sip(); s.on=true; s.server=pbx; s.port=5060; s.transport="UDP"; s.user="700"; s.password=pw; s.target="200"; s.doorCode="2580"; s.maxS=30; Intercom.save(a,s); a.intercom.apply(); });
   try{ assertTrue("registro en la centralita",await(sc,20000,a->"registrado".equals(a.intercom.state))); sc.onActivity(a->log[0]=a.intercom.state);
    Thread.sleep(500); final Thread bg=new Thread(()->before[0]=-1); sc.onActivity(a->{ a.io.execute(()->before[0]=doors(a)); }); Thread.sleep(800);
    // right code on extension 200
    sc.onActivity(a->{ assertTrue("botón Llamar visible",a.tui.call.getVisibility()==android.view.View.VISIBLE); a.tui.call.performClick(); });
    assertTrue("llamada en curso",await(sc,8000,a->a.intercom.inCall())); final int[] after=new int[1];
    boolean opened=false; long end=System.currentTimeMillis()+15000; while(System.currentTimeMillis()<end&&!opened){ sc.onActivity(a->a.io.execute(()->after[0]=doors(a))); Thread.sleep(700); opened=after[0]==before[0]+1; }
    assertTrue("el código correcto registra la puerta simulada",opened);
    assertTrue("la llamada termina (la centralita cuelga a los 12 s)",await(sc,25000,a->!a.intercom.inCall()));
    // wrong code on extension 201
    sc.onActivity(a->{ Edits.Sip s=Intercom.load(a); s.target="201"; Intercom.save(a,s); a.intercom.apply(); }); assertTrue(await(sc,20000,a->"registrado".equals(a.intercom.state)));
    sc.onActivity(a->a.tui.call.performClick()); assertTrue(await(sc,8000,a->a.intercom.inCall())); assertTrue(await(sc,25000,a->!a.intercom.inCall()));
    sc.onActivity(a->a.io.execute(()->after[0]=doors(a))); Thread.sleep(1000); assertEquals("un código incorrecto no registra nada",before[0]+1,after[0]);
    assertTrue("la cámara vuelve al reconocimiento",await(sc,8000,a->!a.intercom.inCall()));
   } finally { sc.onActivity(a->{ Intercom.save(a,old[0]); a.intercom.apply(); }); } } }
}
