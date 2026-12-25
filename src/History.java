package local.xq.run;
import java.util.*;

final class History {
    final List<Long> splits=new ArrayList<>();
    long elapsed,active,pause,powerMs,energy,splitAt,lastSaved=-1000,progress;
    double meters;
    int state=-1,maxPower=-1,peak,previous=-1;
    String id=UUID.randomUUID().toString(), title="自由跑",plan="";
    long start=System.currentTimeMillis(),origin;
    double kg;
    int mean(){return powerMs==0?-1:(int)Math.round((double)energy/powerMs);}
    void add(long t,long ms,double m,int phase,int v,int power,long course){
        if(state==Workout.PAUSE)pause+=t-elapsed;
        if(ms>active&&power>=0&&previous>=0){
            energy+=(ms-active)*(power+previous)/2;
            powerMs+=ms-active;
        }
        if(phase==Workout.RUN){
            maxPower=Math.max(maxPower,power);
            if(v<=120)peak=Math.max(peak,v);
        }
        while(m>meters&&m+1e-7>=(splits.size()+1)*1000){
            long at=active+Math.round((ms-active)*((splits.size()+1)*1000-meters)/(m-meters));
            splits.add(at-splitAt);splitAt=at;
        }
        previous=power;state=phase;elapsed=t;active=ms;meters=m;progress=course;
    }
}
