package local.xq.run;
import java.time.LocalDate;

final class Goals {
    static final String[] names={"每周次数","每周距离","每周时长","每月距离","每日距离"};
    static final String[] units={"次","km","分钟","km","km"};
    static final int[] defaults={3,15,150,60,5};
    final double[] actual=new double[5];
    final LocalDate today=LocalDate.now();
    void add(LocalDate date,double meters,long ms){
        if(date.isAfter(today))return;
        if(!date.isBefore(today.minusDays(today.getDayOfWeek().getValue()-1))){
            actual[0]++;actual[1]+=meters/1000;actual[2]+=ms/60000.;
        }
        if(!date.isBefore(today.withDayOfMonth(1)))actual[3]+=meters/1000;
        if(date.equals(today))actual[4]+=meters/1000;
    }
    static int percent(double n,int goal){return goal<=0?0:(int)Math.min(100,Math.round(n*100/goal));}
    static boolean valid(String k,int v){
        if(k.equals("glassOpacity"))return v>=0&&v<=100;
        if(k.equals("step"))return Workout.validStep(v);
        if(k.matches("slot([0-9]|1[0-9]|20)"))return v>=0&&v<21;
        if(k.matches("preset[0-3]"))return Workout.validPreset(v);
        if(k.matches("goal[0-4]"))return v>0&&v<=10000;
        if(k.equals("hrLow")||k.equals("hrHigh"))return v>=HeartRate.MIN_BPM&&v<=HeartRate.MAX_BPM;
        if(k.equals("hrMax"))return v>=100&&v<=240;
        if(k.equals("hrMaxSpeed"))return v>=10&&v<=120;
        if(k.equals("hrStep"))return Workout.validStep(v);
        if(k.equals("rows"))return v>=1&&v<=4;
        if(k.equals("interval"))return v>=0&&v<=3;
        return false;
    }
}
