package com.mv.engine;
import android.content.res.AssetManager;
import org.json.*;
import java.io.*;
import java.util.*;
// Java bridge with original JNI field and class signatures. No Bitmap API exposed.
class FaceBox { final int left,top,right,bottom; FaceBox(int l,int t,int r,int b,float confidence){left=l;top=t;right=r;bottom=b;} }
class ModelConfig {String name;int width,height;float scale,shift_x,shift_y;boolean org_resize;}
class FaceDetector {long nativeHandler;native long allocate();native void deallocate();native int nativeLoadModel(AssetManager assets);native List<FaceBox> nativeDetectYuv(byte[] y,int w,int h,int orientation);}
class Live {long nativeHandler;native long allocate();native void deallocate();native int nativeLoadModel(AssetManager assets,List<ModelConfig> configs);native float nativeDetectYuv(byte[] y,int w,int h,int orientation,int l,int t,int r,int b);}
public final class Engine implements AutoCloseable {
 static {System.loadLibrary("engine");}
 private final FaceDetector fd=new FaceDetector();private final Live pad=new Live();
 public Engine(AssetManager am) throws Exception {fd.allocate();pad.allocate();try(BufferedReader r=new BufferedReader(new InputStreamReader(am.open("live/config.json"),"UTF-8"))){JSONArray a=new JSONArray(r.readLine());List<ModelConfig> cfg=new ArrayList<>();for(int i=0;i<a.length();i++){JSONObject j=a.getJSONObject(i);ModelConfig c=new ModelConfig();c.name=j.getString("name");c.width=j.getInt("width");c.height=j.getInt("height");c.scale=(float)j.getDouble("scale");c.shift_x=(float)j.getDouble("shift_x");c.shift_y=(float)j.getDouble("shift_y");c.org_resize=j.getBoolean("org_resize");cfg.add(c);}if(cfg.size()!=2||fd.nativeLoadModel(am)!=0||pad.nativeLoadModel(am,cfg)!=0)throw new IOException("modelos");}catch(Exception e){close();throw e;}}
 public double[] analyze(byte[] data,int w,int h,int o){if(data.length!=w*h*3/2)throw new IllegalArgumentException("NV21");List<FaceBox> b=fd.nativeDetectYuv(data,w,h,o);long sum=0,n=0;for(int i=0;i<w*h;i+=31){sum+=data[i]&255;n++;}int y=(int)(sum/n);double score=Double.NaN;if(b.size()==1&&y>=35&&y<=225){FaceBox f=b.get(0);if(f.right-f.left>=12&&f.bottom-f.top>=12)score=pad.nativeDetectYuv(data,w,h,o,f.left,f.top,f.right,f.bottom);}return new double[]{b.size(),y,score};}
 public void close(){if(fd.nativeHandler!=0)fd.deallocate();if(pad.nativeHandler!=0)pad.deallocate();}
}
