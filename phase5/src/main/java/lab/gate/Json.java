package lab.gate;
import java.util.*;
// Minimal JSON writer. Strings are escaped, including < > & so a value can never close a script context.
final class Json {
 static final class Raw { final String s; Raw(String s){ this.s=s; } }
 static String str(String s){ StringBuilder b=new StringBuilder("\""); for(char c:s.toCharArray()){ if(c=='"'||c=='\\') b.append('\\').append(c); else if(c<0x20||c=='<'||c=='>'||c=='&'||c==0x2028||c==0x2029) b.append(String.format("\\u%04x",(int)c)); else b.append(c); } return b.append('"').toString(); }
 static String val(Object v){ if(v==null) return "null"; if(v instanceof Raw) return ((Raw)v).s; if(v instanceof Boolean) return v.toString(); if(v instanceof Double||v instanceof Float){ double d=((Number)v).doubleValue(); return Double.isNaN(d)||Double.isInfinite(d)?"null":String.valueOf(d); } if(v instanceof Number) return v.toString(); return str(v.toString()); }
 static String obj(Object... kv){ StringBuilder b=new StringBuilder("{"); for(int i=0;i<kv.length;i+=2){ if(i>0) b.append(','); b.append(str((String)kv[i])).append(':').append(val(kv[i+1])); } return b.append('}').toString(); }
 static Raw arr(List<String> items){ return new Raw("["+String.join(",",items)+"]"); }
}
