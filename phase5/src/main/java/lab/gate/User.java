package lab.gate;
import java.util.List;
// One enrolled person. Templates are biometric data and the PIN is stored only as a salted hash;
// the whole record lives inside the encrypted gallery. Immutable: changes return a copy.
final class User {
 final String id, name, employeeCode, department; final long created; final List<float[]> templates;
 final boolean active, access; final int days, startMin, endMin; final byte[] pinSalt, pinHash;
 User(String id,String name,long created,List<float[]> templates){ this(id,name,created,templates,"","",true,false,0b0011111,8*60,18*60,null,null); } // new users: active, no access permission
 User(String id,String name,long created,List<float[]> t,String code,String dept,boolean active,boolean access,int days,int startMin,int endMin,byte[] pinSalt,byte[] pinHash){
  this.id=id; this.name=name; this.created=created; this.templates=t; this.employeeCode=code; this.department=dept; this.active=active; this.access=access; this.days=days; this.startMin=startMin; this.endMin=endMin; this.pinSalt=pinSalt; this.pinHash=pinHash; }
 User withProfile(String code,String dept){ return new User(id,name,created,templates,code,dept,active,access,days,startMin,endMin,pinSalt,pinHash); }
 User withPolicy(boolean active,boolean access,int days,int startMin,int endMin){ return new User(id,name,created,templates,employeeCode,department,active,access,days,startMin,endMin,pinSalt,pinHash); }
 User withPin(byte[] salt,byte[] hash){ return new User(id,name,created,templates,employeeCode,department,active,access,days,startMin,endMin,salt,hash); }
 Rules.UserPolicy policy(){ return new Rules.UserPolicy(active,access,days,startMin,endMin); }
}
