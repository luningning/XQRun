package local.xq.run;
import java.util.Locale;
import java.math.BigDecimal;

/** Amount in whole minutes or tenths of a kilometre. Progress uses measured ms and metres. */
final class GoalRun {
    final boolean distance;
    final int amount,speed;
    final long threshold;
    long ms;double meters;
    boolean stopping,started;
    int spoken;
    GoalRun(boolean d,int n,int v){
        if(limit(d,n)!=n||!Workout.validPreset(v))throw new IllegalArgumentException();
        distance=d;amount=n;speed=v;threshold=d?n*100L:n*60000L;
    }
    static int limit(boolean d,int n){return Math.max(1,Math.min(d?422:240,n));}
    static int input(boolean d,String text){
        try{
            if(text.length()>8||!text.matches("[0-9]+([.][0-9]+)?"))return -1;
            int n=new BigDecimal(text).movePointRight(d?1:0).intValueExact();
            return n==limit(d,n)?n:-1;
        }catch(RuntimeException ex){return -1;}
    }
    static boolean stopped(int phase,int speed){return phase==Workout.IDLE&&speed==0;}
    boolean update(long elapsed,double m){
        started=true;ms=elapsed;meters=m;
        if(stopping||!reached())return false;
        stopping=true;return true;
    }
    double current(){return distance?meters:ms;}
    boolean reached(){return current()+1e-7>=threshold;}
    int percent(){return reached()?100:(int)(100*current()/threshold);}
    String title(){return distance?"距离目标跑":"时间目标跑";}
    String code(){return (distance?"D":"T")+amount+":"+speed;}
    static GoalRun parse(String code){
        if(!code.matches("[DT][0-9]{1,3}:[0-9]{1,3}"))return null;
        String[] p=code.substring(1).split(":");
        return new GoalRun(code.startsWith("D"),Integer.parseInt(p[0]),Integer.parseInt(p[1]));
    }
    String format(double n){
        return distance?String.format(Locale.ROOT,"%.2f km",n/1000):Workout.clock((long)Math.ceil(n/1000));
    }
    String left(){
        double n=Math.max(0,threshold-current());
        if(distance&&n<100)return (reached()?0:(int)Math.ceil(n))+" m";
        return format(n);
    }
    String summary(){
        return "目标 "+format(threshold)+"    实际 "+format(current())+"\n完成 "+percent()+"%   ·   "+(reached()?"已达标":"未达标");
    }
    String prompt(){
        if(reached())return "目标已完成，正在请求停止";
        if(threshold-current()<=(distance?100:60000)&&threshold>(distance?100:60000)&&spoken<4){
            spoken=4;return distance?"最后一百米":"最后一分钟";
        }
        int q=percent()/25;
        if(q>spoken){spoken=q;return "目标已完成百分之"+q*25;}
        return "";
    }
}
