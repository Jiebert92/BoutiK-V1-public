import cm.multicommerce.client.ViewportPolicy;
public class ViewportChecks {
 static int n=0;static void check(boolean b){n++;if(!b)throw new AssertionError("viewport check "+n);}
 public static void main(String[] args){
  check(ViewportPolicy.zoom(Double.NaN)==1);check(ViewportPolicy.zoom(Double.POSITIVE_INFINITY)==1);check(ViewportPolicy.zoom(-1)==.25);check(ViewportPolicy.zoom(100)==3);
  check(ViewportPolicy.fit(0,0)==1);check(ViewportPolicy.fit(960,720)==1);check(ViewportPolicy.fit(320,240)==1.0/3);
  for(int w:new int[]{320,360,600,719,720,899,900,1200,1600})for(int h:new int[]{320,479,480,600,900})for(double f:new double[]{1,1.3,1.49,1.5,2,Double.NaN}){
   check(ViewportPolicy.twoPanels(w,h,f)==(w>=900&&h>=480&&f<1.5));check(ViewportPolicy.salePanels(w,h,f)==(w>=720&&h>=480&&f<1.5));check(ViewportPolicy.floorPanels(w,h,f)==ViewportPolicy.twoPanels(w,h,f));
  }
  for(int i=-100;i<=1100;i++)for(double z:new double[]{.25,.5,1,1.25,2,3}){
   double v=ViewportPolicy.center(i/1000.0,960,320,z);check(Double.isFinite(v));check(v>=0);check(v<=Math.max(0,960*z-320));
   double p=ViewportPolicy.scroll(i,320,960,z);check(p>=0&&p<=Math.max(0,960*z-320));
  }
  check(ViewportPolicy.center(Double.NaN,960,320,1)==320);check(ViewportPolicy.scroll(Double.NaN,320,960,1)==0);
  check(ViewportPolicy.viewportHeight(320)==180);check(ViewportPolicy.viewportHeight(900)==560);check(ViewportPolicy.viewportHeight(Double.NaN)==320);
  System.out.println("PASS "+n+" production viewport assertions");
 }
}
