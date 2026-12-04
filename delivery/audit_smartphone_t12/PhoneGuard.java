import cm.multicommerce.client.ViewportPolicy;
public class PhoneGuard {
 public static void main(String[] args) {
  verify(390,800,390,false); verify(850,430,430,false);
  verify(1280,800,599,false); verify(1280,800,600,true);
  verify(800,1200,800,true); verify(550,800,800,false);
 }
 static void verify(int w,int h,int s,boolean expected) {
  int use=ViewportPolicy.tabletForm(s)?ViewportPolicy.railWidth(w,h,1):0;
  if ((use>0)!=expected) throw new AssertionError(w+"/"+s+": "+use);
 }
}