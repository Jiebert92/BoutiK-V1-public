import cm.multicommerce.client.FloorLayoutPolicy;
public class FloorLayoutPolicyChecks {
 static int checks=0;
 static void ok(boolean b){checks++;if(!b)throw new AssertionError("check "+checks);}
 static void near(double a,double b){ok(Math.abs(a-b)<0.000001);}
 static void rejects(Runnable r,String code){checks++;try{r.run();throw new AssertionError("Expected "+code);}catch(IllegalArgumentException e){if(!code.equals(e.getMessage()))throw e;}}
 public static void main(String[] args){
  near(FloorLayoutPolicy.snapRotation(0),0);near(FloorLayoutPolicy.snapRotation(44),45);near(FloorLayoutPolicy.snapRotation(22.49),0);
  near(FloorLayoutPolicy.snapRotation(22.5),45);near(FloorLayoutPolicy.snapRotation(359),0);near(FloorLayoutPolicy.snapRotation(-45),315);
  near(FloorLayoutPolicy.snapRotation(765),45);rejects(()->FloorLayoutPolicy.snapRotation(Double.NaN),"FLOOR_ROTATION_INVALID");
  rejects(()->FloorLayoutPolicy.snapRotation(Double.POSITIVE_INFINITY),"FLOOR_ROTATION_INVALID");
  for(int i=0;i<8;i++){double a=i*45;near(FloorLayoutPolicy.snapRotation(a),a);double[] v=FloorLayoutPolicy.rotate(17,-23,a),back=FloorLayoutPolicy.rotate(v[0],v[1],-a);near(back[0],17);near(back[1],-23);}
  ok(FloorLayoutPolicy.footprint(218,115)>=Math.hypot(278,175));
  near(FloorLayoutPolicy.dropParam(0,-50,100,100,true,32),0);
  near(FloorLayoutPolicy.dropParam(50,0,100,100,true,32),1);
  near(FloorLayoutPolicy.dropParam(0,50,100,100,true,32),2);
  near(FloorLayoutPolicy.dropParam(-50,0,100,100,true,32),3);
  ok(Double.isNaN(FloorLayoutPolicy.dropParam(1000,0,100,100,true,32)));
  near(FloorLayoutPolicy.dropParam(0,-50,100,100,false,32),0.5);
  near(FloorLayoutPolicy.dropParam(50,0,100,100,false,32),1.5);
  ok(Double.isNaN(FloorLayoutPolicy.dropParam(1000,0,100,100,false,32)));
  double[] original={0.5,1.5,2.5,3.5};
  FloorLayoutPolicy.Transfer t=FloorLayoutPolicy.transfer(original,4,2,null,4,0.5,false,false);
  ok(t.source.length==3&&t.target.length==5);near(t.source[0],0.5);near(t.source[1],2.5);near(original[1],1.5);
  ok(FloorLayoutPolicy.circularDistance(t.target[4],0.5)>=0.099999);
  FloorLayoutPolicy.Transfer last=FloorLayoutPolicy.transfer(null,1,1,null,0,3.0,false,false);
  ok(last.source.length==0&&last.target.length==1);near(last.target[0],3);
  rejects(()->FloorLayoutPolicy.transfer(null,4,1,null,24,0,false,false),"FLOOR_CAPACITY_INVALID");
  rejects(()->FloorLayoutPolicy.transfer(null,0,1,null,4,0,false,false),"FLOOR_CAPACITY_INVALID");
  rejects(()->FloorLayoutPolicy.transfer(null,4,0,null,4,0,false,false),"FLOOR_SEAT_RANGE");
  rejects(()->FloorLayoutPolicy.transfer(null,4,5,null,4,0,false,false),"FLOOR_SEAT_RANGE");
  rejects(()->FloorLayoutPolicy.transfer(null,4,1,null,4,0,true,false),"FLOOR_ACTIVE_CHAIR_TRANSFER");
  rejects(()->FloorLayoutPolicy.transfer(null,4,1,null,4,0,false,true),"FLOOR_ACTIVE_CHAIR_TRANSFER");
  rejects(()->FloorLayoutPolicy.transfer(null,4,1,null,4,Double.NaN,false,false),"FLOOR_SEAT_LAYOUT_INVALID");
  double[] corrupt=FloorLayoutPolicy.resolve(new double[]{Double.NaN,-1,8},4);near(corrupt[0],0.5);near(corrupt[1],1.5);near(corrupt[2],2.5);
  for(int count=0;count<24;count++){
   double[] seats=FloorLayoutPolicy.resolve(null,count);double anchor=FloorLayoutPolicy.freeAnchor(seats,0.5);
   ok(anchor>=0&&anchor<4);for(double seat:seats)ok(FloorLayoutPolicy.circularDistance(anchor,seat)>=Math.min(0.10,1.8/(count+1))-0.000001);
  }
  System.out.println("PASS "+checks+" production geometry assertions");
 }
}
