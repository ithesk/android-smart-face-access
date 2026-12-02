package lab.gate;
import java.io.*; import java.net.URLDecoder; import java.nio.charset.StandardCharsets; import java.util.*;
// Minimal HTTP/1.1 request parser for the administration panel. Deliberately small and strict:
// GET and POST only, form bodies only, hard size limits, one request per connection.
final class Http {
 static final int MAX_HEADER=8192, MAX_BODY=16384;
 static final class Bad extends IOException { final int status; Bad(int s){ super("HTTP "+s); status=s; } }
 static final class Request { String method, path; final Map<String,String> query=new HashMap<>(), headers=new HashMap<>(), form=new HashMap<>(); String remote="";
  String header(String n){ return headers.get(n.toLowerCase(Locale.ROOT)); }
  String cookie(String n){ String c=header("cookie"); if(c==null) return null; for(String p:c.split(";")){ int i=p.indexOf('='); if(i>0&&p.substring(0,i).trim().equals(n)) return p.substring(i+1).trim(); } return null; } }
 private static void pairs(String s,Map<String,String> out) throws Bad { if(s.isEmpty()) return; for(String p:s.split("&")){ if(p.isEmpty()) continue; int i=p.indexOf('=');
   try{ out.put(URLDecoder.decode(i<0?p:p.substring(0,i),"UTF-8"),i<0?"":URLDecoder.decode(p.substring(i+1),"UTF-8")); }catch(IllegalArgumentException|UnsupportedEncodingException e){ throw new Bad(400); } } }
 static Request parse(InputStream in) throws IOException { ByteArrayOutputStream hb=new ByteArrayOutputStream(); int state=0;
  while(state<4){ int c=in.read(); if(c<0) throw new Bad(400); hb.write(c); if(hb.size()>MAX_HEADER) throw new Bad(431); state=(c=='\r'&&(state==0||state==2))||(c=='\n'&&(state==1||state==3))?state+1:(c=='\r'?1:0); }
  String[] lines=new String(hb.toByteArray(),StandardCharsets.ISO_8859_1).split("\r\n"); if(lines.length==0) throw new Bad(400);
  String[] rl=lines[0].split(" "); if(rl.length!=3||!rl[2].startsWith("HTTP/1.")) throw new Bad(400);
  Request r=new Request(); r.method=rl[0]; if(!r.method.equals("GET")&&!r.method.equals("POST")) throw new Bad(405);
  String target=rl[1]; int q=target.indexOf('?'); r.path=q<0?target:target.substring(0,q); if(!r.path.startsWith("/")||r.path.contains("..")||r.path.contains("\\")||r.path.contains("%")) throw new Bad(400); if(q>=0) pairs(target.substring(q+1),r.query);
  for(int i=1;i<lines.length;i++){ int c=lines[i].indexOf(':'); if(c<=0) throw new Bad(400); String k=lines[i].substring(0,c).trim().toLowerCase(Locale.ROOT); if(r.headers.containsKey(k)&&(k.equals("host")||k.equals("content-length"))) throw new Bad(400); r.headers.put(k,lines[i].substring(c+1).trim()); }
  if(r.header("host")==null||r.header("host").isEmpty()) throw new Bad(400);
  if(r.header("transfer-encoding")!=null) throw new Bad(400);
  if(r.method.equals("POST")){ String cl=r.header("content-length"); if(cl==null) throw new Bad(411); int n; try{ n=Integer.parseInt(cl); }catch(NumberFormatException e){ throw new Bad(400); } if(n<0) throw new Bad(400); if(n>MAX_BODY) throw new Bad(413);
   if(n>0){ String ct=r.header("content-type"); if(ct==null||!ct.toLowerCase(Locale.ROOT).startsWith("application/x-www-form-urlencoded")) throw new Bad(415);
    byte[] body=new byte[n]; int off=0; while(off<n){ int k=in.read(body,off,n-off); if(k<0) throw new Bad(400); off+=k; } pairs(new String(body,StandardCharsets.UTF_8),r.form); } }
  return r; }
}
