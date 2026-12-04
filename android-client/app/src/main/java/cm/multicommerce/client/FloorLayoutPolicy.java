package cm.multicommerce.client;

import java.util.Arrays;

/** Production geometry and structural rules, deliberately independent of Android. */
public final class FloorLayoutPolicy {
    private FloorLayoutPolicy() {}
    private static void rule(boolean ok,String code) { if(!ok)throw new IllegalArgumentException(code); }
    public static double snapRotation(double degrees) {
        rule(Double.isFinite(degrees) && Math.abs(degrees)<=1_000_000,"FLOOR_ROTATION_INVALID");
        double normalized=((degrees%360)+360)%360;
        return (Math.floor((normalized+22.5)/45)*45)%360;
    }
    public static double normalizeParam(double value) {
        rule(Double.isFinite(value),"FLOOR_SEAT_LAYOUT_INVALID");
        return ((value%4)+4)%4;
    }
    public static double[] rotate(double x,double y,double degrees) {
        rule(Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(degrees),"FLOOR_COORDINATE_INVALID");
        double a=Math.toRadians(degrees);
        return new double[]{x*Math.cos(a)-y*Math.sin(a),x*Math.sin(a)+y*Math.cos(a)};
    }
    /** A square footprint leaves room for chairs at all eight snapped orientations. */
    public static double footprint(double width,double height) {
        rule(width>0&&height>0&&Double.isFinite(width)&&Double.isFinite(height),"FLOOR_COORDINATE_INVALID");
        return Math.ceil(Math.hypot(width+60,height+60));
    }
    /** Local coordinates relative to the table centre; NaN means outside the magnetic target. */
    public static double dropParam(double x,double y,double width,double height,boolean round,double magnet) {
        rule(Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(magnet)&&magnet>=0,"FLOOR_COORDINATE_INVALID");
        rule(width>0&&height>0&&Double.isFinite(width)&&Double.isFinite(height),"FLOOR_COORDINATE_INVALID");
        if(round) {
            double nx=x/(width/2+magnet),ny=y/(height/2+magnet);
            if(nx*nx+ny*ny>1)return Double.NaN;
            return normalizeParam(Math.atan2(x,-y)*2/Math.PI);
        }
        if(Math.abs(x)>width/2+magnet || Math.abs(y)>height/2+magnet)return Double.NaN;
        double u=Math.max(0,Math.min(1,x/width+0.5)),v=Math.max(0,Math.min(1,y/height+0.5));
        double[] distances={Math.abs(y+height/2),Math.abs(x-width/2),Math.abs(y-height/2),Math.abs(x+width/2)};
        int side=0;for(int i=1;i<4;i++)if(distances[i]<distances[side])side=i;
        return normalizeParam(side==0?u:side==1?1+v:side==2?3-u:4-v);
    }
    public static double[] resolve(double[] stored,int count) {
        rule(count>=0&&count<=24,"FLOOR_CAPACITY_INVALID");
        double[] result=new double[count];
        for(int i=0;i<count;i++)result[i]=stored!=null&&i<stored.length&&Double.isFinite(stored[i])&&stored[i]>=0&&stored[i]<4?stored[i]:(i+0.5)*4/count;
        return result;
    }
    public static double circularDistance(double a,double b) {
        double d=Math.abs(normalizeParam(a)-normalizeParam(b));return Math.min(d,4-d);
    }
    public static double freeAnchor(double[] occupied,double desired) {
        desired=normalizeParam(desired);
        if(occupied.length==0)return desired;
        double clearance=Math.min(0.10,1.8/(occupied.length+1));
        double best=Double.NaN,bestDistance=Double.POSITIVE_INFINITY;
        for(int i=0;i<720;i++) {
            double candidate=normalizeParam(desired+i/180.0);
            boolean free=true;for(double value:occupied)if(circularDistance(value,candidate)<clearance){free=false;break;}
            double distance=circularDistance(candidate,desired);
            if(free&&distance<bestDistance){best=candidate;bestDistance=distance;}
        }
        rule(Double.isFinite(best),"FLOOR_NO_CHAIR_SPACE");return best;
    }
    public static final class Transfer {
        public final double[] source;
        public final double[] target;
        private Transfer(double[] source,double[] target){this.source=source;this.target=target;}
    }
    /** A chair is physical furniture, never an implicit move of a customer or a bill. */
    public static Transfer transfer(double[] sourceStored,int sourceCount,int seatNo,double[] targetStored,int targetCount,
            double desired,boolean sourceActive,boolean targetActive) {
        rule(!sourceActive&&!targetActive,"FLOOR_ACTIVE_CHAIR_TRANSFER");
        rule(sourceCount>=1&&sourceCount<=24&&targetCount>=0&&targetCount<24,"FLOOR_CAPACITY_INVALID");
        rule(seatNo>=1&&seatNo<=sourceCount,"FLOOR_SEAT_RANGE");
        double[] source=resolve(sourceStored,sourceCount),target=resolve(targetStored,targetCount);
        double[] nextSource=new double[sourceCount-1];
        System.arraycopy(source,0,nextSource,0,seatNo-1);
        System.arraycopy(source,seatNo,nextSource,seatNo-1,sourceCount-seatNo);
        double[] nextTarget=Arrays.copyOf(target,targetCount+1);
        nextTarget[targetCount]=freeAnchor(target,desired);
        return new Transfer(nextSource,nextTarget);
    }
}
