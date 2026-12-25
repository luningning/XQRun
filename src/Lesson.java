package local.xq.run;

/** Pure monotonic course clock. No radio, UI, or timers. */
final class Lesson {
    GoalRun run;
    final Course course;
    final boolean sim;
    final int rate;
    int index,manual;
    long last,elapsed,until;
    boolean auto,autoChoice,paused,done;
    Lesson(Course c,int rate,boolean automatic,long now){
        if(!c.valid()||(rate!=1&&rate!=10&&rate!=30))throw new IllegalArgumentException();
        course=c;this.rate=rate;sim=rate>1;autoChoice=automatic&&!sim;auto=autoChoice;
        last=now;until=part().sec*1000L;
    }
    Course.Part part(){return course.parts.get(index);}
    int goal(){return manual>0?manual:part().speed;}
    void override(int n){if(n>=10&&n<=120)manual=n;}
    int remaining(){return (int)((until-elapsed+999)/1000);}
    void pause(){paused=true;}
    void interrupt(){paused=true;auto=false;}
    void resume(long now){last=now;paused=false;auto=autoChoice&&!sim;}
    void cancelAuto(){auto=false;autoChoice=false;}
    boolean autoTargetValid(int target,int pending){
        return autoChoice&&!sim&&(target==goal()||pending==goal());
    }
    void advance(long now,boolean running){
        if(now<last)return;
        long dt=now-last;last=now;
        if(paused||done||!running||(!sim&&dt>1500))return;
        elapsed+=dt*rate;
        while(elapsed>=until){
            if(index+1==course.parts.size()){elapsed=until;done=true;return;}
            index++;manual=0;until+=part().sec*1000L;
        }
    }
}
