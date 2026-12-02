package lab.gate;
import java.io.*; import java.util.*;
public class GalleryTest {
 static void ok(boolean c,String m){ if(!c) throw new AssertionError(m); }
 public static void main(String[] a) throws Exception {
  // a gallery written by version 1 (id, name, created, templates) still opens, with safe defaults
  ByteArrayOutputStream bo=new ByteArrayOutputStream(); DataOutputStream d=new DataOutputStream(bo);
  d.writeInt(1); d.writeUTF("id-1"); d.writeUTF("Ana"); d.writeLong(123L); d.writeInt(2); for(int k=0;k<2;k++){ d.writeInt(3); d.writeFloat(1f+k); d.writeFloat(2f); d.writeFloat(3f); }
  List<User> v1=Gallery.decode(bo.toByteArray()); ok(v1.size()==1,"v1 count"); User u=v1.get(0);
  ok(u.id.equals("id-1")&&u.name.equals("Ana")&&u.created==123L&&u.templates.size()==2&&u.templates.get(1)[0]==2f,"v1 fields");
  ok(u.active&&!u.access&&u.pinHash==null&&u.pinSalt==null&&u.employeeCode.isEmpty(),"v1 defaults: active, NO access permission, no PIN");
  // version 2 round trip keeps every field
  User full=u.withProfile("E-07","Almacén").withPolicy(false,true,0b1000001,22*60,6*60).withPin(new byte[]{1,2,3},new byte[]{9,8});
  List<User> back=Gallery.decode(Gallery.encode(Arrays.asList(full,u))); User f=back.get(0);
  ok(back.size()==2&&f.id.equals("id-1")&&f.employeeCode.equals("E-07")&&f.department.equals("Almacén")&&!f.active&&f.access&&f.days==0b1000001&&f.startMin==1320&&f.endMin==360,"v2 policy");
  ok(Arrays.equals(f.pinSalt,new byte[]{1,2,3})&&Arrays.equals(f.pinHash,new byte[]{9,8})&&f.templates.size()==2&&f.created==123L,"v2 pin and templates");
  ok(back.get(1).pinHash==null&&back.get(1).active,"v2 without pin");
  ok(full.policy().access&&!full.policy().active&&u.withPin(null,null).pinHash==null,"policy view");
  ok(Gallery.decode(Gallery.encode(new ArrayList<>())).isEmpty(),"empty");
  // garbage is an error, never a silently empty gallery
  try{ Gallery.decode(new byte[]{0,0,0,5,1}); ok(false,"corrupt must throw"); }catch(RuntimeException expected){}
  try{ ByteArrayOutputStream x=new ByteArrayOutputStream(); DataOutputStream dx=new DataOutputStream(x); dx.writeInt(-2); dx.writeInt(99); dx.writeInt(0); Gallery.decode(x.toByteArray()); ok(false,"unknown version must throw"); }catch(RuntimeException expected){}
  System.out.println("PASS gallery");
 }}
