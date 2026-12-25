package local.xq.run;
import java.util.*;
final class CourseTest {
    public static void main(String[] args){
        List<Course> plans=Course.library();
        assert plans.size()==12;
        Set<String> ids=new HashSet<>();
        int[] duration={10,15,30,20,20,30,20,25,30,30,30,45};
        for(int i=0;i<plans.size();i++){
            Course c=plans.get(i);
            assert ids.add(c.id)&&c.valid()&&c.seconds()==duration[i]*60:c.title;
            for(int factor:new int[]{10,30}){
                Lesson l=new Lesson(c,factor,false,0);
                assert l.sim && !l.auto;
                for(long t=250;t<300000&&!l.done;t+=250)l.advance(t,true);
                assert l.done&&l.elapsed==c.seconds()*1000L;
            }
        }
        Course c=plans.get(4);
        assert c.title.equals("跑走结合")&&Math.abs(c.km()-5.0/3)<0.0001;
        Course copy=c.copy("my");
        assert copy.repeat(0,1,3)&&copy.parts.size()==7&&copy.seconds()==3000;
        assert !copy.repeat(1,0,2)&&!copy.repeat(0,6,20);
        assert c.parts.size()==3;
        assert copy.parts.get(0)!=copy.parts.get(2);
        assert !Course.library().get(1).repeat(0,2,11);
        Course bad=new Course("bad","",0);
        assert !bad.valid();
        bad.title="invalid";bad.parts.add(new Course.Part("bad",60,125));
        assert !bad.valid();
        Lesson l=new Lesson(c,10,false,0);
        l.advance(30000,true);assert l.index==1&&l.remaining()==600;
        l.pause();l.advance(49000,true);assert l.elapsed==300000;
        l.resume(50000);l.advance(51000,true);assert l.remaining()==590;
        l.override(55);assert l.goal()==55;
        l.advance(110000,true);assert l.index==2&&l.goal()==40;
        Lesson real=new Lesson(c,1,true,0);
        real.advance(1000,false);assert real.elapsed==0;
        real.advance(2000,true);assert real.elapsed==1000;
        real.advance(7000,true);assert real.elapsed==1000;
        real.interrupt();assert real.paused&&!real.auto;
        real.advance(7500,true);assert real.elapsed==1000;
        assert real.autoChoice;
        assert real.autoTargetValid(real.goal(),0)&&real.autoTargetValid(0,real.goal());
        assert !real.autoTargetValid(real.goal()==120?10:real.goal()+5,0);
        real.resume(8000);assert !real.paused&&real.auto;
        real.interrupt();real.cancelAuto();assert real.paused&&!real.auto&&!real.autoChoice;
        real.resume(9000);assert !real.paused&&!real.auto;
        Lesson manualCourse=new Lesson(c,1,false,0);
        assert !manualCourse.auto&&!manualCourse.autoChoice;
        manualCourse.interrupt();manualCourse.resume(1000);assert !manualCourse.auto;
        Lesson simOnly=new Lesson(c,10,true,0);
        assert !simOnly.auto&&!simOnly.autoChoice;
        Workout w=new Workout();
        for(int i=0;i<3;i++)w.sample(i*500,3,0,30,30,i,1,0);
        assert w.courseTarget(45,1100)&&w.pending==45;
        assert !w.courseTarget(50,1200);
        assert w.request(Workout.STOP,1300)&&!w.courseTarget(55,1400);
        w=new Workout();
        for(int i=0;i<3;i++)w.sample(i*500,3,0,30,30,i,1,0);
        assert !w.courseTarget(50,3000);
        w.sample(3100,3,1,30,30,3,1,0);
        assert !w.courseTarget(50,3100);
        for(Course plan:plans){
            Lesson controller=new Lesson(plan,1,true,0);
            Workout radio=new Workout();int v=10;
            for(long ms=0;!controller.done&&ms<3000000;ms+=500){
                radio.sample(ms,3,0,v,v,(int)(ms/1000),1,30);
                if(controller.goal()!=v&&radio.courseTarget(controller.goal(),ms))v=controller.goal();
                controller.advance(ms,radio.pending==0&&v==controller.goal());
            }
            assert controller.done&&v==controller.part().speed;
        }
        System.out.println("PASS 12 courses / 24 simulations / 12 synthetic speed runs / loop, timeline, interruption, override and STOP");
    }
}
