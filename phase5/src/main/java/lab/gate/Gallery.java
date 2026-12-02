package lab.gate;
import java.io.*; import java.util.*;
// Binary form of the user list (the plaintext that Store encrypts). Version 1 had only id, name, date and
// templates; it is still readable. Anything unreadable is an error, never an empty gallery.
final class Gallery {
 private static final int MAGIC=-2, VERSION=2;
 private static void bytes(DataOutputStream d,byte[] b) throws IOException { if(b==null) d.writeInt(-1); else { d.writeInt(b.length); d.write(b); } }
 private static byte[] bytes(DataInputStream d) throws IOException { int n=d.readInt(); if(n<0) return null; if(n>1024) throw new IOException("campo"); byte[] b=new byte[n]; d.readFully(b); return b; }
 static byte[] encode(List<User> g){ ByteArrayOutputStream bo=new ByteArrayOutputStream(); DataOutputStream d=new DataOutputStream(bo);
  try{ d.writeInt(MAGIC); d.writeInt(VERSION); d.writeInt(g.size());
   for(User u:g){ d.writeUTF(u.id); d.writeUTF(u.name); d.writeLong(u.created); d.writeInt(u.templates.size()); for(float[] t:u.templates){ d.writeInt(t.length); for(float f:t) d.writeFloat(f); }
    d.writeUTF(u.employeeCode); d.writeUTF(u.department); d.writeBoolean(u.active); d.writeBoolean(u.access); d.writeInt(u.days); d.writeInt(u.startMin); d.writeInt(u.endMin); bytes(d,u.pinSalt); bytes(d,u.pinHash); }
  }catch(IOException e){ throw new IllegalStateException(e); } return bo.toByteArray(); }
 static List<User> decode(byte[] raw){ try{ DataInputStream d=new DataInputStream(new ByteArrayInputStream(raw)); int first=d.readInt(), version=1, n=first;
   if(first==MAGIC){ version=d.readInt(); if(version!=VERSION) throw new IOException("versión "+version); n=d.readInt(); }
   if(n<0||n>100000) throw new IOException("recuento"); List<User> g=new ArrayList<>();
   for(int i=0;i<n;i++){ String id=d.readUTF(), name=d.readUTF(); long created=d.readLong(); int tn=d.readInt(); if(tn<0||tn>1000) throw new IOException("plantillas"); List<float[]> ts=new ArrayList<>();
    for(int k=0;k<tn;k++){ int len=d.readInt(); if(len<0||len>4096) throw new IOException("plantilla"); float[] f=new float[len]; for(int x=0;x<len;x++) f[x]=d.readFloat(); ts.add(f); }
    if(version==1) g.add(new User(id,name,created,ts));
    else g.add(new User(id,name,created,ts,d.readUTF(),d.readUTF(),d.readBoolean(),d.readBoolean(),d.readInt(),d.readInt(),d.readInt(),bytes(d),bytes(d))); }
   if(d.available()!=0) throw new IOException("sobran datos"); return g;
  }catch(IOException e){ throw new IllegalStateException("galería ilegible",e); } }
 static Map<String,List<float[]>> templates(List<User> users){ Map<String,List<float[]>> m=new LinkedHashMap<>(); for(User u:users) m.put(u.id,u.templates); return m; }
}
