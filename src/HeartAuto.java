package local.xq.run;

/** Pure heart-rate speed policy. It only proposes one bounded step; Workout still authorizes it. */
final class HeartAuto {
    static final int DEFAULT_LOW=100,DEFAULT_HIGH=140,DEFAULT_MAX_SPEED=60,DEFAULT_STEP=5,MIN_SPEED=10;
    static final long WARMUP_MS=10000,COOLDOWN_MS=20000;
    private boolean enabled,wanted;
    boolean wanted(){return wanted;}
    void suspend(){enabled=false;startedAt=lastAdjustAt=-1;}
    boolean restore(Workout w,long now,boolean ready){
        if(!wanted||enabled||!ready||!w.canTune(now)||w.phase!=Workout.RUN||
            w.pending!=0||w.queued!=0||w.stable<3||w.speed!=w.target)return false;
        start(now);return true;
    }
    private long startedAt=-1,lastAdjustAt=-1;
    boolean enabled(){return enabled;}
    boolean warming(long now){return enabled&&now>=startedAt&&now-startedAt<WARMUP_MS;}
    static boolean validZone(int low,int high){return low>=HeartRate.MIN_BPM&&high<=HeartRate.MAX_BPM&&low<high;}
    void start(long now){wanted=enabled=true;startedAt=now;lastAdjustAt=-1;}
    void rearm(long now){if(!enabled)return;startedAt=now;lastAdjustAt=-1;}
    void cancel(){wanted=enabled=false;startedAt=-1;lastAdjustAt=-1;}
    int evaluate(long now,HeartRate hr,int current,int maxSpeed,int lowHr,int highHr,int step){
        if(!enabled||hr==null||!hr.fresh(now)||!validZone(lowHr,highHr)||step<=0||maxSpeed<MIN_SPEED)return 0;
        if(now-startedAt<WARMUP_MS)return 0;
        if(lastAdjustAt>=0&&now-lastAdjustAt<COOLDOWN_MS)return 0;
        double average=hr.average(now,HeartRate.WINDOW_MS);
        if(average<0)return 0;
        if(average<lowHr){
            if(current>=maxSpeed)return 0;
            int next=Math.min(maxSpeed,current+step);
            if(next==current)return 0;
            lastAdjustAt=now;return next;
        }
        if(average>highHr){
            if(current<=MIN_SPEED)return 0;
            int next=Math.max(MIN_SPEED,current-step);
            if(next==current)return 0;
            lastAdjustAt=now;return next;
        }
        return 0;
    }
}
