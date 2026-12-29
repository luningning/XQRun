package local.xq.run;

import java.util.Locale;

/** All speed inputs are tenths of km/h. Time is monotonic milliseconds. */
final class Workout {
    static final int RUN=3, STOPPING=2, IDLE=5, COUNTDOWN=6, PAUSE=4;
    static final int START=-2, STOP=-3, HOLD=-4, RESUME=-5;
    int phase=-1, speed=-1, target=-1, error=-1, person=-1, watts=-1;
    int pending, stable, peak, seconds=-1;
    long last=-1, sent, activeMs, totalMs;
    double meters,totalMeters;
    boolean ended, locked;
    String message="";

    boolean fresh(long t){return last>=0 && t>=last && t-last<=1500;}
    final int[] presets={30,50,70,90};
    int queued,step=5;
    private boolean moved,stopAwaited,confirmedStop,stopTimeout;
    boolean goalReady(long t){
        return pending==0&&queued==0&&fresh(t)&&!locked&&error==0&&phase==IDLE&&speed==0&&stable>=3
            &&(target==10||confirmedStop&&(target==0||target>=10&&target<=120));
    }
    boolean requestGoalStop(long t){
        if(!request(STOP,t))return false;
        stopAwaited=true;return true;
    }
    boolean requestGoalStart(long t){
        if(!goalReady(t))return false;
        return commit(START,t);
    }
    static final int[] STEPS={1,2,3,5,8,10};
    static boolean validStep(int n){for(int x:STEPS)if(x==n)return true;return false;}
    static boolean validPreset(int n){return n>=10&&n<=120&&n%5==0;}
    boolean preset(int n){
        for(int x:presets)if(n==x)return true;
        return false;
    }
    void gap(){stopAwaited=confirmedStop=stopTimeout=false;last=-1;stable=0;queued=0;}
    int desired(){return queued>0?queued:pending>0?pending:target;}
    boolean resting(){return speed==0&&(phase==IDLE||phase==PAUSE);}
    int stepTarget(int delta){
        if(resting())return delta>0?10:0;
        if(delta<0&&desired()<=10)return HOLD;
        return delta<0?Math.max(10,desired()-step):desired()+step;
    }
    boolean canSelect(int value,long t){
        if(value==HOLD)return allowed(HOLD,t);
        if(value<10||value>120)return false;
        if(resting())return (value==10||preset(value))&&allowed(phase==IDLE?START:RESUME,t);
        return allowed(value,t);
    }
    int launch(int goal,long t){
        if(!resting()||!canSelect(goal,t))return 0;
        int action=phase==IDLE?START:RESUME;
        if(!request(action,t))return 0;
        queued=goal;moved=false;
        message="启动后目标 "+km(goal)+" km/h";
        return action;
    }
    int followUp(long t){
        if(queued==0||pending!=0)return 0;
        int goal=queued;queued=0;
        if(!canTune(t)||phase!=RUN||goal==target||t-sent>=10000)return 0;
        return goal;
    }
    boolean canTune(long t){
        return fresh(t)&&!locked&&error==0&&pending>=0&&speed>0&&speed<=120&&
            target>=10&&target<=120&&(phase==RUN||(phase==1&&pending>0));
    }
    void tick(long now){
        if(!fresh(now)&&queued!=0){queued=0;message="数据中断，已取消目标调速";}
        if(pending!=0 && now-sent>=10000){
            queued=0;
            stopTimeout=pending==STOP&&stopAwaited;
            pending=0;locked=true;message="未确认，请查看跑步机面板";
        }
    }
    boolean allowed(int action,long t){
        if(action==STOP)return true;
        if(!fresh(t)||locked||error!=0||pending<0)return false;
        if(action==HOLD)return phase==RUN||(phase==1&&pending>0);
        if(action==START)return phase==IDLE&&speed==0&&target==10&&stable>=3;
        if(action==RESUME)return phase==PAUSE&&speed==0&&target>=10&&target<=120&&stable>=2;
        return canTune(t)&&action>=10&&action<=120&&action!=desired()&&
            (Math.abs(action-desired())==step||action==10||preset(action));
    }
    boolean courseTarget(int value,long t){
        if(!validPreset(value)||!canTune(t)||phase!=RUN||pending!=0||
            speed!=target||stable<2||value==target)return false;
        pending=value;sent=t;stable=0;message="课程目标 "+km(value)+" km/h";
        return true;
    }
    /** Heart-rate auto mode uses its own configured step; all realtime safety checks still apply. */
    boolean hrTarget(int value,int step,long t){
        if(step<=0||value<10||value>120||!canTune(t)||phase!=RUN||pending!=0||
            speed!=target||stable<2||value==target||Math.abs(value-target)>step)return false;
        pending=value;sent=t;stable=0;message="心率目标 "+km(value)+" km/h";
        return true;
    }
    boolean request(int action,long t){
        if(!allowed(action,t))return false;
        return commit(action,t);
    }
    private boolean commit(int action,long t){
        stopAwaited=false;confirmedStop=stopTimeout=false;
        queued=0;pending=action;sent=t;stable=0;
        message=action==STOP?"正在停止，核对跑带":action==HOLD?"正在暂停":
                action>0?"等待达到 "+km(action)+" km/h":"等待设备启动";
        return true;
    }
    void sample(long t,int state,int err,int v,int set,int sec,int human,int power){
        if(t<last)return;
        tick(t);
        boolean contiguous=fresh(t);
        if(queued!=0){
            boolean original=pending==START?state==IDLE:state==PAUSE;
            if(!contiguous||err!=0||v<0||v>120||set<0||set>120||
                (state!=RUN&&state!=1&&state!=COUNTDOWN&&(!original||moved)))queued=0;
            if(!original)moved=true;
        }
        stable=contiguous&&state==phase&&speed==v&&target==set&&error==err?stable+1:1;
        if(state==RUN&&(ended||(sec>=0&&seconds>sec&&phase==RUN))){
            meters=0;activeMs=0;peak=0;seconds=-1;ended=false;
        }else if(contiguous&&state==RUN&&phase==RUN&&v>=0&&speed>=0&&v<=120&&speed<=120){
            long dt=t-last;
            double delta=(speed+v)*dt/72000.0;
            meters+=delta;totalMeters+=delta;activeMs+=dt;totalMs+=dt;
        }
        if(state==RUN){
            if(sec>=0)seconds=sec;
            if(v<=120)peak=Math.max(peak,v);
        }
        if(pending>0&&(!contiguous||err!=0||(state!=RUN&&state!=1)||v<=0||set<10||set>120)){
            pending=0;message="";
        }
        if(state!=IDLE||v!=0||err!=0)confirmedStop=false;
        if(stopAwaited&&state==IDLE&&v==0&&err==0&&stable>=2&&t>sent){
            stopAwaited=false;confirmedStop=true;
            if(stopTimeout){stopTimeout=false;locked=false;message="";}
        }
        if(state==IDLE&&v==0){
            ended=true;meters=0;activeMs=0;peak=0;seconds=0;
            if(pending==HOLD){pending=0;message="";}
        }
        phase=state;speed=v;target=set;error=err;last=t;person=human;watts=power;
        if(t>sent&&stable>=2&&pending!=0){
            boolean done=pending==STOP?state==IDLE&&v==0:
                pending==HOLD?state==PAUSE&&v==0:
                pending>0?state==RUN&&v==pending&&set==pending:state==RUN&&v>0;
            if(done){pending=0;message="";if(state==IDLE)locked=false;}
        }
    }
    String status(){
        if(error>0)return "故障 "+error;
        switch(phase){
            case 1:return "变速中";
            case STOPPING:return "停止中";
            case IDLE:return "待机";
            case RUN:return "运行中";
            case COUNTDOWN:return "启动中";
            case PAUSE:return speed==0?"已暂停":"暂停中";
            default:return "状态 "+phase;
        }
    }
    static String km(int n){return n<0?"—":n/10+"."+n%10;}
    static int dialMark(int tenths){
        return tenths>=0&&tenths<=120&&tenths%20==0?tenths/20:-1;
    }
    static String clock(long sec){
        return sec>=3600?String.format(Locale.ROOT,"%d:%02d:%02d",sec/3600,sec/60%60,sec%60):
            String.format(Locale.ROOT,"%02d:%02d",sec/60,sec%60);
    }
    static String pace(double speed){
        if(speed<=0)return "—";
        long s=Math.round(3600/speed);
        return String.format(Locale.ROOT,"%d′%02d″",s/60,s%60);
    }
    double average(){return activeMs>0?meters*3600/activeMs:0;}
    String metric(int id,double weight,boolean live){
        switch(id){
            case 0:return clock(seconds>=0?seconds:activeMs/1000);
            case 1:return String.format(Locale.ROOT,"%.2f",meters/1000);
            case 2:return weight>0?String.valueOf(Math.round(weight*meters/1000)):"—";
            case 3:return activeMs==0?"0.0":String.format(Locale.ROOT,"%.1f",average());
            case 4:return live?pace(speed/10.0):"—";
            case 5:return km(peak);
            case 6:return pace(average());
            case 7:return live&&watts>=0?String.valueOf(watts):"—";
            case 8:return String.format(Locale.ROOT,"%.2f",totalMeters/1000);
            default:return clock(totalMs/1000);
        }
    }
}
