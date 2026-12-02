package lab.gate;
import java.util.*;
// Validation of administrative changes arriving as text fields (web panel). Pure, so the rules are tested once.
final class Edits {
 static final String DAYS="LMXJVSD"; static final int MAX_TEXT=64;
 static final class UserEdit { final User user; final String detail, error; UserEdit(User u,String d,String e){ user=u; detail=d; error=e; } }
 static String hm(int min){ return min==1440?"24:00":String.format(Locale.US,"%02d:%02d",min/60%24,min%60); }
 static int parseTime(String s){ if(s==null) return -1; String[] p=s.trim().split(":"); if(p.length!=2) return -1; try{ int h=Integer.parseInt(p[0]),m=Integer.parseInt(p[1]); return h<0||h>24||m<0||m>59||(h==24&&m!=0)?-1:h*60+m; }catch(NumberFormatException e){ return -1; } }
 static String days(int mask){ StringBuilder s=new StringBuilder(); for(int i=0;i<7;i++) if((mask>>i&1)==1) s.append(DAYS.charAt(i)); return s.length()==0?"ninguno":s.toString(); }
 private static String yn(boolean b){ return b?"sí":"no"; }
 // What changed, for the audit history. Never the PIN itself.
 static String diff(User o,User n,boolean pinSet,boolean pinRemoved){ List<String> c=new ArrayList<>();
  if(!o.employeeCode.equals(n.employeeCode)) c.add("código"); if(!o.department.equals(n.department)) c.add("departamento");
  if(o.active!=n.active) c.add("activo: "+yn(o.active)+"→"+yn(n.active)); if(o.access!=n.access) c.add("acceso: "+yn(o.access)+"→"+yn(n.access));
  if(o.days!=n.days) c.add("días: "+days(o.days)+"→"+days(n.days)); if(o.startMin!=n.startMin||o.endMin!=n.endMin) c.add("horario: "+hm(o.startMin)+"-"+hm(o.endMin)+"→"+hm(n.startMin)+"-"+hm(n.endMin));
  if(pinRemoved) c.add("PIN quitado"); else if(pinSet) c.add(o.pinHash==null?"PIN creado":"PIN cambiado"); return c.isEmpty()?"sin cambios":String.join("; ",c); }
 private static String text(Map<String,String> f,String k){ String v=f.get(k); return v==null?"":v.trim(); }
 static UserEdit user(User u,Map<String,String> f){ String code=text(f,"code"), dept=text(f,"dept"); if(code.length()>MAX_TEXT||dept.length()>MAX_TEXT) return new UserEdit(null,null,"texto_demasiado_largo");
  int s=parseTime(f.get("from")), e=parseTime(f.get("to")); if(s<0||e<0||s>=1440) return new UserEdit(null,null,"horario_no_valido");
  int mask=0; for(char c:text(f,"days").toUpperCase(Locale.ROOT).toCharArray()){ int i=DAYS.indexOf(c); if(i<0||(mask>>i&1)==1) return new UserEdit(null,null,"dias_no_validos"); mask|=1<<i; }
  String pin=f.get("pin"); if(pin==null) pin=""; boolean rm=f.containsKey("remove_pin"); if(!pin.isEmpty()&&!Pin.valid(pin)) return new UserEdit(null,null,"pin_no_valido");
  User n=u.withProfile(code,dept).withPolicy(f.containsKey("active"),f.containsKey("access"),mask,s,e); boolean set=false;
  if(rm) n=n.withPin(null,null); else if(!pin.isEmpty()){ byte[] salt=Pin.salt(); n=n.withPin(salt,Pin.hash(pin,salt)); set=true; }
  return new UserEdit(n,diff(u,n,set,rm&&u.pinHash!=null),null); }
 static final class Settings { int intervalS; float doubt; boolean requirePin, sound, showMetrics, labPassive, labActive, labIdentity; String error; }
 static Settings settings(Map<String,String> f){ Settings s=new Settings(); try{ s.intervalS=Integer.parseInt(text(f,"interval_s")); s.doubt=Float.parseFloat(text(f,"doubt").replace(',','.')); }catch(NumberFormatException e){ s.error="valores_no_validos"; return s; }
  if(s.intervalS<10||s.intervalS>86400||Float.isNaN(s.doubt)||s.doubt<0||s.doubt>1||(s.doubt>0&&s.doubt<Flow.PASSIVE_THR)){ s.error="fuera_de_rango"; return s; }
  s.requirePin=f.containsKey("require_pin"); s.sound=f.containsKey("sound"); s.showMetrics=f.containsKey("show_metrics"); s.labPassive=f.containsKey("lab_passive"); s.labActive=f.containsKey("lab_active"); s.labIdentity=f.containsKey("lab_identity"); return s; }
 static final class Power { int standbyS, dim, bright, low, high, maxTemp; boolean chargeOn; String error; }
 // standby_s: 0 = never, else 10..3600. dim: standby brightness 1..100 %. bright: 0 = system, else 10..100 %.
 static Power power(Map<String,String> f){ Power p=new Power(); try{ p.standbyS=Integer.parseInt(text(f,"standby_s")); p.dim=Integer.parseInt(text(f,"dim")); p.bright=Integer.parseInt(text(f,"bright")); p.low=Integer.parseInt(text(f,"charge_low")); p.high=Integer.parseInt(text(f,"charge_high")); p.maxTemp=Integer.parseInt(text(f,"charge_temp")); }catch(NumberFormatException x){ p.error="valores_no_validos"; return p; }
  p.chargeOn=f.containsKey("charge_on");
  if((p.standbyS!=0&&(p.standbyS<10||p.standbyS>3600))||p.dim<1||p.dim>100||(p.bright!=0&&(p.bright<10||p.bright>100))||p.low<20||p.low>90||p.high<p.low+3||p.high>100||p.maxTemp<35||p.maxTemp>50) p.error="fuera_de_rango_energia";
  return p; }
 static final class Sip { boolean on; String server="", transport="UDP", user="", password="", target="", doorCode="", error; int port=5060, maxS=120; }
 // Intercom account on the PBX. An empty password means "keep the stored one"; an empty door code disables opening.
 static Sip sip(Map<String,String> f){ Sip s=new Sip(); s.on=f.containsKey("sip_on"); s.server=text(f,"server"); s.user=text(f,"user"); s.target=text(f,"target"); s.doorCode=text(f,"door_code"); s.password=f.get("password")==null?"":f.get("password"); s.transport=text(f,"transport").toUpperCase(Locale.ROOT); if(s.transport.isEmpty()) s.transport="UDP";
  try{ s.port=Integer.parseInt(text(f,"port").isEmpty()?"5060":text(f,"port")); s.maxS=Integer.parseInt(text(f,"max_s").isEmpty()?"120":text(f,"max_s")); }catch(NumberFormatException x){ s.error="valores_no_validos"; return s; }
  boolean shape=s.port>=1&&s.port<=65535&&s.maxS>=15&&s.maxS<=600&&(s.transport.equals("UDP")||s.transport.equals("TCP")||s.transport.equals("TLS"))&&s.password.length()<=64&&s.doorCode.matches("\\d{0,8}")
   &&(s.server.isEmpty()||s.server.matches("[A-Za-z0-9]([A-Za-z0-9.-]{0,62}[A-Za-z0-9])?"))&&(s.user.isEmpty()||s.user.matches("[A-Za-z0-9_.-]{1,32}"))&&(s.target.isEmpty()||s.target.matches("[0-9*#+]{1,32}"));
  if(!shape||(s.on&&(s.server.isEmpty()||s.user.isEmpty()||s.target.isEmpty()))) s.error="sip_no_valido"; return s; }
}
