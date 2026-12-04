package cm.multicommerce.client;
/** Pure viewport math: camera state never changes table/seat coordinates. */
public final class ViewportPolicy {
 private ViewportPolicy(){}
 public static final double WORLD_WIDTH=960.0,WORLD_HEIGHT=720.0,MIN_ZOOM=0.25,MAX_ZOOM=3.0;
 public static double zoom(double z){return Double.isFinite(z)?Math.max(MIN_ZOOM,Math.min(MAX_ZOOM,z)):1.0;}
 public static double fit(double width,double height){if(!Double.isFinite(width)||!Double.isFinite(height)||width<=0||height<=0)return 1;return zoom(Math.min(width/WORLD_WIDTH,height/WORLD_HEIGHT));}
 public static double scroll(double position,double viewport,double world,double scale){if(!Double.isFinite(position)||!Double.isFinite(viewport)||!Double.isFinite(world)||viewport<0||world<0)return 0;return Math.max(0,Math.min(Math.max(0,world*zoom(scale)-viewport),position));}
 public static double center(double fraction,double world,double viewport,double scale){double f=Double.isFinite(fraction)?Math.max(0,Math.min(1,fraction)):0.5;return scroll(f*world*zoom(scale)-viewport/2,viewport,world,scale);}
 // Use dp after system insets. Content panes make their own decision after the rail.
 public static int workbench(double width,double height,double font,double smallest) {
  if(!Double.isFinite(width)||!Double.isFinite(height)||!Double.isFinite(font)||!Double.isFinite(smallest)||smallest<600||width<560||height<420||font<=0||font>=1.8)return 0;
  return width>=900*Math.max(1,font/1.3)&&height>=480?2:1;
 }
 public static boolean tabletForm(int smallestDp) { return smallestDp >= 600; }
 public static int railWidth(double width,double height,double font) {
  if(!Double.isFinite(width)||!Double.isFinite(height)||!Double.isFinite(font)||width<600||height<400||font<=0)return 0;
  if(width>=1100 && width>height && font<1.6)return 208;
  if(font>=1.6 && width<720)return 0;
  return 96;
 }
 public static int metricColumns(double width,double font,int maximum) {
  if(!Double.isFinite(width)||!Double.isFinite(font)||font<=0)return 1;
  double minimum=152*Math.max(1,font);
  return Math.max(1,Math.min(Math.max(1,maximum),(int)Math.floor((width+12)/(minimum+12))));
 }
 public static boolean twoPanels(double width,double height,double font){return Double.isFinite(width)&&Double.isFinite(height)&&Double.isFinite(font)&&width>=900&&height>=480&&font>0&&font<1.5;}
 public static boolean salePanels(double width,double height,double font){return Double.isFinite(width)&&Double.isFinite(height)&&Double.isFinite(font)&&width>=720&&height>=480&&font>0&&font<1.5;}
 public static boolean floorPanels(double width,double height,double font){return twoPanels(width,height,font);}
 public static double viewportHeight(double available){return Double.isFinite(available)?Math.max(180,Math.min(560,available-220)):320;}
}
