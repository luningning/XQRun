package local.xq.run;
public class GoalRunTest {
 public static void main(String[] args){
    Workout belt=WorkoutTest.steady(Workout.IDLE,0,10);
    long now=1100;
    for(boolean distance:new boolean[]{false,true,false}){
        GoalRun run=new GoalRun(distance,1,60);
        assert belt.requestGoalStart(now);
        for(int sec=0;sec<=60;sec++){
            now+=1000;
            belt.sample(now,Workout.RUN,0,60,60,sec,1,50);
            assert run.update(belt.activeMs,belt.meters)==(sec==60);
        }
        assert run.reached()&&belt.requestGoalStop(now);
        belt.sample(now+=500,Workout.STOPPING,0,20,60,60,1,30);
        assert !belt.goalReady(now);
        for(int j=0;j<3;j++)belt.sample(now+=500,Workout.IDLE,0,0,distance?0:60,0,0,0);
        assert belt.goalReady(now)&&belt.activeMs==0&&belt.meters==0;
    }
    GoalRun d=new GoalRun(true,50,60),t=new GoalRun(false,30,50);
    assert !d.update(1,4999.99)&&d.percent()==99;
    assert d.update(2,5000)&&!d.update(3,5001);
    assert !t.update(1799999,10000)&&t.update(1800000,10001)&&!t.update(1801000,10003);
    assert GoalRun.parse(d.code()).amount==50&&GoalRun.parse(t.code()).speed==50;
    assert GoalRun.limit(true,500)==422&&GoalRun.limit(false,260)==240&&GoalRun.limit(true,0)==1;
    assert GoalRun.input(true,"5.1")==51&&GoalRun.input(true,"0.01")==-1;
    assert GoalRun.input(false,"0")==-1&&GoalRun.input(false,"5.5")==-1;
    assert GoalRun.stopped(5,0)&&!GoalRun.stopped(4,0)&&!GoalRun.stopped(5,10);
    Workout w=new Workout();GoalRun timer=new GoalRun(false,1,60),distance=new GoalRun(true,1,60);
    int timeStops=0,distanceStops=0;
    for(int i=0;i<=75;i++){
        boolean paused=i>=30&&i<40;
        w.sample(i*1000L,paused?4:3,0,paused?0:60,60,i,1,120);
        if(timer.update(w.activeMs,w.meters))timeStops++;
        if(distance.update(w.activeMs,w.meters))distanceStops++;
        if(i==39)assert timer.ms==29000;
        if(i==70)assert timeStops==0&&distanceStops==0;
        if(i==71)assert timeStops==1&&distanceStops==1;
    }
    assert timeStops==1&&distanceStops==1;
    assert !GoalRun.stopped(3,0)&&!GoalRun.stopped(5,-1);
    assert GoalRun.parse("60/50,")==null;
    assert !GoalRun.stopped(Workout.STOPPING,0)&&GoalRun.stopped(Workout.IDLE,0);
    System.out.println("PASS goal thresholds, one-shot stop, feedback, input and metadata");
 }
}
