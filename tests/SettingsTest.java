package local.xq.run;
public class SettingsTest{
 public static void main(String[] args){
   Workout w=new Workout();w.sample(1,3,0,60,60,1,1,0);
   for(int step:new int[]{1,3,5,8,10}){
     w.step=step;
     assert w.stepTarget(step)==60+step&&w.allowed(60+step,1);
     assert !w.allowed(121,1)&&!w.allowed(9,1);
     assert Workout.validStep(step);
   }
   assert !Workout.validStep(0)&&!Workout.validStep(2)&&!Workout.validStep(4)&&!Workout.validStep(11);
   assert Goals.percent(2,3)==67&&Goals.percent(1,0)==0&&Goals.percent(4,3)==100;
   assert Goals.valid("step",5)&&!Goals.valid("step",2)&&!Goals.valid("slot1",21);
   assert Goals.names.length==5&&Goals.defaults.length==5&&Goals.defaults[4]==5;
   Goals g=new Goals();g.add(g.today,1500,90000);g.add(g.today.minusYears(1),2000,120000);
   assert g.actual[0]==1&&g.actual[1]==1.5&&g.actual[2]==1.5&&g.actual[3]==1.5&&g.actual[4]==1.5;
   Goals daily=new Goals();daily.add(daily.today.minusDays(1),2000,60000);assert daily.actual[4]==0;
   daily.add(daily.today,500,60000);assert daily.actual[4]==0.5;
   assert Goals.valid("goal4",5)&&!Goals.valid("goal4",0)&&!Goals.valid("goal4",10001);
   assert Goals.valid("hrLow",100)&&Goals.valid("hrHigh",140)&&!Goals.valid("hrLow",29)&&!Goals.valid("hrHigh",241);
   assert Goals.valid("hrMaxSpeed",60)&&!Goals.valid("hrMaxSpeed",9)&&!Goals.valid("hrMaxSpeed",121);
   for(int step:new int[]{1,3,5,8,10}){assert Goals.valid("step",step)&&Goals.valid("hrStep",step);}
   assert !Goals.valid("hrStep",2)&&!Goals.valid("hrStep",4)&&!Goals.valid("hrStep",11);
   assert !Goals.valid("rows",5)&&!Goals.valid("goal1",0)&&!Goals.valid("preset0",130);
   System.out.println("PASS settings, steps and goals");
 }
}
