package local.xq.run;
public class HistoryTest {
 public static void main(String[] args){
   History h=new History();
   h.add(0,0,0,3,60,100,0);
   for(int i=1;i<=900;i++) h.add(i*1000,i*1000,i*1000/600.,3,60,100,0);
   h.add(901000,900000,1500,4,0,0,0);
   h.add(911000,900000,1500,3,60,100,0);
   assert h.pause==10000 && h.splits.size()==1 && h.splits.get(0)==600000;
   assert h.maxPower==100 && h.mean()==100;
   History replay=new History();
   Workout w=new Workout();
   try {
       for(String line:java.nio.file.Files.readAllLines(java.nio.file.Paths.get("tests/frames.csv"))){
           if(line.isEmpty()||!Character.isDigit(line.charAt(0)))continue;
           String[] f=line.split(",");
           int[] x=java.util.Arrays.stream(f).mapToInt(Integer::parseInt).toArray();
           w.sample(x[0],x[1],x[2],x[3],x[4],x[5],x[6],x[7]);
           if(w.phase==Workout.RUN) replay.add(x[0],w.activeMs,w.meters,w.phase,w.speed,w.watts,0);
       }
   }catch(Exception e){throw new AssertionError(e);}
   assert Math.abs(replay.meters-8.208)<.002 && w.meters==0;
   History multi=new History();
   multi.add(0,0,0,3,80,-1,0);
   multi.add(1200000,1200000,2000,3,80,-1,0);
   assert multi.splits.size()==2 && multi.splits.get(1)==600000 && multi.mean()==-1;
   System.out.println("History OK: pause, power, splits, pre-reset replay");
 }
}
