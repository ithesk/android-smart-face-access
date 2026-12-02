package lab.gate;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// The terminal's screen, following the design export in .pencil (tokens.css): a light page with a status bar, a head
// that changes with what is going on (clock / ringing / in call), the camera viewfinder, one instruction block and the
// actions. The viewfinder and the instruction block stay on screen in every page, so marking attendance keeps working
// and stays visible during a call. Pure presentation: it never decides anything.
final class TerminalUi {
 static final int IDLE=0, BUSY=1, OK=2, BAD=3, LAB=4;
 // tokens.css, light mode
 static final int BG=0xFFF3F1EC, INK=0xFF0E0E0F, ON_INK=0xFFF6F4EF, MUTE=0xFF6B6963, LINE=0x1F000000, PANEL=0xFFE7E4DD,
   SIGNAL=0xFFC76A00, DANGER=0xFFD92D20, GOOD=0xFF2FD15A;
 private static final int HOME=0, RING=1, CALL=2;

 final FrameLayout root; final View gear; final PinPad pad; final View call;
 Runnable onCancel, onHang, onMute, onVolume;
 private final Context c; private final float d; private final Typeface light, regular, medium, mono;
 private final LinearLayout col, rest, homeP, ringP, callP, ringA, callA;
 private final TextView site, conn, date, tag, title, sub, metrics;
 private final View connDot, tagDot; private final Corners corners;
 private final TextView ringWho, ringWait, ringLeft, ringStep2, ringT1, ringT2; private final View ringBar; private final Icon ringI2;
 private final TextView callTime, callWho, callSub, callNote, muteLabel; private final Levels levels;
 private int state=-1, page=HOME; private String modeLabel=""; private boolean bell;

 int dp(float v){ return Math.round(v*d); }

 TerminalUi(Context c,View camera){
  this.c=c; d=c.getResources().getDisplayMetrics().density;
  light=font("fonts/Geist.ttf",300); regular=font("fonts/Geist.ttf",400); medium=font("fonts/Geist.ttf",500); mono=font("fonts/GeistMono.ttf",500);
  root=new FrameLayout(c); root.setBackgroundColor(BG);
  col=new LinearLayout(c); col.setOrientation(LinearLayout.VERTICAL); root.addView(col,new FrameLayout.LayoutParams(-1,-1));

  // status bar: site on the left, connection and settings on the right
  LinearLayout bar=new LinearLayout(c); bar.setGravity(Gravity.CENTER_VERTICAL); bar.setPadding(dp(22),0,dp(8),0);
  site=label("TERMINAL",MUTE); site.setSingleLine(); site.setEllipsize(TextUtils.TruncateAt.END); bar.addView(site,new LinearLayout.LayoutParams(0,-2,1));
  connDot=dot(GOOD,6); conn=label("",MUTE); LinearLayout.LayoutParams cl=new LinearLayout.LayoutParams(-2,-2); cl.leftMargin=dp(7);
  bar.addView(connDot,new LinearLayout.LayoutParams(dp(6),dp(6))); bar.addView(conn,cl); connDot.setVisibility(View.GONE); conn.setVisibility(View.GONE);
  Gear g=new Gear(c); gear=g; g.setContentDescription("Administración"); bar.addView(g,new LinearLayout.LayoutParams(dp(48),dp(48)));
  col.addView(bar,new LinearLayout.LayoutParams(-1,dp(48))); col.addView(rule(),new LinearLayout.LayoutParams(-1,Math.max(1,dp(0.5f))));

  // head, page 1: clock and date
  FrameLayout head=new FrameLayout(c);
  homeP=page(); homeP.setPadding(dp(22),dp(10),dp(22),0);
  TextClock clock=new TextClock(c); clock.setFormat24Hour("HH:mm"); clock.setFormat12Hour("HH:mm"); clock.setTextSize(104); clock.setTextColor(INK); clock.setTypeface(light);
  clock.setIncludeFontPadding(false); clock.setLetterSpacing(-0.045f); clock.setFontFeatureSettings("tnum");
  date=text(15,INK,regular);
  final DateTimeFormatter df=DateTimeFormatter.ofPattern("EEEE d 'de' MMMM",new Locale("es")); // Spanish regardless of the phone's language
  final Runnable[] tick=new Runnable[1]; tick[0]=()->{ String s=LocalDate.now().format(df); date.setText(Character.toUpperCase(s.charAt(0))+s.substring(1)); date.postDelayed(tick[0],30_000); }; tick[0].run();
  homeP.addView(clock); homeP.addView(date); head.addView(homeP);

  // head, page 2: ringing, with the three steps of the call
  ringP=page(); ringP.setPadding(dp(22),dp(18),dp(22),0);
  ringP.addView(label("TIMBRE",MUTE));
  TextView l1=text(50,INK,regular); l1.setText("Llamando"); l1.setIncludeFontPadding(false); l1.setLetterSpacing(-0.045f); l1.setPadding(0,dp(8),0,0);
  ringWho=text(50,MUTE,regular); ringWho.setIncludeFontPadding(false); ringWho.setLetterSpacing(-0.045f); ringWho.setSingleLine(); ringWho.setEllipsize(TextUtils.TruncateAt.END);
  ringP.addView(l1); ringP.addView(ringWho,new LinearLayout.LayoutParams(-1,-2));
  View gap=new View(c); ringP.addView(gap,new LinearLayout.LayoutParams(1,dp(14)));
  ringT1=label("",MUTE); ringT2=label("",MUTE); ringWait=label("0:00",SIGNAL); ringStep2=text(14,MUTE,regular); ringI2=new Icon(c,Icons.CHECK,MUTE);
  ringP.addView(step(new Icon(c,Icons.CHECK,MUTE),fixed(text(14,MUTE,regular),"Timbre enviado"),ringT1));
  ringP.addView(step(ringI2,ringStep2,ringT2));
  ringP.addView(step(dot(SIGNAL,7),fixed(text(14,INK,regular),"Esperando respuesta"),ringWait));
  head.addView(ringP);

  // head, page 3: in call
  callP=page(); callP.setPadding(dp(22),dp(18),dp(22),0);
  LinearLayout live=new LinearLayout(c); live.setGravity(Gravity.CENTER_VERTICAL); callTime=label("EN LLAMADA · 00:00",SIGNAL);
  LinearLayout.LayoutParams ll=new LinearLayout.LayoutParams(-2,-2); ll.leftMargin=dp(7); live.addView(dot(SIGNAL,7),new LinearLayout.LayoutParams(dp(7),dp(7))); live.addView(callTime,ll);
  callWho=text(64,INK,regular); callWho.setIncludeFontPadding(false); callWho.setLetterSpacing(-0.045f); callWho.setSingleLine(); callWho.setGravity(Gravity.BOTTOM);
  callWho.setAutoSizeTextTypeUniformWithConfiguration(26,64,2,TypedValue.COMPLEX_UNIT_SP);
  callSub=text(13,MUTE,regular); levels=new Levels(c); callNote=label("",MUTE);
  callP.addView(live); callP.addView(callWho,new LinearLayout.LayoutParams(-1,dp(76))); callP.addView(callSub);
  LinearLayout.LayoutParams vl=new LinearLayout.LayoutParams(-1,dp(52)); vl.topMargin=dp(14); vl.bottomMargin=dp(8); callP.addView(levels,vl); callP.addView(callNote);
  head.addView(callP);
  col.addView(head,new LinearLayout.LayoutParams(-1,-2));

  // viewfinder: takes whatever height is left
  FrameLayout visor=new FrameLayout(c); GradientDrawable vb=new GradientDrawable(); vb.setColor(PANEL); vb.setCornerRadius(dp(14)); visor.setBackground(vb); visor.setClipToOutline(true);
  if(camera!=null) visor.addView(camera,new FrameLayout.LayoutParams(-1,-1));
  corners=new Corners(c); visor.addView(corners,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout.LayoutParams wl=new LinearLayout.LayoutParams(-1,0,1); wl.setMargins(dp(22),dp(14),dp(22),0); col.addView(visor,wl);

  // instruction: what the terminal is doing, one sentence, one detail
  LinearLayout instr=new LinearLayout(c); instr.setOrientation(LinearLayout.VERTICAL); instr.setPadding(dp(22),dp(14),dp(22),dp(14));
  LinearLayout tagRow=new LinearLayout(c); tagRow.setGravity(Gravity.CENTER_VERTICAL); tagDot=dot(MUTE,7); tag=label("",MUTE);
  LinearLayout.LayoutParams tl=new LinearLayout.LayoutParams(-2,-2); tl.leftMargin=dp(7); tagRow.addView(tagDot,new LinearLayout.LayoutParams(dp(7),dp(7))); tagRow.addView(tag,tl);
  title=text(21,INK,regular); title.setLetterSpacing(-0.02f); title.setMaxLines(2); title.setEllipsize(TextUtils.TruncateAt.END); title.setPadding(0,dp(6),0,0); title.setMinHeight(dp(36));
  sub=text(14,MUTE,regular); sub.setMaxLines(2); sub.setEllipsize(TextUtils.TruncateAt.END); sub.setPadding(0,dp(2),0,0);
  metrics=text(9,MUTE,mono); metrics.setPadding(0,dp(4),0,0); metrics.setVisibility(View.GONE);
  instr.addView(tagRow); instr.addView(title); instr.addView(sub); instr.addView(metrics); col.addView(instr,new LinearLayout.LayoutParams(-1,-2));

  // actions, page 1: the bell
  FrameLayout actions=new FrameLayout(c); actions.setPadding(dp(22),0,dp(22),dp(22));
  LinearLayout bellB=new LinearLayout(c); bellB.setGravity(Gravity.CENTER_VERTICAL); bellB.setPadding(dp(20),0,dp(9),0); bellB.setBackground(pill(INK,0,18,0x33FFFFFF));
  TextView bt=text(20,ON_INK,medium); bt.setText("Tocar el timbre"); bt.setLetterSpacing(-0.02f); bellB.addView(bt,new LinearLayout.LayoutParams(0,-2,1));
  FrameLayout bc=new FrameLayout(c); GradientDrawable cb=new GradientDrawable(); cb.setShape(GradientDrawable.OVAL); cb.setColor(ON_INK); bc.setBackground(cb);
  bc.addView(new Icon(c,Icons.BELL,INK),new FrameLayout.LayoutParams(dp(24),dp(24),Gravity.CENTER)); bellB.addView(bc,new LinearLayout.LayoutParams(dp(50),dp(50)));
  bellB.setClickable(true); bellB.setContentDescription("Tocar el timbre"); bellB.setVisibility(View.GONE); call=bellB; actions.addView(bellB,new FrameLayout.LayoutParams(-1,dp(68)));

  // actions, page 2: countdown and cancel
  ringA=page();
  FrameLayout track=new FrameLayout(c); track.setBackgroundColor(LINE); ringBar=new View(c); ringBar.setBackgroundColor(SIGNAL); ringBar.setPivotX(0); ringBar.setScaleX(0); track.addView(ringBar,new FrameLayout.LayoutParams(-1,-1));
  ringLeft=label("",MUTE); ringLeft.setPadding(0,dp(8),0,dp(12));
  TextView cancel=button("Cancelar",false); cancel.setOnClickListener(v->{ if(onCancel!=null) onCancel.run(); });
  ringA.addView(track,new LinearLayout.LayoutParams(-1,dp(2))); ringA.addView(ringLeft); ringA.addView(cancel,new LinearLayout.LayoutParams(-1,dp(58))); actions.addView(ringA,new FrameLayout.LayoutParams(-1,-2));

  // actions, page 3: mute, volume, hang up
  callA=page(); LinearLayout opts=new LinearLayout(c);
  LinearLayout muteB=option(Icons.MIC_OFF,"Silenciar"); muteLabel=(TextView)muteB.getChildAt(1); muteB.setOnClickListener(v->{ if(onMute!=null) onMute.run(); });
  LinearLayout volB=option(Icons.VOLUME,"Volumen"); volB.setOnClickListener(v->{ if(onVolume!=null) onVolume.run(); });
  LinearLayout.LayoutParams o2=new LinearLayout.LayoutParams(0,dp(58),1); o2.leftMargin=dp(8); opts.addView(muteB,new LinearLayout.LayoutParams(0,dp(58),1)); opts.addView(volB,o2);
  LinearLayout hang=new LinearLayout(c); hang.setGravity(Gravity.CENTER_VERTICAL); hang.setPadding(dp(20),0,dp(9),0); hang.setBackground(pill(DANGER,0,18,0x33FFFFFF));
  TextView ht=text(20,Color.WHITE,medium); ht.setText("Colgar"); ht.setLetterSpacing(-0.02f); hang.addView(ht,new LinearLayout.LayoutParams(0,-2,1));
  FrameLayout hc=new FrameLayout(c); GradientDrawable hb=new GradientDrawable(); hb.setShape(GradientDrawable.OVAL); hb.setColor(0x33000000); hc.setBackground(hb);
  hc.addView(new Icon(c,Icons.HANG,Color.WHITE),new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER)); hang.addView(hc,new LinearLayout.LayoutParams(dp(46),dp(46)));
  hang.setClickable(true); hang.setContentDescription("Colgar"); hang.setOnClickListener(v->{ if(onHang!=null) onHang.run(); });
  LinearLayout.LayoutParams hl=new LinearLayout.LayoutParams(-1,dp(64)); hl.topMargin=dp(8); callA.addView(opts); callA.addView(hang,hl); actions.addView(callA,new FrameLayout.LayoutParams(-1,-2));
  col.addView(actions,new LinearLayout.LayoutParams(-1,-2));

  // standby: black screen with a dim clock that shifts a little every minute so nothing stays burnt in
  rest=new LinearLayout(c); rest.setOrientation(LinearLayout.VERTICAL); rest.setBackgroundColor(Color.BLACK); rest.setGravity(Gravity.CENTER_HORIZONTAL); rest.setElevation(dp(20)); rest.setVisibility(View.GONE); rest.setClickable(true);
  final TextClock rc=new TextClock(c); rc.setFormat24Hour("HH:mm"); rc.setFormat12Hour("HH:mm"); rc.setTextSize(84); rc.setTextColor(0xFF8C8A86); rc.setTypeface(light); rc.setGravity(Gravity.CENTER); rc.setIncludeFontPadding(false); rc.setLetterSpacing(-0.045f);
  TextView rh=text(15,0xFF5E5C58,regular); rh.setText("Acérquese para comenzar"); rh.setGravity(Gravity.CENTER); rh.setPadding(0,dp(10),0,0);
  rest.addView(rc); rest.addView(rh); root.addView(rest,new FrameLayout.LayoutParams(-1,-1));
  final Runnable[] drift=new Runnable[1]; drift[0]=()->{ if(rest.getVisibility()==View.VISIBLE) driftNow(); rest.postDelayed(drift[0],20_000); }; drift[0].run();
  pad=new PinPad(c,d,regular,medium,mono); pad.setElevation(dp(24)); pad.setVisibility(View.GONE); root.addView(pad,new FrameLayout.LayoutParams(-1,-1));
  show(HOME); render(IDLE,"Iniciando…",null,null);
 }

 // ---- small builders ----
 private Typeface font(String asset,int weight){ try{ return new Typeface.Builder(c.getAssets(),asset).setFontVariationSettings("'wght' "+weight).build(); }catch(RuntimeException e){ return Typeface.DEFAULT; } }
 private TextView text(float sp,int color,Typeface tf){ TextView t=new TextView(c); t.setTextSize(sp); t.setTextColor(color); t.setTypeface(tf); return t; }
 private TextView label(String s,int color){ TextView t=text(11,color,mono); t.setLetterSpacing(0.1f); t.setText(s); return t; } // the small capital tags of the design
 private static TextView fixed(TextView t,String s){ t.setText(s); return t; }
 private View dot(int color,float size){ View v=new View(c); GradientDrawable g=new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(color); v.setBackground(g); v.setMinimumWidth(dp(size)); v.setMinimumHeight(dp(size)); return v; }
 private View rule(){ View v=new View(c); v.setBackgroundColor(LINE); return v; }
 private LinearLayout page(){ LinearLayout l=new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }
 private android.graphics.drawable.Drawable pill(int fill,int stroke,float radius,int ripple){ GradientDrawable g=new GradientDrawable(); g.setColor(fill); g.setCornerRadius(dp(radius)); if(stroke!=0) g.setStroke(Math.max(1,dp(0.75f)),stroke); GradientDrawable mask=new GradientDrawable(); mask.setColor(Color.WHITE); mask.setCornerRadius(dp(radius)); return new RippleDrawable(ColorStateList.valueOf(ripple),g,mask); }
 private TextView button(String s,boolean primary){ TextView t=text(16,primary?ON_INK:INK,primary?medium:regular); t.setText(s); t.setGravity(Gravity.CENTER); t.setBackground(pill(primary?INK:Color.TRANSPARENT,primary?0:LINE,18,primary?0x33FFFFFF:0x22000000)); t.setClickable(true); return t; }
 private LinearLayout option(String[] icon,String s){ LinearLayout l=new LinearLayout(c); l.setGravity(Gravity.CENTER); l.setBackground(pill(Color.TRANSPARENT,LINE,16,0x22000000)); l.setClickable(true); l.setContentDescription(s);
  TextView t=text(14,INK,regular); t.setText(s); LinearLayout.LayoutParams tl=new LinearLayout.LayoutParams(-2,-2); tl.leftMargin=dp(8); l.addView(new Icon(c,icon,INK),new LinearLayout.LayoutParams(dp(18),dp(18))); l.addView(t,tl); return l; }
 private LinearLayout step(View mark,TextView what,TextView when){ LinearLayout row=new LinearLayout(c); row.setOrientation(LinearLayout.VERTICAL); row.addView(rule(),new LinearLayout.LayoutParams(-1,Math.max(1,dp(0.5f))));
  LinearLayout in=new LinearLayout(c); in.setGravity(Gravity.CENTER_VERTICAL); FrameLayout slot=new FrameLayout(c); boolean icon=mark instanceof Icon; slot.addView(mark,new FrameLayout.LayoutParams(dp(icon?16:7),dp(icon?16:7),Gravity.CENTER));
  LinearLayout.LayoutParams wl=new LinearLayout.LayoutParams(0,-2,1); wl.leftMargin=dp(10); in.addView(slot,new LinearLayout.LayoutParams(dp(16),dp(16))); in.addView(what,wl); in.addView(when); row.addView(in,new LinearLayout.LayoutParams(-1,dp(40))); return row; }
 private void driftNow(){ long k=System.currentTimeMillis()/60000; rest.setPadding(dp(((k*37)%60)-30),dp(140+(int)((k*53)%360)),0,0); }
 private void show(int p){ page=p; homeP.setVisibility(p==HOME?View.VISIBLE:View.GONE); ringP.setVisibility(p==RING?View.VISIBLE:View.GONE); callP.setVisibility(p==CALL?View.VISIBLE:View.GONE);
  ringA.setVisibility(p==RING?View.VISIBLE:View.GONE); callA.setVisibility(p==CALL?View.VISIBLE:View.GONE); call.setVisibility(p==HOME&&bell?View.VISIBLE:View.GONE); }

 // ---- what Main and Intercom call. UI thread. ----
 void insets(int topPx,int bottomPx){ col.setPadding(0,topPx,0,bottomPx); pad.setPadding(0,topPx,0,bottomPx); }
 void sleep(boolean on){ if(on) driftNow(); rest.setVisibility(on?View.VISIBLE:View.GONE); }
 void callButton(boolean on){ bell=on; call.setVisibility(page==HOME&&on?View.VISIBLE:View.GONE); }
 void site(String name){ site.setText(name==null||name.trim().isEmpty()?"TERMINAL":name.trim().toUpperCase(new Locale("es"))); }
 void mode(String label){ modeLabel=label.toUpperCase(new Locale("es")); tag(); }
 // Connection to the PBX: null hides it (intercom switched off).
 void connection(String label,int color){ boolean on=label!=null; connDot.setVisibility(on?View.VISIBLE:View.GONE); conn.setVisibility(on?View.VISIBLE:View.GONE); if(on){ conn.setText(label); ((GradientDrawable)connDot.getBackground()).setColor(color); } }

 void render(int st,String t,String s,String m){
  if(st!=state){ state=st; corners.set(st); ((GradientDrawable)tagDot.getBackground()).setColor(st==OK?GOOD:st==BAD?DANGER:st==BUSY||st==LAB?SIGNAL:MUTE); tag.setTextColor(st==BAD?DANGER:st==BUSY||st==LAB?SIGNAL:MUTE); title.setTypeface(st==OK||st==BAD?medium:regular); tag(); }
  if(!TextUtils.equals(title.getText(),t)) title.setText(t);
  boolean hasSub=s!=null&&!s.isEmpty(); if(hasSub&&!TextUtils.equals(sub.getText(),s)) sub.setText(s); sub.setVisibility(hasSub?View.VISIBLE:View.INVISIBLE);
  if(m!=null){ metrics.setText(m); metrics.setVisibility(View.VISIBLE); } else metrics.setVisibility(View.GONE); }
 private void tag(){ String what=state==OK?"ACEPTADO":state==BAD?"NO ACEPTADO":state==BUSY?"VERIFICANDO":state==LAB?"LABORATORIO":"BUSCANDO ROSTRO"; tag.setText(modeLabel.isEmpty()?what:modeLabel+" · "+what); }

 void ringing(String who,String sentAt){ ringWho.setText("a "+who); ringT1.setText(sentAt); ringT2.setText(""); ringStep2.setText("Sonando en "+who); ringStep2.setTextColor(0x806B6963); ringI2.setAlpha(0.25f); ringWait.setText("0:00"); ringBar.setScaleX(0); ringLeft.setText(""); show(RING); }
 void rang(String at){ ringT2.setText(at); ringStep2.setTextColor(MUTE); ringI2.setAlpha(1f); } // the far end confirmed it is ringing
 void ringTick(long waitedS,float fraction,int leftS){ ringWait.setText(waitedS/60+":"+(waitedS%60<10?"0":"")+waitedS%60); ringBar.setScaleX(fraction); ringLeft.setText("SI NADIE RESPONDE EN "+leftS+" S SE CANCELA LA LLAMADA"); }
 void inCall(String who,String detail){ callWho.setText(who); callSub.setText(detail); callNote.setText(""); callTime.setText("EN LLAMADA · 00:00"); muted(false); levels.clear(); show(CALL); }
 void callTick(String timer,float level,String note){ callTime.setText("EN LLAMADA · "+timer); levels.push(level); if(!TextUtils.equals(callNote.getText(),note)) callNote.setText(note); }
 void muted(boolean on){ muteLabel.setText(on?"Activar micro":"Silenciar"); ((View)muteLabel.getParent()).setBackground(pill(on?PANEL:Color.TRANSPARENT,LINE,16,0x22000000)); }
 void home(){ show(HOME); }

 // Four corner brackets over the viewfinder; they close into a full outline on a result.
 static final class Corners extends View { private final Paint line=new Paint(Paint.ANTI_ALIAS_FLAG); private final Path path=new Path(); private final RectF r=new RectF(); private final float d; private int st;
  Corners(Context c){ super(c); d=c.getResources().getDisplayMetrics().density; line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND); }
  void set(int s){ st=s; invalidate(); }
  protected void onDraw(Canvas cv){ float in=10*d, rad=9*d, len=Math.min(22*d,Math.min(getWidth(),getHeight())/5f); r.set(in,in,getWidth()-in,getHeight()-in);
   line.setColor(st==OK?GOOD:st==BAD?DANGER:st==BUSY||st==LAB?SIGNAL:Color.WHITE); line.setStrokeWidth((st==OK||st==BAD?3.5f:2.2f)*d);
   if(st==BUSY){ float ph=(SystemClock.uptimeMillis()%1400)/1400f; line.setAlpha((int)(140+115*Math.abs(Math.sin(ph*Math.PI)))); postInvalidateOnAnimation(); }
   if(st==OK||st==BAD){ cv.drawRoundRect(r,rad,rad,line); return; }
   path.reset(); float[][] k={{r.left,r.top,1,1},{r.right,r.top,-1,1},{r.right,r.bottom,-1,-1},{r.left,r.bottom,1,-1}};
   for(float[] q:k){ path.moveTo(q[0],q[1]+q[3]*len); path.lineTo(q[0],q[1]+q[3]*rad); path.quadTo(q[0],q[1],q[0]+q[2]*rad,q[1]); path.lineTo(q[0]+q[2]*len,q[1]); }
   cv.drawPath(path,line); } }

 // One icon of the design, drawn from its outline.
 static final class Icon extends View { private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); private final Path src; private final float box; private final Matrix m=new Matrix(); private final Path out=new Path();
  Icon(Context c,String[] icon,int color){ super(c); box=Float.parseFloat(icon[0]); Path q; try{ q=androidx.core.graphics.PathParser.createPathFromPathData(icon[1]); }catch(RuntimeException e){ q=new Path(); } src=q; p.setColor(color); p.setStyle(Paint.Style.FILL); }
  protected void onDraw(Canvas cv){ float s=Math.min(getWidth(),getHeight())/box; m.setScale(s,s); src.transform(m,out); cv.drawPath(out,p); } }

 // Voice level of the far end over the last seconds, newest on the right.
 static final class Levels extends View { private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); private final float[] v=new float[44]; private final float d; private final RectF r=new RectF();
  Levels(Context c){ super(c); d=c.getResources().getDisplayMetrics().density; p.setColor(INK); }
  void clear(){ java.util.Arrays.fill(v,0f); invalidate(); }
  void push(float level){ System.arraycopy(v,1,v,0,v.length-1); v[v.length-1]=level; invalidate(); }
  protected void onDraw(Canvas cv){ float w=3*d, gap=(getWidth()-w)/(v.length-1f), h=getHeight(), min=4*d;
   for(int i=0;i<v.length;i++){ float bh=min+(h-min)*v[i], x=i*gap; r.set(x,(h-bh)/2,x+w,(h+bh)/2); cv.drawRoundRect(r,w/2,w/2,p); } } }

 // Settings button: three slider lines. Large touch target, quiet look.
 static final class Gear extends View { private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); private final float d;
  Gear(Context c){ super(c); d=c.getResources().getDisplayMetrics().density; p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(1.6f*d); p.setColor(MUTE); setClickable(true); setFocusable(true); }
  protected void onDraw(Canvas cv){ float c=getWidth()/2f, cy=getHeight()/2f, h=8*d; float[] ys={cy-5.5f*d,cy,cy+5.5f*d}, knobs={c+3*d,c-3*d,c+1*d};
   for(int i=0;i<3;i++){ cv.drawLine(c-h,ys[i],c+h,ys[i],p); Paint.Style s=p.getStyle(); p.setStyle(Paint.Style.FILL); cv.drawCircle(knobs[i],ys[i],2.4f*d,p); p.setStyle(s); }
   setAlpha(isPressed()?0.4f:1f); }
  protected void drawableStateChanged(){ super.drawableStateChanged(); invalidate(); } }

 // Full-screen PIN keypad: the phone's own keyboard never appears, so it also works inside the kiosk.
 static final class PinPad extends FrameLayout { interface Listener { void onPin(String pin); void onCancel(); }
  private final float d; private final TextView hello, msg; private final Dots dots; private final StringBuilder buf=new StringBuilder(); private Listener listener; private final View bar; private ValueAnimator anim;
  private int dp(float v){ return Math.round(v*d); }
  PinPad(Context c,float density,Typeface regular,Typeface medium,Typeface mono){ super(c); d=density; setBackgroundColor(BG); setClickable(true);
   LinearLayout col=new LinearLayout(c); col.setOrientation(LinearLayout.VERTICAL); col.setGravity(Gravity.CENTER_HORIZONTAL); col.setPadding(dp(24),dp(40),dp(24),dp(20));
   hello=new TextView(c); hello.setTextSize(11); hello.setTypeface(mono); hello.setLetterSpacing(0.1f); hello.setTextColor(MUTE); hello.setGravity(Gravity.CENTER);
   TextView t=new TextView(c); t.setText("Introduzca su PIN"); t.setTextSize(28); t.setTextColor(INK); t.setTypeface(regular); t.setLetterSpacing(-0.02f); t.setGravity(Gravity.CENTER); t.setPadding(0,dp(8),0,dp(24));
   dots=new Dots(c,d); msg=new TextView(c); msg.setTextSize(14); msg.setTypeface(regular); msg.setTextColor(MUTE); msg.setGravity(Gravity.CENTER); msg.setPadding(0,dp(16),0,dp(8)); msg.setMinHeight(dp(44));
   col.addView(hello); col.addView(t); col.addView(dots,new LinearLayout.LayoutParams(-1,dp(20))); col.addView(msg);
   GridLayout grid=new GridLayout(c); grid.setColumnCount(3); String[] keys={"1","2","3","4","5","6","7","8","9","⌫","0","OK"};
   for(final String k:keys){ boolean ok=k.equals("OK"), del=k.equals("⌫"); TextView b=new TextView(c); b.setText(k); b.setGravity(Gravity.CENTER); b.setTextColor(ok?ON_INK:INK); b.setTextSize(ok?17:del?22:28); b.setTypeface(ok?medium:regular);
    GradientDrawable bg=new GradientDrawable(); bg.setShape(GradientDrawable.OVAL); bg.setColor(ok?INK:Color.TRANSPARENT); if(!ok&&!del) bg.setStroke(Math.max(1,dp(0.75f)),LINE);
    GradientDrawable mask=new GradientDrawable(); mask.setShape(GradientDrawable.OVAL); mask.setColor(Color.WHITE);
    b.setBackground(new RippleDrawable(ColorStateList.valueOf(ok?0x33FFFFFF:0x22000000),bg,mask)); b.setContentDescription(del?"Borrar":ok?"Aceptar":k);
    GridLayout.LayoutParams lp=new GridLayout.LayoutParams(); lp.width=dp(78); lp.height=dp(78); lp.setMargins(dp(11),dp(8),dp(11),dp(8)); b.setOnClickListener(v->key(k)); grid.addView(b,lp); }
   LinearLayout.LayoutParams gl=new LinearLayout.LayoutParams(-2,-2); gl.topMargin=dp(8); col.addView(grid,gl);
   TextView cancel=new TextView(c); cancel.setText("Cancelar"); cancel.setTextSize(16); cancel.setTypeface(regular); cancel.setTextColor(INK); cancel.setGravity(Gravity.CENTER); cancel.setPadding(dp(24),dp(16),dp(24),dp(16)); cancel.setOnClickListener(v->{ Listener l=listener; hide(); if(l!=null) l.onCancel(); }); col.addView(cancel);
   addView(col,new LayoutParams(-1,-2,Gravity.CENTER));
   bar=new View(c); bar.setBackgroundColor(SIGNAL); bar.setPivotX(0); addView(bar,new LayoutParams(-1,dp(3),Gravity.TOP)); }
  private void key(String k){ if(k.equals("⌫")){ if(buf.length()>0) buf.setLength(buf.length()-1); } else if(k.equals("OK")){ if(buf.length()<4){ msg.setText("El PIN tiene de 4 a 8 dígitos"); return; } String pin=buf.toString(); Listener l=listener; hide(); if(l!=null) l.onPin(pin); return; } else if(buf.length()<8) buf.append(k);
   dots.set(buf.length()); performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); }
  void show(String name,String message,boolean error,long timeoutMs,Listener l){ listener=l; buf.setLength(0); dots.set(0); hello.setText(name==null||name.isEmpty()?"":name.toUpperCase(new Locale("es"))); msg.setText(message); msg.setTextColor(error?DANGER:MUTE); setVisibility(VISIBLE); bringToFront();
   if(anim!=null) anim.cancel(); anim=ValueAnimator.ofFloat(1f,0f); anim.setDuration(timeoutMs); anim.setInterpolator(new android.view.animation.LinearInterpolator()); anim.addUpdateListener(a->bar.setScaleX((float)a.getAnimatedValue())); anim.start(); }
  void hide(){ listener=null; buf.setLength(0); dots.set(0); if(anim!=null) anim.cancel(); setVisibility(GONE); }
  boolean showing(){ return getVisibility()==VISIBLE; } }

 static final class Dots extends View { private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); private final float d; private int n;
  Dots(Context c,float d){ super(c); this.d=d; }
  void set(int k){ n=k; invalidate(); }
  protected void onDraw(Canvas cv){ int slots=Math.max(4,n); float gap=22*d, x=getWidth()/2f-(slots-1)*gap/2f, y=getHeight()/2f;
   for(int i=0;i<slots;i++){ boolean on=i<n; p.setStyle(on?Paint.Style.FILL:Paint.Style.STROKE); p.setStrokeWidth(1.4f*d); p.setColor(on?INK:0x59000000); cv.drawCircle(x+i*gap,y,6*d,p); } } }
}
