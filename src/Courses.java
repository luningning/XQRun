package local.xq.run;

import android.app.*;
import android.graphics.*;
import android.text.InputFilter;
import android.view.*;
import android.widget.*;
import java.util.*;
import static local.xq.run.Ui.*;

final class Courses {
    final Main a;
    final Ui u;
    final CourseStore store;
    final Coach coach;
    final ScrollView view;
    final LinearLayout body;
    final Training training;final GoalSetup setup;
    final android.content.SharedPreferences prefs;
    int group,filter;
    String screen="list";
    Course current,draft;
    EditText nameField;
    TextView startButton,deviceStatus;
    boolean automatic;
    Courses(Main app){
        a=app;u=a.ui;store=new CourseStore(a);
        prefs=a.getSharedPreferences("courses",0);
        coach=new Coach(a,prefs.getBoolean("voice",true));
        training=new Training(this);setup=new GoalSetup(this);
        view=new ScrollView(a);view.setFillViewport(true);
        body=u.column();body.setPadding(u.dp(14),u.dp(6),u.dp(14),u.dp(18));view.addView(body);
        list();
    }
    void begin(String page){
        screen=page;
        if(a.courses!=null&&a.tab==1){
            a.home.controls.setVisibility(page.equals("live")?View.VISIBLE:View.GONE);
            a.nav.setVisibility(page.equals("live")?View.GONE:View.VISIBLE);
        }
        body.removeAllViews();view.scrollTo(0,0);startButton=null;
    }
    void close(){coach.close();store.close();}
    void toast(String text){Toast.makeText(a,text,Toast.LENGTH_SHORT).show();}
    void title(String text,Runnable back,String right,Runnable action){
        LinearLayout head=u.row(body,54);
        if(back!=null){
            TextView arrow=u.label("←",19,FG,false);
            arrow.setOnClickListener(v->back.run());arrow.setContentDescription("返回");
            head.addView(arrow,u.dp(48),-1);
        }
        TextView t=u.label(text,back==null?25:21,FG,true);t.setGravity(Gravity.CENTER_VERTICAL);
        t.setSingleLine();t.setEllipsize(android.text.TextUtils.TruncateAt.END);u.flex(head,t,4);
        if(action!=null){
            TextView b=u.label(right,22,LIME,true);b.setOnClickListener(v->action.run());
            head.addView(b,u.dp(56),-1);
        }
    }
    TextView action(String text,Runnable fn){
        u.space(body,9);return u.key(u.row(body,51),text,16,LIME,BG,fn);
    }
    String duration(Course c){return c.seconds()%60==0?c.seconds()/60+" 分钟":Workout.clock(c.seconds());}
    String distance(Course c){return String.format(Locale.ROOT,"%.2f km",c.km());}
    TextView favorite(Course c,boolean marked){
        TextView heart=u.label(marked?"♥":"♡",26,marked?LIME:FG,true);
        heart.setContentDescription("切换收藏");heart.setSelected(marked);
        heart.setOnClickListener(v->{
            boolean on=!heart.isSelected();store.star(c.id,on);
            heart.setSelected(on);heart.setText(on?"♥":"♡");heart.setTextColor(on?LIME:FG);
            if(group==2&&screen.equals("list"))list();
        });
        return heart;
    }
    void list(){
        begin("list");current=null;
        title("训练课程",null,"＋",()->{
            Course c=new Course(UUID.randomUUID().toString(),"",0);
            c.parts.add(new Course.Part("热身走",300,30));edit(c);
        });
        if(training.active())action("返回训练  ·  "+training.lesson.course.title,training::show);
        if(!training.active()){
            if(u.glass)u.note(body,"目标跑",MINT);
            LinearLayout goals=u.row(body,55);
            if(u.glass)goals.setBackground(u.surface(CARD,18,0));
            u.key(goals,"时间目标跑",16,CARD,LIME,()->setup.show(false));
            u.key(goals,"距离目标跑",16,CARD,LIME,()->setup.show(true));
            u.space(body,10);
        }
        LinearLayout groups=u.row(body,44);
        String[] names={"推荐","我的课程","收藏"};
        for(int i=0;i<3;i++){
            int n=i;u.key(groups,names[i],14,group==i?LIME:CARD,group==i?BG:FG,()->{group=n;filter=0;list();});
        }
        if(group==0){
            u.space(body,8);LinearLayout filters=u.row(body,38);
            for(int i=0;i<=4;i++){
                int n=i;u.key(filters,n==0?"全部":"K"+i,13,filter==n?0xff344427:BG,filter==n?LIME:DIM,()->{filter=n;list();});
            }
        }
        u.space(body,12);
        Set<String> stars=store.stars();
        int count=0;
        for(Course c:store.load()){
            if(group==0&&(c.level==0||filter!=0&&filter!=c.level))continue;
            if(group==1&&c.level!=0||group==2&&!stars.contains(c.id))continue;
            count++;
            FrameLayout frame=new FrameLayout(a);
            frame.setBackground(u.surface(CARD,18,0));frame.setClipToOutline(true);
            if(!u.glass)frame.addView(new CourseCover(a,c),-1,-1);
            LinearLayout layer=u.column();layer.setPadding(u.dp(16),u.dp(5),u.dp(10),u.dp(12));
            LinearLayout head=u.row(layer,46);
            TextView t=u.label(c.title,21,FG,true);t.setGravity(Gravity.CENTER_VERTICAL);
            t.setSingleLine();t.setEllipsize(android.text.TextUtils.TruncateAt.END);u.flex(head,t,0);
            head.addView(favorite(c,stars.contains(c.id)),u.dp(48),-1);
            LinearLayout info=u.row(layer,26);
            TextView badge=u.label(c.level==0?"自建":"K"+c.level,12,BG,true);
            badge.setBackground(u.surface(LIME,6,0));info.addView(badge,u.dp(44),u.dp(23));
            info.addView(u.label("   "+duration(c)+"   ·   "+distance(c),14,FG,false));
            u.space(layer,17);layer.addView(new ProfileChart(a,c,true),u.glass?-1:u.dp(135),u.dp(28));
            frame.addView(layer,-1,-1);frame.setOnClickListener(v->detail(c));
            body.addView(frame,-1,u.dp(138));u.space(body,12);
        }
        if(count==0)u.note(body,group==1?"点右上角 ＋ 新建课程，或从推荐中复制。":"点课程右上角的心形图标加入收藏。",DIM);
    }
    void detail(Course c){
        current=c;begin("detail");automatic=a.prefs.getBoolean("auto",false);
        title(c.title,this::list,"",null);
        LinearLayout summary=u.row(body,64);
        for(String s:new String[]{duration(c)+"\n总时长",distance(c)+"\n预计距离",Workout.km(c.peak())+" km/h\n最高速度"})
            u.flex(summary,u.label(s,14,u.color(FG,s.contains("时长")?GOLD:s.contains("距离")?MINT:LIME),true),0);
        body.addView(new ProfileChart(a,c,false),-1,u.dp(96));
        u.note(body,(a.weight>0?"估算 "+Math.round(a.weight*c.km())+" kcal    ·    ":"")+"共 "+c.parts.size()+" 段    /    速度 km/h",DIM);
        LinearLayout tools=u.row(body,44);
        u.key(tools,"复制",14,CARD,FG,()->{Course d=c.copy(UUID.randomUUID().toString());d.title=c.title+" 副本";edit(d);});
        if(c.level==0){
            u.key(tools,"编辑",14,CARD,FG,()->edit(c.copy(c.id)));
            u.key(tools,"删除",14,CARD,RED,()->new AlertDialog.Builder(a).setTitle("删除这门课程？")
                .setNegativeButton("取消",null).setPositiveButton("删除",(d,i)->{store.remove(c);list();}).show());
        }
        tools.addView(favorite(c,store.stars().contains(c.id)),u.dp(48),-1);
        Switch voice=toggle("离线语音提示",coach.enabled);
        voice.setOnCheckedChangeListener((v,b)->{coach.enabled=b;prefs.edit().putBoolean("voice",b).apply();
            if(!b)coach.silence();else if(coach.ready)coach.say("语音提示已开启");else toast("未检测到中文离线语音，请检查系统语音包");});
        Switch auto=toggle("按阶段自动调速",automatic);
        auto.setOnCheckedChangeListener((v,b)->automatic=b);
        u.note(body,"关闭自动调速时请手动调速。实机课程结束会请求停止。",DIM);
        deviceStatus=u.label("",13,DIM,false);
        body.addView(deviceStatus,-1,u.dp(36));
        startButton=action("开始训练",()->training.start(c,1,automatic));
        u.space(body,8);
        u.note(body,"训练阶段",LIME);
        for(int i=0;i<c.parts.size();i++){
            Course.Part p=c.parts.get(i);LinearLayout r=u.row(body,44);
            r.addView(u.label(String.valueOf(i+1),13,LIME,true),u.dp(32),-1);
            TextView text=u.label(p.name,14,FG,true);text.setSingleLine();u.flex(r,text,0);
            r.addView(u.label(Workout.clock(p.sec)+"    "+Workout.km(p.speed),14,DIM,false),u.dp(132),-1);
        }
        update();
    }
    Switch toggle(String title,boolean value){
        Switch v=new Switch(a);u.tintSwitch(v);v.setChecked(value);v.setText(title);v.setTextColor(FG);
        v.setThumbTintList(android.content.res.ColorStateList.valueOf(LIME));body.addView(v,-1,u.dp(46));return v;
    }
    void update(){
        if(screen.equals("goal"))setup.update();
        if(startButton!=null){
            String status=!a.ble.received?a.status:a.w.fresh(android.os.SystemClock.elapsedRealtime())?
                "蓝牙已连接 · "+a.w.status():"反馈中断";
            deviceStatus.setText(status+(coach.enabled&&!coach.ready?" · 暂无离线语音":""));
        }
        if(startButton!=null)startButton.setText(training.active()?"返回当前训练":!a.ble.active?"连接蓝牙":!a.ble.received?"正在连接…":automatic?"开始训练 · 自动调速":"开始训练 · 手动调速");
        if(screen.equals("live"))training.render();
    }
    boolean back(){
        if(screen.equals("live")){list();return true;}
        if(screen.equals("edit")){if(current!=null)detail(current);else list();return true;}
        if(screen.equals("detail")||screen.equals("goal")||screen.equals("summary")){list();return true;}
        return false;
    }
    void edit(Course c){
        draft=c;
        int offset=screen.equals("edit")?view.getScrollY():0;
        begin("edit");title(current!=null&&current.id.equals(c.id)?"编辑课程":"新建课程",this::back,"",null);
        nameField=input("课程名称",c.title,24);body.addView(nameField,-1,u.dp(54));
        u.note(body,duration(c)+"    ·    "+distance(c)+"    ·    "+c.parts.size()+" 段",LIME);
        if(!c.parts.isEmpty())body.addView(new ProfileChart(a,c,false),-1,u.dp(72));
        action("保存课程",()->{
            syncName();if(!c.valid()){toast("请填写名称并添加阶段，总时长不超过 4 小时");return;}
            store.save(c);group=1;filter=0;detail(c);
        });
        u.space(body,10);LinearLayout add=u.row(body,46);
        u.key(add,"＋ 添加阶段",14,CARD,LIME,()->stage(-1));
        u.key(add,"循环选段",14,CARD,LIME,this::loop);
        u.note(body,"点名称编辑，长按拖动或点箭头排序",DIM);
        for(int i=0;i<c.parts.size();i++){
            int slot=i;Course.Part p=c.parts.get(i);
            LinearLayout r=u.row(body,72);r.setBackground(u.surface(CARD,14,0));
            TextView title=u.label((i+1)+"  "+p.name+"\n"+Workout.clock(p.sec)+"  ·  "+Workout.km(p.speed)+" km/h",14,FG,false);
            title.setOnClickListener(v->stage(slot));
            title.setOnLongClickListener(v->v.startDragAndDrop(
                android.content.ClipData.newPlainText("stage","stage"),new View.DragShadowBuilder(v),p,0));
            r.setOnDragListener((v,e)->{
                if(!(e.getLocalState() instanceof Course.Part))return false;
                switch(e.getAction()){
                    case DragEvent.ACTION_DRAG_ENTERED:v.setAlpha(.55f);break;
                    case DragEvent.ACTION_DRAG_EXITED:
                    case DragEvent.ACTION_DRAG_ENDED:v.setAlpha(1f);break;
                    case DragEvent.ACTION_DROP:
                        v.setAlpha(1f);
                        int src=c.parts.indexOf(e.getLocalState());
                        if(src>=0&&src!=slot){
                            syncName();c.parts.add(slot,c.parts.remove(src));v.post(()->edit(c));
                        }
                        break;
                }
                return true;
            });
            u.flex(r,title,2);
            for(int delta:new int[]{-1,1}){
                TextView btn=u.label(delta<0?"↑":"↓",20,LIME,true);
                btn.setOnClickListener(v->{syncName();Collections.swap(c.parts,slot,slot+delta);edit(c);});
                u.enable(btn,i+delta>=0&&i+delta<c.parts.size());r.addView(btn,u.dp(42),-1);
            }
            TextView del=u.label("×",22,RED,false);del.setOnClickListener(v->{syncName();c.parts.remove(slot);edit(c);});
            r.addView(del,u.dp(44),-1);u.space(body,7);
        }
        view.post(()->view.scrollTo(0,offset));
    }
    EditText input(String hint,String value,int max){
        EditText v=new EditText(a);v.setHint(hint);v.setSingleLine();v.setText(value);
        v.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});return v;
    }
    void syncName(){draft.title=nameField.getText().toString().trim();}
    NumberPicker picker(LinearLayout row,int count,int selected,java.util.function.IntFunction<String> fmt){
        NumberPicker v=new NumberPicker(a);
        String[] items=new String[count];for(int i=0;i<count;i++)items[i]=fmt.apply(i);
        v.setMinValue(0);v.setMaxValue(count-1);v.setDisplayedValues(items);v.setValue(selected);
        v.setWrapSelectorWheel(false);v.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        u.flex(row,v,0);return v;
    }
    void stage(int index){
        syncName();
        if(index<0&&draft.parts.size()>=120){toast("最多 120 段");return;}
        Course.Part p=index<0?new Course.Part("快走",120,40):draft.parts.get(index);
        LinearLayout panel=u.column();EditText name=input("阶段名称",p.name,14);panel.addView(name);
        u.note(panel,"时长（分:秒）             速度 km/h",DIM);
        LinearLayout r=u.row(panel,148);
        NumberPicker time=picker(r,240,p.sec/15-1,i->Workout.clock((i+1)*15));
        NumberPicker speed=picker(r,23,(p.speed-10)/5,i->Workout.km(10+5*i));
        new AlertDialog.Builder(a).setTitle("训练阶段").setView(panel).setNegativeButton("取消",null)
            .setPositiveButton("保存",(d,i)->{
                String s=name.getText().toString().trim();
                Course.Part n=new Course.Part(s.isEmpty()?"训练":s,(time.getValue()+1)*15,10+5*speed.getValue());
                if(index<0)draft.parts.add(n);else draft.parts.set(index,n);
                edit(draft);
            }).show();
    }
    void loop(){
        syncName();int count=draft.parts.size();if(count==0){toast("请先添加阶段");return;}
        LinearLayout panel=u.column();u.note(panel,"起始段          结束段          总遍数",DIM);
        LinearLayout r=u.row(panel,150);
        NumberPicker from=picker(r,count,0,i->""+(i+1)),to=picker(r,count,count-1,i->""+(i+1)),times=picker(r,9,0,i->""+(i+2));
        new AlertDialog.Builder(a).setTitle("重复训练段").setView(panel).setNegativeButton("取消",null)
            .setPositiveButton("展开",(d,i)->{
                if(draft.repeat(from.getValue(),to.getValue(),times.getValue()+2))edit(draft);
                else toast("检查范围，最多 120 段、4 小时");
            }).show();
    }
}
