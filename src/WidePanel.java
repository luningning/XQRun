package local.xq.run;

import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import static local.xq.run.Ui.*;
import static local.xq.run.Workout.*;

/** A second presentation of the current foreground session. No device or timer ownership. */
final class WidePanel {
    final Main a;
    final Ui u;
    final Workout w;
    final Training training;
    final PanelState state=new PanelState();
    final View portrait;
    final LinearLayout head,panel,goalContent,goalBottom,speedCol,dataCol,deviceCol,top,hardware,courseBox,grid;
    final TextView heading,phase,link,lock,exit,back,primary,stop,plus,minus;
    final TextView daily,dailyCaption,goalValue,goalCaption,goalProgress,person,power,goalInfo;
    final TextView courseStage,countdown,next,courseTime;
    final TextView[] quick=new TextView[4],goalStats=new TextView[4];
    final HeartCard goalHeart,monitor;
    final Dial goalDial;
    final ProgressBar goalBar;
    final StageStrip bars;
    int layoutMode=-1;
    final OrientationEventListener sensor;
    boolean visible,foreground;
    Lesson current;
    int direction=2;
    long down;
    final Runnable unlock=new Runnable(){
        public void run(){
            if(!visible||!foreground||!lock.isPressed()||!state.canUnlock(SystemClock.uptimeMillis()-down))return;
            state.locked=false;lock.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);a.render();
        }
    };
    WidePanel(Main activity,View portrait){
        this.portrait=portrait;a=activity;u=a.ui;w=a.w;training=a.courses.training;
        panel=u.column();panel.setVisibility(View.GONE);panel.setBackgroundColor(BG);
        head=u.row(panel,42);
        back=button(head,"←",40,this::leave);
        heading=text(21,FG);heading.setGravity(Gravity.CENTER_VERTICAL);u.flex(head,heading,2);
        phase=text(13,LIME);u.flex(head,phase,2);
        link=button(head,"蓝牙",98,()->{if(!state.locked&&!a.ble.active)a.connection();else if(!state.locked)a.toast(a.home.state.getText().toString());});
        link.setTextColor(0xff81ccff);
        lock=button(head,"锁定",84,()->{if(!state.locked){state.locked=true;a.render();}});
        lock.setOnTouchListener((v,e)->{
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN&&state.locked){
                down=SystemClock.uptimeMillis();lock.postDelayed(unlock,2000);
            }
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||
                action==MotionEvent.ACTION_MOVE&&(e.getX()<0||e.getX()>v.getWidth()||e.getY()<0||e.getY()>v.getHeight())){
                lock.removeCallbacks(unlock);
                if(action==MotionEvent.ACTION_UP&&down!=0){down=0;v.setPressed(false);return true;}
                down=0;
            }
            return false;
        });
        exit=button(head,"竖屏",48,this::leave);
        back.setVisibility(View.GONE);
        ScrollView viewport=new ScrollView(a);
        viewport.setFillViewport(true);viewport.setVerticalScrollBarEnabled(false);
        grow(panel,viewport,1);
        goalContent=new LinearLayout(a){
            @Override protected void onMeasure(int width,int height){
                int safe=Math.max(u.dp(202),MeasureSpec.getSize(height));
                super.onMeasure(width,MeasureSpec.makeMeasureSpec(safe,MeasureSpec.EXACTLY));
            }
        };
        viewport.addView(goalContent,-1,-2);
        speedCol=col(goalContent,22);dataCol=col(goalContent,40);deviceCol=col(goalContent,38);
        card(speedCol);
        goalDial=new Dial(a);grow(speedCol,goalDial,6);
        goalInfo=text(12,DIM);grow(speedCol,goalInfo,1.5f);
        dailyCaption=text(14,DIM);grow(speedCol,dailyCaption,1.5f);
        daily=text(29,FG);grow(speedCol,daily,2.6f);
        View.OnClickListener toggle=v->{if(visible&&!state.locked)training.toggleTodayMetric();};
        daily.setOnClickListener(toggle);dailyCaption.setOnClickListener(toggle);
        top=u.column();card(top);grow(dataCol,top,4);
        LinearLayout headline=new LinearLayout(a);grow(top,headline,3);
        goalCaption=text(20,FG);u.flex(headline,goalCaption,1);
        goalValue=text(42,FG);u.flex(headline,goalValue,1);
        goalBar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
        goalBar.setMax(100);goalBar.setProgressTintList(android.content.res.ColorStateList.valueOf(LIME));
        top.addView(goalBar,-1,u.dp(8));goalProgress=text(14,DIM);grow(top,goalProgress,1.5f);
        courseBox=u.column();card(courseBox);grow(dataCol,courseBox,1);
        courseStage=text(19,BG);courseStage.setBackground(u.surface(LIME,9,0));grow(courseBox,courseStage,2);
        countdown=text(40,FG);grow(courseBox,countdown,3);
        next=text(16,FG);grow(courseBox,next,2);
        courseTime=text(14,DIM);grow(courseBox,courseTime,1.6f);
        bars=new StageStrip(a);grow(courseBox,bars,2.5f);
        grid=u.column();grow(dataCol,grid,5);
        String[] names={"本次距离","已用时间","实时配速","消耗热量"};
        for(int i=0;i<4;i+=2){
            u.space(grid,4);
            LinearLayout line=new LinearLayout(a);grow(grid,line,1);
            for(int k=i;k<i+2;k++){
                LinearLayout box=col(line,1);card(box);
                grow(box,textLabel(names[k],14),2);
                goalStats[k]=text(26,FG);grow(box,goalStats[k],3);
            }
        }
        goalHeart=new HeartCard(training);
        goalHeart.auto.setOnClickListener(v->{
            if(visible&&!state.locked&&current==training.lesson)training.toggleHeartAuto();
            goalHeart.render(SystemClock.elapsedRealtime(),state.locked);
        });
        deviceCol.addView(goalHeart,-1,-2);
        monitor=new HeartCard(training,true);deviceCol.addView(monitor,-1,-2);
        u.space(deviceCol,4);
        hardware=new LinearLayout(a);grow(deviceCol,hardware,1);
        LinearLayout humanBox=col(hardware,1),powerBox=col(hardware,1);card(humanBox);card(powerBox);
        grow(humanBox,textLabel("人体检测",13),2);grow(powerBox,textLabel("设备功率",13),2);
        person=text(23,LIME);power=text(23,FG);grow(humanBox,person,3);grow(powerBox,power,3);
        u.space(panel,8);
        goalBottom=u.row(panel,50);
        for(int i=0;i<4;i++){
            int k=i;
            quick[i]=key(goalBottom,"",21,CARD,FG,()->{
                if(state.locked||!visible)return;
                if(current==null)a.selectSpeed(w.presets[k]);
                else if(current.run!=null&&training.quick[k].isEnabled())training.quick[k].performClick();
            });
            quick[i].setOnLongClickListener(v->{if(!state.locked)a.editPreset(k);return true;});
        }
        minus=key(goalBottom,"−",21,CARD,FG,()->step(-1));
        plus=key(goalBottom,"+",21,CARD,FG,()->step(1));
        primary=key(goalBottom,"开始",21,LIME,BG,()->{
            if(!visible||!a.home.primary.isEnabled()||!canPrimary())return;
            if(state.locked&&(current==null?a.primaryAction()!=HOLD:!training.visible()||current.paused))return;
            a.primary();
        });
        stop=key(goalBottom,"停止",21,0xfff45059,FG,()->{if(visible&&a.home.stop.isEnabled())a.send(STOP);});
        for(TextView b:new TextView[]{minus,plus,primary,stop})
            ((LinearLayout.LayoutParams)b.getLayoutParams()).weight=1.6f;
        sensor=new OrientationEventListener(a){
            public void onOrientationChanged(int angle){
                if(!foreground||a.home.locked()||!eligible()||!a.hasWindowFocus()||a.home.detailsVisible())return;
                int to=state.rotation(angle);
                if(to!=0&&to!=direction)orient(to);
            }
        };
    }
    TextView text(int max,int color){
        TextView t=u.label("",max,color,true);t.setSingleLine();t.setHorizontallyScrolling(false);
        t.setAutoSizeTextTypeUniformWithConfiguration(9,max,1,android.util.TypedValue.COMPLEX_UNIT_DIP);
        return t;
    }
    TextView textLabel(String s,int max){TextView t=text(max,FG);t.setText(s);return t;}
    TextView button(LinearLayout row,String s,int width,Runnable action){
        TextView t=textLabel(s,14);t.setOnClickListener(v->action.run());row.addView(t,u.dp(width),-1);return t;
    }
    TextView key(LinearLayout row,String label,int max,int bg,int fg,Runnable action){
        TextView t=u.key(row,label,max,bg,fg,action);t.setSingleLine();t.setHorizontallyScrolling(false);
        t.setAutoSizeTextTypeUniformWithConfiguration(10,max,1,1);return t;
    }
    void card(View v){v.setBackground(u.surface(CARD,15,0));int p=u.dp(4);v.setPadding(p,p,p,p);}
    LinearLayout col(LinearLayout parent,float weight){
        LinearLayout l=u.column();LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,weight);
        lp.setMargins(u.dp(2),0,u.dp(2),0);parent.addView(l,lp);return l;
    }
    void grow(LinearLayout parent,View v,float weight){parent.addView(v,new LinearLayout.LayoutParams(-1,0,weight));}
    boolean eligible(){return a.tab==0&&!training.active()||training.visible()&&training.active();}
    void step(int sign){
        if(state.locked||!visible)return;
        if(current==null)a.step(sign*w.step);else training.adjust(sign*5);
    }
    boolean canPrimary(){
        return state.primaryAllowed(current==null?w.phase==RUN||w.phase==1:training.live()||current.sim,
            current==null?w.phase==PAUSE:current.paused);
    }
    void resume(){foreground=true;if(sensor.canDetectOrientation())sensor.enable();}
    void pause(){foreground=false;sensor.disable();lock.removeCallbacks(unlock);down=0;}
    void orient(int to){
        direction=to;
        a.setRequestedOrientation(to==2?ActivityInfo.SCREEN_ORIENTATION_PORTRAIT:
            to==1?ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE:ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE);
    }
    void enter(){
        if(!eligible())return;
        state.waitForPortrait=false;state.manual=true;orient(1);
    }
    void leave(){
        if(state.locked)return;
        state.exit();orient(2);
    }
    private void setColumns(int mode){
        if(mode==layoutMode)return;
        layoutMode=mode;
        boolean course=mode==1,timed=mode>=2;
        int[] weights=timed?new int[]{22,40,38}:new int[]{30,35,35};
        for(int i=0;i<3;i++){
            View v=goalContent.getChildAt(i);
            LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)v.getLayoutParams();
            lp.weight=weights[i];v.setLayoutParams(lp);
        }
        ((LinearLayout)grid.getParent()).removeView(grid);
        grow(course?deviceCol:dataCol,grid,5);
        panel.requestApplyInsets();
        top.setVisibility(timed?View.VISIBLE:View.GONE);
        courseBox.setVisibility(course?View.VISIBLE:View.GONE);
        hardware.setVisibility(course?View.GONE:View.VISIBLE);
        goalHeart.setVisibility(timed?View.VISIBLE:View.GONE);
        monitor.setVisibility(timed?View.GONE:View.VISIBLE);
        for(TextView b:quick)b.setVisibility(course?View.GONE:View.VISIBLE);
    }
    void render(long now){
        boolean enabled=eligible();
        if(!enabled&&direction!=2){state.locked=false;leave();}
        boolean landscape=enabled&&!a.home.locked()&&a.getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;
        if(landscape!=visible){
            visible=landscape;a.home.hideDetails();state.locked=false;down=0;lock.removeCallbacks(unlock);
            portrait.setVisibility(visible?View.GONE:View.VISIBLE);
            panel.setVisibility(visible?View.VISIBLE:View.GONE);a.layout.apply();
        }
        if(!visible)return;
        Lesson s=training.visible()?training.lesson:null;
        current=s;setColumns(PanelState.mode(s));
        boolean sim=s!=null&&s.sim,live=a.ble.received&&w.fresh(now);
        boolean paused=s!=null?s.paused:w.phase==PAUSE;
        boolean course=PanelState.mode(s)==1;
        boolean timed=s!=null&&s.run!=null;
        heading.setText(s==null?"自由跑":s.course.title);
        String status=sim?"模拟":!live?"等待反馈":w.status();
        if(s!=null&&!sim&&live&&w.error==0)status=paused?"已暂停":timed?w.status():s.manual>0?"本段手动":s.auto?"自动调速":"手动调速";
        if(timed&&s.run.stopping)status="等待停机反馈";
        if(!sim&&live&&w.error==0&&w.phase==Workout.STOPPING)status="停止中";
        phase.setText(status);phase.setTextColor(!sim&&(!live||w.error>0)?RED:LIME);
        link.setText(sim?"离线模拟":a.home.connection.getText());
        lock.setText(state.locked?"长按 2 秒解锁":"锁定");
        lock.setTextColor(state.locked?LIME:FG);u.enable(exit,!state.locked);u.enable(back,!state.locked);
        int v=sim?(paused?0:s.goal()):live?w.speed:-1;
        goalDial.update(v);
        int target=course?s.goal():live?w.desired():-1;
        String info="目标速度 "+km(target)+" km/h";
        if(!sim&&!live)info=a.ble.received?"数据中断 · 核对面板":a.status;
        else if(!sim&&(w.error>0||w.locked))info="异常 · 核对面板";
        else if(timed&&s.run.stopping)info="等待停机 · 核对面板";
        if(!sim&&live&&!w.message.isEmpty()&&(w.locked||w.error!=0))info=w.message;
        goalInfo.setText(info);goalInfo.setTextColor(!sim&&(!live||w.locked||w.error>0)?RED:FG);
        daily.setText(training.todayValueText());dailyCaption.setText(training.todayLabelText());
        if(timed){
            GoalRun g=s.run;
            goalCaption.setText(g.distance?"剩余距离":"剩余时间");goalValue.setText(g.left());
            int tint=u.color(FG,g.distance?MINT:GOLD);
            goalValue.setTextColor(tint);
            goalBar.setProgressTintList(android.content.res.ColorStateList.valueOf(u.glass?tint:LIME));
            goalBar.setProgress(g.percent(),u.motionAllowed());
            goalProgress.setText("目标 "+g.format(g.threshold)+"    "+g.percent()+"%");
            goalHeart.render(now,state.locked||sim);
        }else{
            monitor.setVisibility(sim?View.GONE:View.VISIBLE);
            if(!sim)monitor.render(now,true);
        }
        if(course){
            courseStage.setText("第 "+(s.index+1)+" / "+s.course.parts.size()+" 段 · "+s.part().name);
            countdown.setText("本段剩余  "+clock(s.remaining()));
            countdown.setTextColor(s.remaining()<=5?LIME:FG);
            next.setText(StageStrip.next(s));
            courseTime.setText(clock(s.elapsed/1000)+" / "+clock(s.course.seconds()));
            bars.bind(s);
        }
        daily.setTextColor(u.color(FG,a.prefs.getBoolean("todayTime",false)?GOLD:MINT));
        power.setTextColor(u.color(FG,GOLD));
        goalStats[0].setTextColor(u.color(FG,MINT));goalStats[1].setTextColor(u.color(FG,GOLD));
        goalStats[2].setTextColor(u.color(FG,PURPLE));goalStats[3].setTextColor(u.color(FG,ORANGE));
        person.setText(!live||w.person<0?"—":w.person==1?"在位":"未检测到");
        person.setTextColor(live&&w.person==1?LIME:DIM);
        power.setText(Records.power(live?w.watts:-1));
        goalStats[0].setText(sim?"—":w.metric(1,a.weight,live)+" km");
        goalStats[1].setText(clock((timed?s.run.ms:course?s.elapsed:w.activeMs)/1000));
        goalStats[2].setText(v>0?pace(v/10.)+" /km":"—");
        goalStats[3].setText(sim?"—":w.metric(2,a.weight,live)+" kcal");
        if(!course)for(int i=0;i<4;i++){
            int n=w.presets[i];TextView b=quick[i];
            b.setText(n%10==0?""+n/10:km(n));
            b.setTextColor(n==target?LIME:FG);
            u.enable(b,!state.locked&&(s==null||training.quick[i].isEnabled()));
        }
        int step=sim?5:w.step;
        minus.setText(s==null?a.home.minus.getText():"− "+Workout.km(step));
        plus.setText(s==null?a.home.plus.getText():"+ "+Workout.km(step));
        u.enable(minus,!state.locked&&(s==null?a.home.minus:training.minus).isEnabled());
        u.enable(plus,!state.locked&&(s==null?a.home.plus:training.plus).isEnabled());
        primary.setText(a.home.primary.getText());stop.setText(a.home.stop.getText());
        u.enable(primary,canPrimary()&&a.home.primary.isEnabled());u.enable(stop,a.home.stop.isEnabled());
    }
}
