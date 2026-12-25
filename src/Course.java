package local.xq.run;

import java.util.*;

final class Course {
    static final class Part {
        final String name;
        final int sec,speed;
        Part(String name,int sec,int speed){
            this.name=name;this.sec=sec;this.speed=speed;
        }
    }
    final String id;
    String title;
    final int level;
    final ArrayList<Part> parts=new ArrayList<>();
    Course(String id,String title,int level){this.id=id;this.title=title;this.level=level;}
    Course copy(String key){
        Course c=new Course(key,title,0);
        c.parts.addAll(parts);
        return c;
    }
    int seconds(){int n=0;for(Part p:parts)n+=p.sec;return n;}
    int peak(){int n=0;for(Part p:parts)n=Math.max(n,p.speed);return n;}
    double km(){double n=0;for(Part p:parts)n+=p.sec*p.speed/36000.0;return n;}
    boolean valid(){
        if(title.trim().isEmpty()||parts.isEmpty()||parts.size()>120||seconds()>14400)return false;
        for(Part p:parts)if(!Workout.validPreset(p.speed)||p.sec<15||p.sec>3600||p.name.trim().isEmpty())return false;
        return true;
    }
    boolean repeat(int start,int end,int times){
        if(start<0||end<start||end>=parts.size()||times<2||times>10)return false;
        List<Part> block=new ArrayList<>(parts.subList(start,end+1));
        int n=0;for(Part p:block)n+=p.sec;
        if(seconds()+(times-1)*n>14400||parts.size()+(times-1)*block.size()>120)return false;
        for(int i=1;i<times;i++){
            int at=end+1;
            for(Part part:block)parts.add(at++,new Part(part.name,part.sec,part.speed));
        }
        return true;
    }
    private static Course plan(int id,String name,int... pairs){
        Course c=new Course("k"+id,name,id/10);
        for(int i=0;i<pairs.length;i+=2){
            int v=pairs[i+1];
            String label=i==0?"热身走":i==pairs.length-2?"放松走":
                v>=80?"节奏跑":v>=60?"稳定慢跑":v>=45?"快走":"恢复走";
            c.parts.add(new Part(label,pairs[i]*60,v));
        }
        return c;
    }
    static List<Course> library(){
        return Arrays.asList(
            plan(11,"轻松散步",2,20,6,30,2,20),
            plan(12,"轻松快走",3,30,9,40,3,30),
            plan(13,"日常健走",5,30,10,40,10,50,5,30),
            plan(21,"晨间快走",4,30,6,40,6,50,4,30),
            plan(22,"跑走结合",5,40,10,60,5,40),
            plan(23,"持续快走",5,40,20,55,5,40),
            plan(31,"间歇训练",4,40,2,80,2,40,2,80,2,40,2,80,2,40,4,40),
            plan(32,"有氧慢跑",5,40,5,60,10,70,5,40),
            plan(33,"节奏跑",5,40,5,60,10,80,5,60,5,40),
            plan(41,"进阶间歇",5,50,3,90,2,50,3,90,2,50,3,90,2,50,3,90,2,50,5,50),
            plan(42,"变速训练",5,40,5,60,3,80,2,60,3,100,2,60,5,80,5,40),
            plan(43,"耐力训练",5,50,10,65,15,80,10,65,5,50));
    }
}
