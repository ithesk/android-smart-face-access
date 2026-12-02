package lab.yunet;
import java.util.Arrays;
public class GeometryTest {
 public static void main(String[] args) throws Exception {
  Class<?> g; try {g=Class.forName("lab.yunet.Geometry");} catch(ClassNotFoundException e){throw new AssertionError("missing clipped crop geometry");}
  java.lang.reflect.Method clip=g.getDeclaredMethod("clip",float[].class,int.class,int.class);
  if(!Arrays.equals((int[])clip.invoke(null,new float[]{-2,4,8,50},20,10),new int[]{0,4,6,10}))throw new AssertionError("bad edge clip");
  if(clip.invoke(null,new float[]{25,4,2,2},20,10)!=null)throw new AssertionError("outside crop");
  System.out.println("PASS clipped and empty crop");
 }}