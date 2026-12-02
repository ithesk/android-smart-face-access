package lab.active;
import android.content.Context; import android.graphics.*; import android.view.View; import java.util.List;
public final class Overlay extends View {
 private float[] pts=new float[0]; private int iw=1,ih=1; private final Paint dot=new Paint();
 public Overlay(Context c){ super(c); dot.setColor(Color.rgb(0,180,255)); dot.setStyle(Paint.Style.FILL); dot.setAntiAlias(true); }
 public void update(float[] normXY,int w,int h){ pts=normXY; iw=w; ih=h; postInvalidate(); }
 protected void onDraw(Canvas cv){ for(int i=0;i+1<pts.length;i+=2){ float x=getWidth()-pts[i]*getWidth(); cv.drawCircle(x,pts[i+1]*getHeight(),4,dot); } }
}
