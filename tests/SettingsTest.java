package local.xq.run;
public class SettingsTest{
 public static void main(String[] args){
   EdgeSpace left=new EdgeSpace(0,0,0,19,38,0,0,0,0,true);
   assert left.left==0&&left.localLeft==38&&left.bottom==19;
   EdgeSpace right=new EdgeSpace(0,0,0,0,0,0,42,0,0,false);
   assert right.right==42&&right.localRight==0;
   EdgeSpace visible=new EdgeSpace(0,35,20,48,0,28,32,0,0,true);
   assert visible.top==35&&visible.right==20&&visible.localRight==12;
   EdgeSpace keyboard=new EdgeSpace(0,0,0,18,0,30,0,0,300,true);
   assert keyboard.bottom==300&&keyboard.top==30;
   assert Goals.valid("glassOpacity",0)&&Goals.valid("glassOpacity",60)&&Goals.valid("glassOpacity",100);
   assert !Goals.valid("glassOpacity",-1)&&!Goals.valid("glassOpacity",101);
   assert !Goals.valid("glass",1);
   java.util.Map<String,Object> prefs=new java.util.HashMap<>();
   prefs.put("glass",true);prefs.put("glassOpacity",35);prefs.put("step",2);
   prefs.put("glow",false);prefs.put("motion",true);prefs.put("reduceMotion",true);prefs.put("systemFont",false);
   java.util.Map<String,Object> exported=ThemePrefs.export(prefs);
   assert exported.size()==11;
   try{ThemePrefs.restore(java.util.Collections.singletonMap("immersive","true"),prefs,false);throw new AssertionError();}
   catch(IllegalArgumentException ok){}
   for(String key:new String[]{"immersive","hideStatus","hideNavigation","useCutout","compactCards"}){
       assert Boolean.TRUE.equals(exported.get(key));
       prefs.put(key,false);
       assert Boolean.FALSE.equals(ThemePrefs.restore(java.util.Collections.singletonMap("glass",true),prefs,false).get(key));
       assert Boolean.TRUE.equals(ThemePrefs.restore(java.util.Collections.singletonMap("glass",true),prefs,true).get(key));
       assert Boolean.FALSE.equals(ThemePrefs.restore(ThemePrefs.export(prefs),exported,true).get(key));
       prefs.remove(key);
   }
   assert !exported.containsKey("step");
   assert ThemePrefs.restore(exported,java.util.Collections.emptyMap(),true).equals(exported);
   assert ThemePrefs.restore(exported,java.util.Collections.emptyMap(),false).equals(exported);
   assert ThemePrefs.restore(null,prefs,false).equals(exported);
   assert ThemePrefs.restore(null,prefs,true).get("glass").equals(false);
   for(Object bad:new Object[]{-1,101,"60",false,0.2}){
       exported.put("glassOpacity",bad);
       try{ThemePrefs.restore(exported,prefs,true);throw new AssertionError();}catch(IllegalArgumentException ok){}
   }
   Workout w=new Workout();w.sample(1,3,0,60,60,1,1,0);
   for(int step:new int[]{1,2,3,5,8,10}){
     w.step=step;
     assert w.stepTarget(step)==60+step&&w.allowed(60+step,1);
     assert !w.allowed(121,1)&&!w.allowed(9,1);
     assert Workout.validStep(step);
   }
   assert !Workout.validStep(0)&&Workout.validStep(2)&&!Workout.validStep(4)&&!Workout.validStep(11);
   assert Goals.percent(2,3)==67&&Goals.percent(1,0)==0&&Goals.percent(4,3)==100;
   assert Goals.valid("step",5)&&Goals.valid("step",2)&&!Goals.valid("slot1",21);
   assert Goals.names.length==5&&Goals.defaults.length==5&&Goals.defaults[4]==5;
   Goals g=new Goals();g.add(g.today,1500,90000);g.add(g.today.minusYears(1),2000,120000);
   assert g.actual[0]==1&&g.actual[1]==1.5&&g.actual[2]==1.5&&g.actual[3]==1.5&&g.actual[4]==1.5;
   Goals daily=new Goals();daily.add(daily.today.minusDays(1),2000,60000);assert daily.actual[4]==0;
   daily.add(daily.today,500,60000);assert daily.actual[4]==0.5;
   assert Goals.valid("goal4",5)&&!Goals.valid("goal4",0)&&!Goals.valid("goal4",10001);
   assert Goals.valid("hrLow",100)&&Goals.valid("hrHigh",140)&&!Goals.valid("hrLow",29)&&!Goals.valid("hrHigh",241);
   assert Goals.valid("hrMaxSpeed",60)&&!Goals.valid("hrMaxSpeed",9)&&!Goals.valid("hrMaxSpeed",121);
   for(int step:new int[]{1,2,3,5,8,10}){assert Goals.valid("step",step)&&Goals.valid("hrStep",step);}
   assert Goals.valid("hrStep",2)&&!Goals.valid("hrStep",4)&&!Goals.valid("hrStep",11);
   assert !Goals.valid("rows",5)&&!Goals.valid("goal1",0)&&!Goals.valid("preset0",130);
   System.out.println("PASS settings, steps and goals");
 }
}
