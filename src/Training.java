package local.xq.run;

import android.os.SystemClock;
import android.widget.*;
import android.view.View;
import android.content.SharedPreferences;
import java.time.*;
import static local.xq.run.Ui.*;

/** One foreground session. Only real samples may advance the live timeline. */
final class Training {
    final Courses c;
    final Main a;
    final Ui u;
    final Workout w;
    Lesson lesson;
    private boolean started,needsSpeed,warned,waitingResume;
    private int kilometer;
    private String note="";
    private TextView stage,target,remaining,elapsed,next,mode,progress,status;
    private LinearLayout todayCard;
    private TextView todayValue,todayLabel;
    private HeartCard hrCard;
    private StageStrip strip;
    private TextView courseDistance,coursePace,courseCalories;
    HeartZones zones=new HeartZones();
    private boolean quickShown;
    private final SharedPreferences recovery;
    private boolean detached,recovered;
    private long checkpointAt;
    private int checkpointIndex=-1;
    final HeartAuto heartAuto=new HeartAuto();
    private int hrExpected=-1;

    TextView minus,plus;
    private Dial dial;
    private ProgressBar bar;
    Training(Courses owner){
        c=owner;a=c.a;u=c.u;w=a.w;
        recovery=a.getSharedPreferences("training-state",0);
        loadCheckpoint();
    }
    boolean active(){return lesson!=null&&!lesson.done;}
    boolean live(){return active()&&!lesson.sim;}
    boolean visible(){return a.tab==1&&c.screen.equals("live");}
    long now(){return SystemClock.elapsedRealtime();}
    boolean recoverable(){return active()&&!lesson.sim&&lesson.run==null;}
    boolean detached(){return detached;}
    boolean recovered(){return recovered;}
    private void loadCheckpoint(){
        String raw=recovery.getString("snapshot","");
        if(raw.isEmpty())return;
        try{
            lesson=TrainingSnapshot.decode(raw).restore(now());
            started=false;needsSpeed=false;waitingResume=false;detached=true;recovered=true;
            note="已恢复上次训练 · 已暂停 · 请核对跑带后继续";
        }catch(RuntimeException ex){
            lesson=null;recovery.edit().remove("snapshot").apply();
            android.util.Log.w("XQRun","training snapshot",ex);
        }
    }
    private void persistCheckpoint(boolean sync){
        if(!recoverable())return;
        try{
            String text=TrainingSnapshot.capture(lesson).encode();
            SharedPreferences.Editor e=recovery.edit().putString("snapshot",text);
            if(sync)e.commit();else e.apply();
        }catch(RuntimeException ex){android.util.Log.w("XQRun","training checkpoint",ex);}
    }
    void checkpoint(){
        if(!recoverable())return;
        long t=now();
        if(lesson.index==checkpointIndex&&t-checkpointAt<1000)return;
        checkpointAt=t;checkpointIndex=lesson.index;persistCheckpoint(false);
    }
    private void clearCheckpoint(){recovery.edit().remove("snapshot").commit();}
    void detach(String why){
        if(!recoverable())return;
        if(!detached){
            lesson.interrupt();started=false;needsSpeed=false;waitingResume=false;
            detached=true;recovered=true;note=why;c.coach.silence();
        }
        persistCheckpoint(true);
    }
    void reconnect(){
        if(!detached||!active())return;
        detached=false;recovered=true;
        note="已恢复上次训练 · 已暂停 · 请核对跑带后继续";
        a.select(1);a.render();
    }
    final TextView[] quick=new TextView[4];
    private String goalDevice;
    boolean changedGoalDevice(){
        return goalActive()&&!a.ble.boundAddress().equals(goalDevice);
    }
    boolean keepGoal(){
        return goalActive()&&started&&!lesson.run.stopping&&a.ble.boundAddress().equals(goalDevice);
    }
    void feedbackLost(String why){
        if(!keepGoal()){interrupt(why);return;}
        suspendHeart(why);needsSpeed=false;lesson.cancelAuto();
    }
    void startGoal(GoalRun g){
        if(active()||!a.inForeground())return;
        if(a.ble.active&&a.ble.received&&w.goalReady(now())&&w.target>g.speed){
            int retained=w.target;
            new android.app.AlertDialog.Builder(a).setTitle("确认跑带起始速度")
                .setMessage("设备保留了 "+Workout.km(retained)+" km/h，可能先按此速度启动，再调整到 "+Workout.km(g.speed)+" km/h。请核对面板。")
                .setNegativeButton("取消",null).setPositiveButton("确认开始",(dialog,i)->{
                    if(a.inForeground()&&!active()&&w.target==retained&&w.goalReady(now()))beginGoal(g);
                    else c.toast("设备状态已变化，请重新检查");
                }).show();
            return;
        }
        beginGoal(g);
    }
    private void beginGoal(GoalRun g){
        goalDevice=a.ble.boundAddress();
        Course single=new Course("target",g.title(),0);
        // Single manual stage. GoalRun owns completion, not the stage clock.
        single.parts.add(new Course.Part(g.title(),60,g.speed));
        start(single,1,true,g);
        if(active()&&lesson.run==g&&a.heart.fresh(now())){
            heartAuto.start(now());hrExpected=-1;render();
        }
    }
    void start(Course plan,int rate,boolean auto){start(plan,rate,auto,null);}
    void start(Course plan,int rate,boolean auto,GoalRun goal){
        if(active()){show();a.render();return;}
        if(rate==1){
            if(!a.ble.active){a.connection();return;}
            if(!a.ble.received||!(goal!=null?w.goalReady(now()):w.allowed(Workout.START,now()))){
                c.toast(goal==null?"等待蓝牙稳定、跑带待机且目标 1.0 km/h":
                    w.locked||w.error!=0?"控制已锁定或设备故障，请核对面板":
                    !w.fresh(now())?"等待蓝牙实时反馈":w.phase!=Workout.IDLE||w.speed!=0?"请等待跑带完全停止":
                    w.stable<3||w.pending!=0?"等待待机反馈稳定":"目标速度异常，请检查面板");return;
            }
        }else if(a.ble.active&&(!a.ble.received||!w.fresh(now())||w.phase!=Workout.IDLE||w.pending!=0)){
            c.toast("请先结束实际运动或断开设备再模拟");return;
        }
        heartAuto.cancel();hrExpected=-1;
        lesson=new Lesson(plan,rate,auto,now());lesson.run=goal;
        started=lesson.sim;needsSpeed=lesson.auto;waitingResume=false;warned=false;kilometer=0;
        detached=false;recovered=false;checkpointIndex=lesson.index;checkpointAt=now();
        note=lesson.sim?"模拟运行 · 不连接跑带":"等待设备启动";
        show();
        if(lesson.sim){announce();a.render();}
        else a.send(Workout.START);
        persistCheckpoint(true);
    }
    void show(){
        if(lesson==null)return;
        c.begin("live");
        c.title(lesson.course.title,lesson.run==null?null:c::list,"横屏",a.wide::enter);
        stage=u.label("",16,LIME,true);stage.setMaxLines(1);stage.setAutoSizeTextTypeUniformWithConfiguration(10,20,1,1);c.body.addView(stage,-1,u.dp(40));
        if(lesson.run!=null){
            stage.setTextSize(23);stage.setBackground(u.surface(CARD,12,0));
        }
        dial=new Dial(a);c.body.addView(dial,-1,u.dp(156));
        minus=a.home.minus;plus=a.home.plus;
        target=u.label("",15,FG,true);c.body.addView(target,-1,u.dp(28));
        u.space(c.body,12);
        quickShown=lesson.run!=null;hrCard=null;zones=new HeartZones();
        LinearLayout keys=u.row(c.body,quickShown?46:36);
        todayCard=null;todayValue=null;todayLabel=null;
        if(quickShown){
            for(int i=0;i<4;i++){
                int k=i;
                quick[i]=u.key(keys,"",17,CARD,FG,()->{
                    if(lesson.sim)lesson.override(w.presets[k]);else a.selectSpeed(w.presets[k]);
                    render();
                });
                quick[i].setOnLongClickListener(v->{a.editPreset(k);return true;});
            }
        }else{
            todayCard=keys;keys.setBackground(u.surface(CARD,12,0));
            todayValue=u.label("",16,FG,true);todayLabel=u.label("",12,DIM,false);
            u.flex(keys,todayLabel,0);u.flex(keys,todayValue,0);
            keys.setOnClickListener(v->toggleTodayMetric());
            showCourse();render();return;
        }
        if(lesson.run!=null){
            u.space(c.body,12);
            hrCard=new HeartCard(this);
            hrCard.auto.setOnClickListener(v->toggleHeartAuto());
            c.body.addView(hrCard,-1,-2);
        }
        u.space(c.body,10);
        LinearLayout time=u.row(c.body,66);
        remaining=u.label("",18,FG,true);elapsed=u.label("",18,FG,true);
        for(TextView v:new TextView[]{remaining,elapsed}){
            v.setBackground(u.surface(CARD,14,0));u.flex(time,v,4);
        }
        u.space(c.body,12);
        bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(1000);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(LIME));
        c.body.addView(bar,-1,u.dp(10));
        progress=u.label("",14,DIM,false);c.body.addView(progress,-1,u.dp(32));
        next=u.label("",15,FG,true);next.setBackground(u.surface(CARD,12,0));c.body.addView(next,-1,u.dp(50));
        mode=u.label("",14,LIME,true);c.body.addView(mode,-1,u.dp(40));
        status=u.label("",13,DIM,false);c.body.addView(status,-1,u.dp(46));
        render();
    }
    private TextView courseField(LinearLayout row,int size){
        TextView v=u.label("",size,FG,true);
        v.setMaxLines(2);v.setAutoSizeTextTypeUniformWithConfiguration(10,size,1,1);
        v.setBackground(u.surface(CARD,12,0));u.flex(row,v,2);return v;
    }
    private void showCourse(){
        u.space(c.body,6);
        LinearLayout recap=u.row(c.body,50);
        remaining=courseField(recap,20);next=courseField(recap,15);
        progress=u.label("",13,DIM,false);c.body.addView(progress,-1,u.dp(24));
        strip=new StageStrip(a);c.body.addView(strip,-1,u.dp(48));
        u.space(c.body,5);
        if(!lesson.sim){
            hrCard=new HeartCard(this,true);
            c.body.addView(hrCard,-1,-2);
        }
        u.space(c.body,5);
        LinearLayout first=u.row(c.body,54);
        courseDistance=courseField(first,19);elapsed=courseField(first,19);
        u.space(c.body,4);
        LinearLayout second=u.row(c.body,54);
        coursePace=courseField(second,19);courseCalories=courseField(second,19);
        mode=u.label("",13,LIME,true);c.body.addView(mode,-1,u.dp(25));
        status=u.label("",12,DIM,false);c.body.addView(status,-1,u.dp(32));
    }
    void render(){
        if(lesson==null||!c.screen.equals("live"))return;
        Lesson s=lesson;long t=now();
        if(s.run!=null){
            GoalRun g=s.run;
            stage.setText((g.distance?"剩余距离  ":"剩余时间  ")+g.left());
            dial.update(w.fresh(t)?w.speed:-1);
            target.setText("目标速度  "+Workout.km(needsSpeed?g.speed:w.desired())+" km/h");
            remaining.setText(Workout.clock(g.ms/1000)+"\n已用时间");
            elapsed.setText(Records.dist(g.meters)+" km\n已跑距离");
            bar.setProgress(g.percent()*10,u.motionAllowed());
            progress.setText("目标 "+g.format(g.threshold)+"   ·   已完成 "+g.percent()+"%");
            next.setText("配速 "+Workout.pace(w.fresh(t)?w.speed/10.:0)+"    均速 "+w.metric(3,a.weight,true)+" km/h");
            mode.setText("热量 "+w.metric(2,a.weight,true)+" kcal    设备功率 "+Records.power(w.fresh(t)?w.watts:-1));
            status.setText(g.stopping?(w.locked?"停止未确认，请使用实体停止键":"等待停机反馈 · 请核对面板"):!w.message.isEmpty()?w.message:note);
        }else{
        stage.setText("第 "+(s.index+1)+" / "+s.course.parts.size()+" 段   ·   "+s.part().name);
        dial.update(s.sim?(s.paused?0:s.goal()):w.fresh(t)?w.speed:-1);
        target.setText("目标速度  "+Workout.km(s.goal())+" km/h");
        remaining.setText(Workout.clock(s.remaining())+"\n本段剩余");
        elapsed.setText(Workout.clock(s.elapsed/1000)+"\n已用时间");
        boolean live=!s.sim&&w.fresh(t);
        remaining.setTextColor(s.remaining()<=5?LIME:FG);
        progress.setText(Workout.clock(s.elapsed/1000)+"  /  "+Workout.clock(s.course.seconds()));
        strip.bind(s);next.setText(StageStrip.next(s));
        courseDistance.setText("本次距离\n"+(s.sim?"—":w.metric(1,a.weight,live)+" km"));
        coursePace.setText("实时配速\n"+(live&&w.speed>0?Workout.pace(w.speed/10.)+" /km":"—"));
        courseCalories.setText("消耗热量\n"+(s.sim?"—":w.metric(2,a.weight,live)+" kcal"));
        mode.setText(s.sim?s.rate+"× 模拟  ·  不发送蓝牙指令":modeName(s)+"  ·  "+(w.fresh(t)?w.status():"无实时反馈"));
        String voice=c.coach.enabled&&!c.coach.ready?"  ·  缺少离线中文语音":"";
        status.setText((!s.sim&&!w.message.isEmpty()?w.message:note)+voice);
        }
        target.setTextColor(u.color(FG,LIME));
        remaining.setTextColor(u.color(FG,GOLD));elapsed.setTextColor(u.color(FG,s.run==null?GOLD:MINT));
        if(s.run==null){
            if(s.remaining()<=5)remaining.setTextColor(LIME);
            courseDistance.setTextColor(u.color(FG,MINT));coursePace.setTextColor(u.color(FG,PURPLE));
            courseCalories.setTextColor(u.color(FG,ORANGE));todayValue.setTextColor(u.color(FG,todayTime()?GOLD:MINT));
        }else stage.setTextColor(u.color(LIME,s.run.distance?MINT:GOLD));
        renderHeart(t);
        boolean tune=!s.paused&&(s.run==null||!s.run.stopping)&&(s.sim||w.canTune(t));
        if(quickShown){
            for(int i=0;i<4;i++){
                int v=w.presets[i];boolean selected=v==(s.sim?s.goal():w.desired());
                TextView key=quick[i];key.setText(Workout.km(v));
                if(key.isSelected()!=selected){
                    key.setSelected(selected);key.setBackground(u.surface(selected?LIME:CARD,14,0));key.setTextColor(selected?BG:FG);
                }
                u.enable(key,tune);
            }
        }else if(todayValue!=null){
            renderToday();
        }
        int base=s.sim?s.goal():w.desired();
        if(!visible())return;
        int step=s.sim?5:w.step;minus.setText("− "+Workout.km(step));plus.setText("+ "+Workout.km(step));u.enable(minus,tune&&base>=10+step);u.enable(plus,tune&&base<=120-step);
    }
    private String modeName(Lesson s){
        if(s.auto)return "分段自动调速";
        if(s.paused&&s.autoChoice)return "自动调速已暂停";
        return "手动调速";
    }
    DailyTotals.Day todayTotals(){
        LocalDate date=LocalDate.now();
        DailyTotals.Day stored=a.records.daily.get(date);
        DailyTotals.Day out=new DailyTotals.Day();out.add(stored.meters,stored.ms);
        History h=a.journal.h;
        if(h!=null&&h.start>0&&Instant.ofEpochMilli(h.start).atZone(ZoneId.systemDefault()).toLocalDate().equals(date))
            out.add(Math.max(0,h.meters),Math.max(0,h.active));
        return out;
    }
    private boolean todayTime(){return a.prefs.getBoolean("todayTime",false);}
    String todayValueText(){
        DailyTotals.Day d=todayTotals();
        return todayTime()?DurationText.format(d.ms):Records.dist(d.meters)+" km";
    }
    String todayLabelText(){return todayTime()?"本日累计时间":"本日累计距离";}
    void toggleTodayMetric(){
        a.prefs.edit().putBoolean("todayTime",!todayTime()).apply();
        a.render();
    }
    private void renderToday(){
        DailyTotals.Day d=todayTotals();boolean time=todayTime();
        todayValue.setText(time?DurationText.format(d.ms):Records.dist(d.meters)+" km");
        todayLabel.setText((time?"本日累计时间":"本日累计距离")+" · 点按切换");
        todayCard.setContentDescription((time?"本日累计时间 ":"本日累计距离 ")+todayValue.getText()+"，点按切换");
    }
    private void renderHeart(long t){
        if(hrCard!=null&&lesson!=null&&!lesson.sim)hrCard.render(t,false);
    }
    Switch heartSwitch(){
        Switch control=new Switch(a);
        control.setText("自动调速");control.setTextColor(FG);control.setTextSize(13);
        control.setSwitchPadding(u.dp(6));
        control.setThumbTintList(new android.content.res.ColorStateList(
            new int[][]{{android.R.attr.state_checked},{}},new int[]{LIME,DIM}));
        return control;
    }
    void syncHeartSwitch(Switch control,long t,boolean blocked){
        boolean available=lesson!=null&&lesson.run!=null&&!lesson.sim&&!lesson.paused
            &&!lesson.run.stopping&&a.heart.fresh(t)&&w.fresh(t)&&!w.locked&&w.error==0;
        control.setChecked(heartAuto.wanted());
        control.setText(heartAuto.wanted()&&(!available||!heartAuto.enabled())?"心率调速 · 待恢复":"心率自动调速");
        u.enable(control,(available||heartAuto.wanted())&&!blocked);

    }
    void toggleHeartAuto(){
        if(!active()||lesson.run==null||lesson.sim||!visible()||!a.inForeground())return;
        long t=now();
        if(heartAuto.wanted()){cancelHeartAuto("心率自动调速已关闭");render();return;}
        if(!a.heart.fresh(t)){a.toast("未连接心率设备或没有有效心率");render();return;}
        if(lesson.paused||lesson.run.stopping||!w.fresh(t)||w.locked||w.error!=0){a.toast("等待实时反馈后再开启");render();return;}
        heartAuto.start(t);hrExpected=w.pending==0&&!lesson.auto?w.target:-1;
        note="心率自动调速已开启";render();
    }
    void suspendHeart(String why){
        heartAuto.suspend();hrExpected=-1;
        if(why!=null)note=why;
    }
    void cancelHeartAuto(String why){
        if(!heartAuto.wanted()){hrExpected=-1;return;}
        heartAuto.cancel();hrExpected=-1;if(why!=null&&!why.isEmpty())note=why;
    }
    boolean heartAutoEnabled(){return heartAuto.enabled();}
    private void heartTick(long t){
        if(!heartAuto.wanted()||!goalActive()||lesson.run.stopping)return;
        if(!a.inForeground()||!visible()||lesson.paused||!a.ble.active||!a.ble.received||
            !a.heart.fresh(t)||!w.fresh(t)||w.error!=0||w.locked||!a.ble.boundAddress().equals(goalDevice)){
            suspendHeart(null);return;
        }
        if(!heartAuto.enabled()){
            if(heartAuto.restore(w,t,started&&!needsSpeed&&!waitingResume)){
                hrExpected=w.target;note="心率自动调速已恢复 · 重新采集心率";
            }
            return;
        }
        if(!started){
            if(w.phase==Workout.PAUSE)suspendHeart("已退出心率自动调速");
            return;
        }
        if(w.pending<0){suspendHeart("已退出心率自动调速");return;}
        if(w.pending>0||(lesson.auto&&needsSpeed))return;
        if(w.phase==Workout.STOPPING){cancelHeartAuto("跑步机停止中，已退出心率自动调速");return;}
        if(w.phase==1)return;
        if(w.phase!=Workout.RUN){suspendHeart("已退出心率自动调速");return;}
        if(w.speed!=w.target||w.stable<2)return;
        if(hrExpected<0){hrExpected=w.target;return;}
        if(w.target!=hrExpected){
            hrExpected=w.target;heartAuto.rearm(t);note="已手动调速至 "+Workout.km(w.target)+" · 心率自动调速继续";
            return;
        }
        int max=a.prefs.getInt("hrMaxSpeed",HeartAuto.DEFAULT_MAX_SPEED);
        int low=a.prefs.getInt("hrLow",HeartAuto.DEFAULT_LOW),high=a.prefs.getInt("hrHigh",HeartAuto.DEFAULT_HIGH);
        int step=a.prefs.getInt("hrStep",HeartAuto.DEFAULT_STEP);
        int next=heartAuto.evaluate(t,a.heart,w.target,max,low,high,step);
        if(next>0&&w.hrTarget(next,step,t)){hrExpected=next;a.write(next);}
    }
    void controls(){
        if(!active())return;
        if(goalActive()&&!a.ble.active){
            a.home.primary.setText("重新连接");u.enable(a.home.primary,true);
            a.home.stop.setText("结束记录");u.enable(a.home.stop,true);return;
        }
        if(lesson.run!=null&&lesson.run.stopping){
            a.home.primary.setText("等待停机");u.enable(a.home.primary,false);return;
        }
        if(detached){
            a.home.primary.setText(a.ble.active?"正在连接…":"连接设备");u.enable(a.home.primary,!a.ble.active);
            a.home.stop.setText("结束训练");u.enable(a.home.stop,true);
            return;
        }
        if(!visible()){
            a.home.primary.setText("返回训练");u.enable(a.home.primary,true);
        }else if(recovered&&lesson.run==null){
            long t=now();
            if(w.fresh(t)&&w.phase==Workout.IDLE&&w.speed==0){
                boolean can=w.allowed(Workout.START,t);
                a.home.primary.setText(can?"重新开始本课程":"等待开始条件");u.enable(a.home.primary,can);
            }else if(w.allowed(Workout.RESUME,t)){
                a.home.primary.setText("继续训练");u.enable(a.home.primary,true);
            }else if(w.canTune(t)){
                a.home.primary.setText("接管训练");u.enable(a.home.primary,true);
            }else{
                a.home.primary.setText("等待实时反馈");u.enable(a.home.primary,false);
            }
            a.home.stop.setText("结束训练");u.enable(a.home.stop,true);
            return;
        }else{
            boolean resume=lesson.paused;
            a.home.primary.setText(resume?"继续训练":"暂停");
            u.enable(a.home.primary,lesson.sim||(resume?
                (w.allowed(Workout.RESUME,now())||w.canTune(now())):w.allowed(Workout.HOLD,now())));
        }
        if(lesson.sim){
            a.home.stop.setText("结束模拟");u.enable(a.home.stop,true);
        }
    }
    void primary(){
        if(!active())return;
        if(goalActive()&&!a.ble.active){a.connection();return;}
        if(detached){
            if(!a.ble.active)a.connection();
            else if(a.ble.received&&w.fresh(now()))reconnect();
            return;
        }
        if(!visible()){a.select(1);show();return;}
        long t=now();
        if(recovered&&lesson.run==null&&lesson.paused&&w.fresh(t)&&w.allowed(Workout.START,t)){
            restartRecovered();return;
        }
        if(lesson.paused){
            if(lesson.sim){lesson.resume(t);note="模拟中";}
            else if(w.allowed(Workout.RESUME,t)){
                waitingResume=true;note=lesson.autoChoice?"等待恢复 · 将恢复自动调速":"等待恢复";a.send(Workout.RESUME);
            }else if(w.canTune(t)){
                if(!lesson.autoTargetValid(w.target,w.pending))lesson.cancelAuto();
                lesson.resume(t);needsSpeed=lesson.auto;recovered=false;
                note=lesson.auto?"继续训练 · 自动调速":"继续训练 · 手动调速";
                persistCheckpoint(true);
            }
        }else{
            suspendHeart(null);lesson.pause();needsSpeed=false;note="已暂停";c.coach.silence();
            if(!lesson.sim)a.send(Workout.HOLD);
            persistCheckpoint(true);
        }
    }
    private void restartRecovered(){
        Course plan=lesson.course;boolean auto=lesson.autoChoice;
        clearCheckpoint();
        lesson=null;detached=false;recovered=false;waitingResume=false;needsSpeed=false;started=false;warned=false;
        start(plan,1,auto);
    }
    void adjust(int delta){
        if(!active()||lesson.paused)return;
        if(lesson.sim)lesson.override(lesson.goal()+delta);
        else a.step(delta<0?-w.step:w.step);
        render();
    }
    void manual(int value){
        if(!live()||value<=0)return;
        boolean keep=heartAuto.enabled();
        lesson.override(value);needsSpeed=false;
        note=keep?"手动调整至 "+Workout.km(value)+" · 心率自动调速继续":"本段手动调整至 "+Workout.km(value);
        if(keep){hrExpected=value;heartAuto.rearm(now());}
        persistCheckpoint(true);
    }
    void interrupt(String why){
        if(!active()||detached)return;
        suspendHeart(null);
        lesson.interrupt();needsSpeed=false;waitingResume=false;note=why;
        c.coach.silence();
        persistCheckpoint(true);
    }
    void end(String why){
        if(lesson==null)return;
        heartAuto.cancel();hrExpected=-1;
        lesson.done=true;needsSpeed=false;waitingResume=false;
        detached=false;recovered=false;clearCheckpoint();
        c.coach.silence();
        if(c.screen.equals("live")){
            c.begin("summary");c.title("训练摘要",c::list,"",null);
            if(lesson.run!=null&&lesson.run.reached()&&GoalRun.stopped(w.phase,w.speed)){
                TextView done=u.label("✓  目标完成",25,LIME,true);
                c.body.addView(done,-1,u.dp(60));if(u.motionAllowed()){done.setAlpha(0);done.setTranslationY(u.dp(10));
                done.animate().alpha(1).translationY(0).setDuration(600).start();}
            }
            if(lesson.run!=null)u.card(c.body,lesson.course.title,why+"\n"+lesson.run.summary()+"\n"+Workout.clock(lesson.run.ms/1000)+"   ·   "+Records.dist(lesson.run.meters)+" km");
            else u.card(c.body,lesson.course.title,why+"\n已用时间  "+Workout.clock(lesson.elapsed/1000)+"    ·    第 "+(lesson.index+1)+" 段");
            if(!lesson.sim&&!GoalRun.stopped(w.phase,w.speed))u.note(c.body,"请核对跑带和实体面板。结束课程不代表跑带已经停止。",RED);
            c.action("查看课程",c::list);
        }else if(c.screen.equals("list"))c.list();
        c.toast(why);
    }
    void tick(long t){
        if(!active())return;
        if(detached)return;
        if(lesson.run!=null)heartTick(t);
        if(lesson.sim){advance(t,true);return;}
        if(!w.fresh(t)||w.error!=0||w.locked){
            if(!lesson.paused||lesson.auto)feedbackLost("反馈异常，调速暂停，请检查面板");
        }
    }
    boolean goalActive(){return live()&&lesson.run!=null;}
    void stopping(){
        cancelHeartAuto(null);lesson.run.stopping=true;needsSpeed=false;lesson.cancelAuto();waitingResume=false;
    }
    void checkGoal(long t){
        if(!goalActive())return;
        GoalRun g=lesson.run;
        if(GoalRun.stopped(w.phase,w.speed)){
            if(g.started||g.stopping||w.pending!=Workout.START)end(g.reached()?"已达标 · 已停机":"设备已停止");
            return;
        }
        if(!g.started&&(w.phase!=Workout.RUN||w.speed<=0))return;
        if(g.started&&w.activeMs<g.ms){end("设备计时重置，目标跑已中断");return;}
        if(g.update(w.activeMs,w.meters)){
            stopping();a.send(Workout.STOP);c.coach.say(g.prompt());return;
        }
        if(!g.stopping&&w.phase==Workout.RUN){
            String speech=g.prompt();if(!speech.isEmpty())c.coach.say(speech);
        }
    }
    void onFrame(long t){
        if(detached)return;
        if(goalActive()&&lesson.run.stopping)return;
        if(!live())return;
        if(!w.fresh(now())||w.error!=0||w.locked){feedbackLost("数据异常，请检查面板");return;}
        if(w.phase==Workout.IDLE&&w.speed==0&&w.pending!=Workout.START){
            if(recovered&&lesson.run==null&&lesson.paused)return;
            end("设备已停止");return;
        }
        if(w.phase==Workout.PAUSE&&w.pending!=Workout.RESUME){
            suspendHeart(null);lesson.pause();needsSpeed=false;if(!recovered)note="已暂停";return;
        }
        if(waitingResume&&w.phase==Workout.RUN&&w.pending==0){
            waitingResume=false;
            if(!lesson.autoTargetValid(w.target,w.pending))lesson.cancelAuto();
            lesson.resume(t);needsSpeed=lesson.auto;recovered=false;
            note=lesson.auto?"继续训练 · 自动调速":"继续训练 · 手动调速";
            persistCheckpoint(true);
        }
        if(lesson.paused)return;
        if(w.phase==Workout.RUN&&w.speed>0&&!started&&w.pending==0){
            started=true;lesson.last=t;if(lesson.run==null)announce();else{note="目标跑进行中";c.coach.say(lesson.run.title()+"开始");}
        }
        if(!started)return;
        
        if(w.phase==Workout.STOPPING){
            interrupt("跑步机停止中，训练已暂停 · 请等待停机确认");return;
        }
        if(w.phase!=Workout.RUN&&w.phase!=1){
            interrupt("设备状态变化，请检查跑步机");return;
        }
        if(w.pending==0&&(w.phase==1||(lesson.auto&&!needsSpeed&&w.target!=lesson.goal()))){
            lesson.cancelAuto();needsSpeed=false;
            note=heartAuto.enabled()?"手动调速 · 心率自动调速继续":"面板变速，已切换手动";
        }
        if(lesson.auto&&needsSpeed&&w.phase==Workout.RUN&&w.canTune(t)&&w.stable>=2&&w.pending==0&&w.speed==w.target){
            if(w.target!=lesson.goal()){
                if(!w.courseTarget(lesson.goal(),now())){interrupt("反馈已过期，请检查设备");return;}
                a.write(lesson.goal());
                if(w.locked){interrupt("调速失败，请核对面板");return;}
            }
            needsSpeed=false;
        }
        if(lesson.run!=null){
            if(!needsSpeed)lesson.auto=false;
            heartTick(t);
            return;
        }
        advance(t,w.phase==Workout.RUN&&w.speed>0&&(!lesson.auto||(!needsSpeed&&w.pending==0)));
    }
    private void announce(){
        String text="第 "+(lesson.index+1)+" 段，"+lesson.part().name+"，目标每小时 "+Workout.km(lesson.goal())+" 公里";
        note=lesson.sim?"模拟中":lesson.auto?"等待目标速度":"请按提示手动调速";
        c.coach.say(text);
    }
    private void advance(long t,boolean running){
        int before=lesson.index;
        lesson.advance(t,running);
        if(lesson.done){
            boolean sim=lesson.sim;
            end(sim?"模拟完成":"课程完成，已请求停止");
            if(!sim)a.send(Workout.STOP);
            c.coach.say("课程完成");return;
        }
        if(before!=lesson.index){
            needsSpeed=lesson.auto;warned=false;announce();
        }else if(!lesson.sim&&running&&lesson.remaining()<=10&&!warned){
            warned=true;
            if(lesson.index+1<lesson.course.parts.size()){
                Course.Part p=lesson.course.parts.get(lesson.index+1);
                c.coach.say("十秒后，"+p.name+"，目标每小时 "+Workout.km(p.speed)+" 公里");
            }else c.coach.say("十秒后课程结束");
        }else if(!lesson.sim&&running&&a.progressUnit()>kilometer){
            kilometer=a.progressUnit();c.coach.say(a.progressText(kilometer));
        }
        if(running&&!lesson.sim&&lesson.auto&&!needsSpeed&&lesson.manual==0)note="按课程速度运行中";
    }
}
