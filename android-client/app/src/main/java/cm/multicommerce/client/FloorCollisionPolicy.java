package cm.multicommerce.client;

import java.util.List;

/** Swept furniture envelope: reserves the rotation and chairs, independent of zoom. */
public final class FloorCollisionPolicy {
    private FloorCollisionPolicy() {}
    public static final class Box {
        private final double x,y,side;
        private Box(double x,double y,double side){this.x=x;this.y=y;this.side=side;}
        public double overlapArea(Box b){
            double dx=Math.min(x+side,b.x+b.side)-Math.max(x,b.x);
            double dy=Math.min(y+side,b.y+b.side)-Math.max(y,b.y);
            return dx>0.00001 && dy>0.00001 ? dx*dy : 0;
        }
        public boolean samePosition(Box b){return x==b.x && y==b.y && side==b.side;}
    }
    public static Box box(double fx,double fy,double side){
        if(!Double.isFinite(side)||side<=0||side>Math.min(ViewportPolicy.WORLD_WIDTH,ViewportPolicy.WORLD_HEIGHT))throw new IllegalArgumentException("FLOOR_PLAN_FULL");
        return new Box(clamp(fx)*(ViewportPolicy.WORLD_WIDTH-side),clamp(fy)*(ViewportPolicy.WORLD_HEIGHT-side),side);
    }
    private static double clamp(double f){return Double.isFinite(f)?Math.max(0,Math.min(1,f)):0;}
    public static double[] firstFree(double side,List<Box> occupied){
        for(int yi=0;yi<=100;yi++)for(int xi=0;xi<=100;xi++){
            double x=xi*0.01,y=yi*0.01;
            Box candidate=box(x,y,side);
            boolean free=true;
            for(Box other:occupied)if(candidate.overlapArea(other)>0){free=false;break;}
            if(free)return new double[]{x,y};
        }
        return null;
    }
}
