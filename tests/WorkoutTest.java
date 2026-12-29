package local.xq.run;

import java.nio.file.*;
final class WorkoutTest {
    static Workout steady(int phase,int speed,int target){
        Workout w=new Workout();
        for(int i=0;i<3;i++)w.sample(i*500,phase,0,speed,target,0,1,35);
        return w;
    }
    public static void main(String[] args)throws Exception{
        assert Workout.dialMark(-1)==-1 && Workout.dialMark(121)==-1;
        for(int v=0;v<=120;v++){
            int mark=Workout.dialMark(v);
            assert mark==(v%20==0?v/20:-1);
        }
        for(int retained:new int[]{0,10,55}){
            Workout r=steady(Workout.RUN,55,55);
            assert r.requestGoalStop(1100);
            r.tick(11200);
            assert r.locked&&!r.goalReady(11200);
            r.sample(11300,Workout.IDLE,0,0,retained,0,1,0);
            assert !r.goalReady(11300);
            r.sample(11800,Workout.IDLE,0,0,retained,0,1,0);
            r.sample(12300,Workout.IDLE,0,0,retained,0,1,0);
            assert r.goalReady(12300)&&!r.goalReady(15000);
            assert r.requestGoalStart(12300)&&!r.requestGoalStart(12300);
        }
        assert !steady(5,0,55).goalReady(1100);
        assert !steady(5,0,-1).goalReady(1100);
        Workout w=steady(5,0,10);
        assert w.allowed(Workout.START,1200);
        assert !w.allowed(Workout.START,2600);
        assert !steady(5,0,30).allowed(Workout.START,1100);
        assert steady(4,0,10).allowed(Workout.RESUME,1100);
        for(int n=10;n<=120;n++){
            w=steady(3,n,n);
            for(int target=1;target<=125;target++){
                boolean preset=target==30||target==50||target==70||target==90;
                boolean expected=n!=target&&target>=10&&target<=120&&(Math.abs(n-target)==5||target==10||preset);
                assert w.allowed(target,1001)==expected;
            }
        }
        w=steady(3,30,30);
        assert w.request(35,1200)&&w.request(40,1300);
        assert w.desired()==40&&w.speed==30;
        w.sample(1350,1,0,31,35,1,0,35);
        assert w.desired()==40&&w.request(35,1400);
        w.sample(1500,3,0,35,35,1,0,35);
        w.sample(2000,3,0,35,35,2,0,35);assert w.pending==0;
        assert w.request(Workout.HOLD,2100);
        w.tick(12101);assert w.locked&&w.request(Workout.STOP,12102);
        w=steady(3,60,60);
        w.sample(1100,3,9,60,60,2,0,0);assert !w.allowed(65,1200);
        w=new Workout();
        for(int i=0;i<=3600;i++)w.sample(i*1000L,3,0,60,60,i,0,35);
        assert Math.abs(w.meters-6000)<.01;
        assert w.metric(2,70,true).equals("420")&&w.metric(2,0,true).equals("—");
        assert w.metric(4,70,true).equals("10′00″");
        assert w.metric(3,70,true).equals("6.0");
        w.sample(3610000,3,0,60,60,3610,0,35);assert w.activeMs==3600000;
        w.sample(3610500,5,0,0,10,0,0,0);w.sample(3611000,3,0,10,10,0,1,0);
        assert w.meters==0&&w.totalMs==3600000;
        w=new Workout();int count=0;
        for(String line:Files.readAllLines(Paths.get("tests/frames.csv"))){
            String[] p=line.split(",");
            w.sample(Long.parseLong(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2]),Integer.parseInt(p[3]),
                Integer.parseInt(p[4]),Integer.parseInt(p[5]),Integer.parseInt(p[6]),Integer.parseInt(p[7]));
            count++;
        }
        assert count==159&&w.peak==0&&w.seconds==0&&w.meters==0&&w.totalMeters>8&&w.totalMeters<9;
        System.out.println("Replay total "+w.totalMeters);
        w=steady(3,30,30);
        assert w.request(35,1100)&&w.request(40,1120)&&w.request(45,1140);
        assert w.request(Workout.STOP,1200)&&!w.request(50,1201);
        double saved=w.totalMeters;
        w.sample(1300,5,0,0,10,0,0,0);
        assert w.meters==0&&w.totalMeters==saved&&w.metric(0,70,true).equals("00:00");
        w=steady(3,30,30);assert w.request(35,1150);
        assert !w.allowed(40,2700);
        w.sample(2800,3,1,30,30,2,0,0);assert !w.allowed(40,2801);
        w=steady(3,30,30);assert w.request(35,1100)&&w.request(Workout.HOLD,1200);
        w.sample(1500,4,0,0,30,2,0,0);assert w.meters>0;
        w=steady(5,0,10);
        assert w.stepTarget(5)==10&&w.stepTarget(-5)==0;
        assert w.launch(50,1100)==Workout.START;
        assert w.desired()==50;
        w.sample(1400,6,0,0,10,0,0,0);
        assert w.followUp(1400)==0;
        w.sample(1700,3,0,10,10,1,0,30);
        w.sample(2000,3,0,10,10,1,0,30);
        assert w.followUp(2000)==50&&w.followUp(2001)==0;
        w=steady(5,0,10);assert w.launch(90,1100)==Workout.START;
        assert w.request(Workout.STOP,1200)&&w.queued==0;
        w=steady(5,0,10);assert w.launch(70,1100)==Workout.START;
        w.sample(3000,3,0,10,10,1,0,30);assert w.queued==0;
        w=steady(4,0,30);assert w.launch(30,1100)==Workout.RESUME;
        w.gap();assert w.queued==0;
        w=steady(3,10,10);assert w.stepTarget(-5)==Workout.HOLD;
        assert w.request(w.stepTarget(-5),1200);
        w=steady(3,30,30);w.presets[1]=45;assert w.allowed(45,1100);
        assert !w.allowed(50,1100)&&!w.allowed(125,1100);
        assert Workout.validPreset(10)&&Workout.validPreset(120)&&!Workout.validPreset(17);
        w=steady(5,0,10);assert w.launch(90,1100)==Workout.START;
        w.sample(1400,6,0,0,10,0,0,0);
        w.sample(1800,5,0,0,10,0,0,0);assert w.queued==0;
        w=steady(5,0,10);assert w.launch(70,1100)==Workout.START;
        w.sample(1350,3,1,10,10,1,1,30);assert w.queued==0;
        w=steady(5,0,10);w.presets[0]=25;
        assert w.launch(25,1100)==Workout.START;
        w.sample(1300,3,0,10,10,1,0,30);
        w.sample(1600,3,0,10,10,1,0,30);
        assert w.followUp(1600)==25&&w.request(25,1600);
        w=steady(3,15,15);assert w.stepTarget(-5)==10;
        assert w.request(10,1100)&&w.stepTarget(-5)==Workout.HOLD;
        w=steady(3,50,50);
        assert w.hrTarget(51,1,1000)&&w.pending==51;
        assert !w.hrTarget(52,1,1200)&&!w.hrTarget(50,1,1200);
        w=steady(3,50,50);assert !w.hrTarget(53,1,1100)&&!w.hrTarget(51,0,1100);
        w=steady(3,50,50);assert w.hrTarget(49,1,1100);
        w=steady(3,50,50);assert w.hrTarget(53,3,1100)&&w.pending==53;
        w=steady(3,50,50);assert w.hrTarget(58,8,1100)&&w.pending==58;
        w=steady(4,0,10);assert !w.hrTarget(20,5,1100);
        w=steady(3,50,50);w.locked=true;assert !w.hrTarget(51,1,1100);
        w=steady(3,50,50);
        double stoppedMeters=w.meters;long stoppedActive=w.activeMs;
        w.sample(1500,Workout.STOPPING,0,40,40,1,0,30);
        assert w.phase==Workout.STOPPING&&w.status().equals("停止中");
        assert w.meters==stoppedMeters&&w.activeMs==stoppedActive;
        assert w.allowed(Workout.STOP,1500)&&!w.allowed(Workout.START,1500)&&!w.allowed(Workout.HOLD,1500)&&!w.allowed(Workout.RESUME,1500);
        assert !w.canTune(1500)&&!w.canSelect(40,1500);
        w=steady(3,50,50);assert w.request(Workout.STOP,1200);
        w.sample(1500,Workout.STOPPING,0,40,40,1,0,30);assert w.pending==Workout.STOP;
        w.sample(2000,Workout.STOPPING,0,20,10,2,0,30);assert w.pending==Workout.STOP;
        w.sample(2500,Workout.IDLE,0,0,10,2,0,0);assert w.pending==Workout.STOP;
        w.sample(3000,Workout.IDLE,0,0,10,2,0,0);assert w.pending==0&&w.phase==Workout.IDLE&&!w.locked;
        System.out.println("PASS 159 frames, Control, stale, fault, totals and pace passed.");
    }
}
