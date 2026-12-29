package local.xq.run;

import java.util.*;

final class ScreenStats {
    long last=-1,valid,sum,fat,aerobic,next;
    int peak,previous=-1,zone=-1;
    final ArrayList<int[]> points=new ArrayList<>();
    void sample(long ms,int speed,int bpm,int max){
        long dt=ms-last;
        if(last>=0&&dt>0&&dt<=1500&&previous>0&&bpm>0){
            valid+=dt;sum+=previous*dt;
            if(zone==2)fat+=dt;
            if(zone==3)aerobic+=dt;
        }
        last=ms;previous=bpm;zone=HeartZones.zone(bpm,max);
        peak=Math.max(peak,bpm);
        if(ms>=next){
            if(points.size()>=240){
                for(int i=points.size()-2;i>=0;i-=2)points.remove(i);
            }
            points.add(new int[]{(int)(ms/1000),speed,bpm});
            next=ms+Math.max(1000,ms/180);
        }
    }
}
