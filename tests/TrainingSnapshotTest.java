package local.xq.run;

final class TrainingSnapshotTest {
    static Course plan(){
        Course c=new Course("my-plan","晨跑 | 测试",0);
        c.parts.add(new Course.Part("热身|走",60,30));
        c.parts.add(new Course.Part("快跑\n阶段",120,60));
        c.parts.add(new Course.Part("放松",45,30));
        return c;
    }
    static void invalid(String text){
        try{TrainingSnapshot.decode(text);assert false;}
        catch(RuntimeException expected){}
    }
    public static void main(String[] args){
        Lesson l=new Lesson(plan(),1,true,1234);
        for(long t=1234+1000;t<=1234+61000;t+=1000)l.advance(t,true);
        assert l.index==1&&l.elapsed==61000;
        l.override(55);
        TrainingSnapshot s=TrainingSnapshot.capture(l);
        String text=s.encode();
        TrainingSnapshot d=TrainingSnapshot.decode(text);
        Lesson r=d.restore(9999);
        assert r.course.title.equals("晨跑 | 测试")&&r.course.parts.size()==3;
        assert r.course.parts.get(1).name.equals("快跑\n阶段")&&r.course.parts.get(1).sec==120;
        assert r.index==1&&r.elapsed==61000&&r.until==180000&&r.manual==55;
        assert r.autoChoice&&!r.auto&&r.paused&&!r.done&&!r.sim&&r.run==null;
        assert r.goal()==55&&r.remaining()==119;
        r.advance(9999+60000,true);assert r.elapsed==61000&&r.paused;
        r.resume(20000);assert !r.paused&&r.auto;
        Lesson manual=new Lesson(plan(),1,false,0);
        Lesson mr=TrainingSnapshot.decode(TrainingSnapshot.capture(manual).encode()).restore(1);
        assert !mr.autoChoice&&!mr.auto;
        invalid("");
        invalid("XQTR0\n"+text);
        invalid(text.substring(0,text.length()-2));
        String[] lines=text.split("\n",-1);
        assert lines.length==11&&lines[7].equals("1")&&lines[8].equals("61000")&&lines[9].equals("55");
        lines[3]="9";invalid(String.join("\n",lines));
        lines=text.split("\n",-1);lines[8]="-1";invalid(String.join("\n",lines));
        lines=text.split("\n",-1);lines[8]="999999";invalid(String.join("\n",lines));
        lines=text.split("\n",-1);lines[9]="121";invalid(String.join("\n",lines));
        lines=text.split("\n",-1);lines[7]="2";invalid(String.join("\n",lines));
        lines=text.split("\n",-1);lines[10]="2";invalid(String.join("\n",lines));
        try{TrainingSnapshot.capture(new Lesson(plan(),1,true,0)).encode();TrainingSnapshot.capture(GoalLesson());assert false;}
        catch(RuntimeException expected){}
        System.out.println("PASS training snapshot: round-trip, validation, paused restore and auto intent");
    }
    static Lesson GoalLesson(){
        Lesson l=new Lesson(plan(),1,true,0);
        l.run=new GoalRun(false,30,60);
        return l;
    }
}
