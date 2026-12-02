package lab.yunet;
import android.content.Context; import android.graphics.*; import android.view.View;
public final class Overlay extends View {
 private float[] faces=new float[0]; private int imgW=1,imgH=1,count=0; private boolean mirror=true;
 private final Paint box=new Paint(),dot=new Paint();
 public Overlay(Context c){super(c); box.setColor(Color.GREEN);box.setStyle(Paint.Style.STROKE);box.setStrokeWidth(5);box.setAntiAlias(true);
  dot.setColor(Color.rgb(255,90,0));dot.setStyle(Paint.Style.FILL);dot.setAntiAlias(true);}
 public void update(float[] f,int iw,int ih,int n){faces=f;imgW=Math.max(1,iw);imgH=Math.max(1,ih);count=n;postInvalidate();}
 protected void onDraw(Canvas cv){ float sx=getWidth()/(float)imgW, sy=getHeight()/(float)imgH;
  for(int i=0;i+15<=faces.length;i+=15){ float x=faces[i],y=faces[i+1],w=faces[i+2],h=faces[i+3];
   float l=mirror? getWidth()-(x+w)*sx : x*sx, t=y*sy, r=mirror? getWidth()-x*sx : (x+w)*sx, bt=(y+h)*sy;
   cv.drawRect(l,t,r,bt,box);
   for(int k=0;k<5;k++){ float px=faces[i+4+k*2],py=faces[i+5+k*2]; float dx=mirror?getWidth()-px*sx:px*sx; cv.drawCircle(dx,py*sy,7,dot); } }
 }
}
