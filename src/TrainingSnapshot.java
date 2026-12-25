package local.xq.run;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Versioned, radio-free training checkpoint. Only a real ordinary course can be saved. */
final class TrainingSnapshot {
    static final String MAGIC="XQTR1";
    final Course course;
    final int index,manual;
    final long elapsed;
    final boolean autoChoice;
    TrainingSnapshot(Course course,int index,long elapsed,int manual,boolean autoChoice){
        this.course=course;this.index=index;this.elapsed=elapsed;this.manual=manual;this.autoChoice=autoChoice;
    }
    static TrainingSnapshot capture(Lesson lesson){
        if(lesson==null||lesson.sim||lesson.run!=null||lesson.done)throw new IllegalArgumentException("not recoverable");
        return new TrainingSnapshot(lesson.course.copy(lesson.course.id),lesson.index,lesson.elapsed,lesson.manual,lesson.autoChoice);
    }
    String encode(){
        StringBuilder out=new StringBuilder(MAGIC).append('\n');
        out.append(enc(course.id)).append('\n').append(enc(course.title)).append('\n');
        out.append(course.parts.size()).append('\n');
        for(Course.Part p:course.parts)out.append(p.sec).append(' ').append(p.speed).append(' ').append(enc(p.name)).append('\n');
        out.append(index).append('\n').append(elapsed).append('\n').append(manual).append('\n').append(autoChoice?1:0);
        return out.toString();
    }
    static TrainingSnapshot decode(String text){
        if(text==null)throw new IllegalArgumentException("missing snapshot");
        String[] lines=text.split("\n",-1);
        if(lines.length<9||!MAGIC.equals(lines[0]))throw new IllegalArgumentException("unsupported snapshot");
        String id=dec(lines[1]),title=dec(lines[2]);
        int count=Integer.parseInt(lines[3]);
        if(count<1||count>120||lines.length!=8+count)throw new IllegalArgumentException("invalid stage count");
        Course course=new Course(id,title,0);
        for(int i=0;i<count;i++){
            String[] p=lines[4+i].split(" ", -1);
            if(p.length!=3)throw new IllegalArgumentException("invalid stage");
            course.parts.add(new Course.Part(dec(p[2]),Integer.parseInt(p[0]),Integer.parseInt(p[1])));
        }
        if(!course.valid())throw new IllegalArgumentException("invalid course");
        int at=4+count;
        int index=Integer.parseInt(lines[at]),manual=Integer.parseInt(lines[at+2]);
        long elapsed=Long.parseLong(lines[at+1]);
        int auto=Integer.parseInt(lines[at+3]);
        if(index<0||index>=count||manual!=0&&(manual<10||manual>120)||auto<0||auto>1)throw new IllegalArgumentException("invalid progress");
        long start=0,until=0;
        for(int i=0;i<=index;i++){
            if(i==index)start=until;
            until+=course.parts.get(i).sec*1000L;
        }
        if(elapsed<start||elapsed>=until)throw new IllegalArgumentException("invalid elapsed");
        return new TrainingSnapshot(course,index,elapsed,manual,auto==1);
    }
    Lesson restore(long now){
        Lesson lesson=new Lesson(course,1,autoChoice,now);
        long until=0;for(int i=0;i<=index;i++)until+=course.parts.get(i).sec*1000L;
        lesson.index=index;lesson.until=until;lesson.elapsed=elapsed;lesson.manual=manual;
        lesson.autoChoice=autoChoice;lesson.auto=false;lesson.paused=true;lesson.done=false;
        return lesson;
    }
    static String enc(String s){return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));}
    static String dec(String s){return new String(Base64.getUrlDecoder().decode(s),StandardCharsets.UTF_8);}
}
