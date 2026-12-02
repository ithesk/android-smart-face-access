package lab.gate;
import java.io.*; import java.security.MessageDigest; import java.util.List;
// Tamper-evident audit history: every entry commits to the previous one, so an edited, deleted or
// reordered entry breaks the chain. It detects alteration; on a rooted device it cannot prevent
// someone from rewriting the whole chain.
final class AuditChain {
 static final String GENESIS="0000000000000000000000000000000000000000000000000000000000000000";
 static final class Entry { final long epochMs; final String action, target, detail, prevHash, hash;
  Entry(long epochMs,String action,String target,String detail,String prevHash,String hash){ this.epochMs=epochMs; this.action=action; this.target=target; this.detail=detail; this.prevHash=prevHash; this.hash=hash; } }
 static String digest(String prev,long epochMs,String action,String target,String detail){ try{ ByteArrayOutputStream bo=new ByteArrayOutputStream(); DataOutputStream d=new DataOutputStream(bo);
   d.writeUTF(prev); d.writeLong(epochMs); d.writeUTF(action); d.writeUTF(target); d.writeUTF(detail); // length-prefixed: field boundaries cannot be shifted
   StringBuilder s=new StringBuilder(); for(byte b:MessageDigest.getInstance("SHA-256").digest(bo.toByteArray())) s.append(String.format("%02x",b)); return s.toString(); }catch(Exception e){ throw new IllegalStateException(e); } }
 static Entry next(String prev,long epochMs,String action,String target,String detail){ return new Entry(epochMs,action,target,detail,prev,digest(prev,epochMs,action,target,detail)); }
 // Index of the first entry that does not follow from its predecessor, or -1 when the chain is intact.
 static int verify(List<Entry> log){ String prev=GENESIS; for(int i=0;i<log.size();i++){ Entry e=log.get(i); if(!prev.equals(e.prevHash)||!digest(e.prevHash,e.epochMs,e.action,e.target,e.detail).equals(e.hash)) return i; prev=e.hash; } return -1; }
}
