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
    final LinearLayout panel,tiles,courseBox,todayWideBox;
    final ScrollView goalScroll;
    final LinearLayout goalTiles,goalHeart;
    final LinearLayout[] quickRows=new LinearLayout[2];
    final Dial dial;
    final TextView heading,phase,link,lock,exit,back,caption,big,progress,next,courseTime,goal,primary,stop,plus,minus;
    final TextView quickTitle,todayWideValue,todayWideLabel,todayWideHint;
    final TextView goalHeartValue,goalHeartNote;
    final TextView[] quick=new TextView[4],stats=new TextView[4],labels=new TextView[4];
    final TextView[] goalStats=new TextView[4],goalLabels=new TextView[4];
    final ProgressBar bar;
    final Bars bars;
    final OrientationEventListener sensor;
    boolean visible,foreground,details;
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
        panel.setPadding(u.dp(6),0,u.dp(6),u.dp(6));
        LinearLayout head=u.row(panel,42);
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
        LinearLayout content=new LinearLayout(a);grow(panel,content,1);
        LinearLayout left=col(content,38),mid=col(content,34),right=col(content,28);
        dial=new Dial(a);grow(left,dial,1);
        goal=text(16,FG);left.addView(goal,-1,u.dp(28));
        LinearLayout hero=u.column();card(hero);grow(mid,hero,46);
        caption=text(14,FG);grow(hero,caption,3);
        big=text(55,LIME);grow(hero,big,7);
        bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);bar.setProgressTintList(android.content.res.ColorStateList.valueOf(LIME));
        hero.addView(bar,-1,u.dp(6));progress=text(13,DIM);grow(hero,progress,3);
        u.space(mid,5);
        tiles=u.column();grow(mid,tiles,54);
        for(int i=0;i<2;i++){
            LinearLayout row=new LinearLayout(a);grow(tiles,row,1);
            for(int j=0;j<2;j++){
                int k=i*2+j;
                LinearLayout box=col(row,1);card(box);
                stats[k]=text(24,FG);labels[k]=text(12,DIM);
                grow(box,stats[k],6);grow(box,labels[k],4);
            }
            if(i==0)u.space(tiles,5);
        }
        goalScroll=new ScrollView(a);goalScroll.setVerticalScrollBarEnabled(false);goalScroll.setVisibility(View.GONE);
        grow(mid,goalScroll,54);
        goalTiles=u.column();goalScroll.addView(goalTiles,new ScrollView.LayoutParams(-1,-2));
        goalHeart=u.column();goalHeart.setGravity(Gravity.CENTER);card(goalHeart);
        goalHeartValue=text(38,0xffff6b81);goalHeartNote=text(13,LIME);
        goalHeart.addView(goalHeartValue,-1,u.dp(44));goalHeart.addView(goalHeartNote,-1,u.dp(24));
        goalTiles.addView(goalHeart,-1,u.dp(80));
        u.space(goalTiles,5);
        for(int i=0;i<2;i++){
            LinearLayout row=new LinearLayout(a);goalTiles.addView(row,-1,u.dp(60));
            for(int j=0;j<2;j++){
                int k=i*2+j;
                LinearLayout box=col(row,1);card(box);
                goalStats[k]=text(24,FG);goalLabels[k]=text(12,DIM);
                grow(box,goalStats[k],6);grow(box,goalLabels[k],4);
            }
            if(i==0)u.space(goalTiles,5);
        }
        courseBox=u.column();grow(mid,courseBox,54);
        next=text(15,FG);card(next);grow(courseBox,next,35);
        u.space(courseBox,5);
        LinearLayout timeline=u.column();card(timeline);grow(courseBox,timeline,65);
        courseTime=text(13,FG);grow(timeline,courseTime,4);
        bars=new Bars();grow(timeline,bars,6);
        mid.setOnClickListener(v->{if(!state.locked&&PanelState.mode(current)==1){details=!details;a.render();}});
        card(right);quickTitle=textLabel("快捷速度   km/h",14);right.addView(quickTitle,-1,u.dp(25));
        for(int i=0;i<2;i++){
            LinearLayout row=new LinearLayout(a);quickRows[i]=row;grow(right,row,1);
            for(int j=0;j<2;j++){
                int k=i*2+j;
                quick[k]=key(row,"",33,BG,FG,()->{
                    if(state.locked||!visible)return;
                    if(current==null)a.selectSpeed(w.presets[k]);
                    else if(training.quick[k]!=null)training.quick[k].performClick();
                });
                quick[k].setOnLongClickListener(v->{if(!state.locked)a.editPreset(k);return true;});
            }
            u.space(right,5);
        }
        todayWideBox=u.column();todayWideBox.setGravity(Gravity.CENTER);todayWideBox.setVisibility(View.GONE);
        todayWideValue=u.label("",26,FG,true);todayWideValue.setSingleLine(true);
        todayWideValue.setAutoSizeTextTypeUniformWithConfiguration(12,26,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        todayWideLabel=u.label("",11,DIM,false);todayWideHint=u.label("点按切换",10,DIM,false);
        todayWideBox.addView(todayWideValue,-1,u.dp(38));
        todayWideBox.addView(todayWideLabel,-1,u.dp(20));
        todayWideBox.addView(todayWideHint,-1,u.dp(16));
        todayWideBox.setOnClickListener(v->{
            if(!visible||current==null||PanelState.mode(current)!=1)return;
            training.toggleTodayMetric();
        });
        grow(right,todayWideBox,2.8f);
        LinearLayout speed=new LinearLayout(a);grow(right,speed,.8f);
        minus=key(speed,"−",20,LINE,FG,()->step(-1));
        plus=key(speed,"+",20,LINE,FG,()->step(1));
        u.space(panel,7);
        LinearLayout controls=u.row(panel,54);
        primary=key(controls,"开始",24,LIME,BG,()->{
            if(!visible||!a.home.primary.isEnabled()||!canPrimary())return;
            if(state.locked&&(current==null?a.primaryAction()!=HOLD:!training.visible()||current.paused))return;
            a.primary();
        });
        stop=key(controls,"■ 停止",24,0xfff45059,FG,()->{if(visible&&a.home.stop.isEnabled())a.send(STOP);});
        sensor=new OrientationEventListener(a){
            public void onOrientationChanged(int angle){
                if(!foreground||!eligible()||!a.hasWindowFocus()||a.home.detailsVisible())return;
                int to=state.rotation(angle);
                if(to!=0&&to!=direction)orient(to);
            }
        };
    }
    TextView text(int max,int color){
        TextView t=u.label("",max,color,true);t.setSingleLine();
        t.setAutoSizeTextTypeUniformWithConfiguration(9,max,1,android.util.TypedValue.COMPLEX_UNIT_DIP);
        return t;
    }
    TextView textLabel(String s,int max){TextView t=text(max,FG);t.setText(s);return t;}
    TextView button(LinearLayout row,String s,int width,Runnable action){
        TextView t=textLabel(s,14);t.setOnClickListener(v->action.run());row.addView(t,u.dp(width),-1);return t;
    }
    TextView key(LinearLayout row,String label,int max,int bg,int fg,Runnable action){
        TextView t=u.key(row,label,max,bg,fg,action);t.setSingleLine();
        t.setAutoSizeTextTypeUniformWithConfiguration(10,max,1,1);return t;
    }
    void card(View v){v.setBackground(u.surface(CARD,13,0));int p=u.dp(4);v.setPadding(p,p,p,p);}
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
    void chrome(){
        View decor=a.getWindow().getDecorView();
        if(android.os.Build.VERSION.SDK_INT>=30){
            WindowInsetsController insets=decor.getWindowInsetsController();
            if(insets!=null){
                if(visible){
                    insets.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    insets.hide(WindowInsets.Type.systemBars());
                }else insets.show(WindowInsets.Type.systemBars());
                return;
            }
        }
        decor.setSystemUiVisibility(visible?View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY:View.SYSTEM_UI_FLAG_VISIBLE);
    }
    void render(long now){
        boolean enabled=eligible();
        if(!enabled&&direction!=2){state.locked=false;leave();}
        boolean landscape=enabled&&a.getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;
        if(landscape!=visible){
            visible=landscape;a.home.hideDetails();state.locked=false;down=0;lock.removeCallbacks(unlock);
            portrait.setVisibility(visible?View.GONE:View.VISIBLE);
            panel.setVisibility(visible?View.VISIBLE:View.GONE);chrome();
        }
        if(!visible)return;
        Lesson s=training.visible()?training.lesson:null;
        if(current!=s){current=s;details=false;bars.invalidate();}
        boolean sim=s!=null&&s.sim,live=a.ble.received&&w.fresh(now);
        boolean paused=s!=null?s.paused:w.phase==PAUSE;
        boolean course=PanelState.mode(s)==1;
        boolean timed=s!=null&&s.run!=null;
        heading.setText(s==null?"自由跑":s.course.title);
        String status=sim?"模拟":!live?"等待反馈":w.status();
        if(s!=null&&!sim&&live&&w.error==0)status=paused?"已暂停":timed?"目标跑":s.manual>0?"本段手动":s.auto?"自动调速":"手动调速";
        if(timed&&s.run.stopping)status="等待停机反馈";
        if(!sim&&live&&w.error==0&&w.phase==Workout.STOPPING)status="停止中";
        phase.setText(status);phase.setTextColor(!sim&&(!live||w.error>0)?RED:LIME);
        link.setText(sim?"离线模拟":a.home.connection.getText());
        lock.setText(state.locked?"长按 2 秒解锁":"锁定");
        lock.setTextColor(state.locked?LIME:FG);u.enable(exit,!state.locked);u.enable(back,!state.locked);
        int v=sim?(paused?0:s.goal()):live?w.speed:-1;
        dial.update(v);
        int target=course?s.goal():live?w.desired():-1;
        String info="目标速度 "+km(target)+" km/h";
        if(!sim&&!live)info=a.ble.received?"数据中断 · 请核对面板":a.status;
        else if(!sim&&w.error>0)info="故障 "+w.error+" · 请核对面板";
        else if(!sim&&!w.message.isEmpty())info=w.message;
        else if(timed&&s.run.stopping)info="等待停机反馈 · 请核对面板";
        goal.setText(info);goal.setTextColor(!sim&&(!live||w.locked||w.error>0)?RED:FG);
        bar.setVisibility(timed?View.VISIBLE:View.GONE);
        progress.setVisibility(timed?View.VISIBLE:View.GONE);
        tiles.setVisibility((course&&!details)||timed?View.GONE:View.VISIBLE);
        courseBox.setVisibility(course&&!details?View.VISIBLE:View.GONE);
        goalScroll.setVisibility(timed?View.VISIBLE:View.GONE);
        quickTitle.setVisibility(course?View.GONE:View.VISIBLE);
        for(LinearLayout row:quickRows)row.setVisibility(course?View.GONE:View.VISIBLE);
        todayWideBox.setVisibility(course?View.VISIBLE:View.GONE);
        if(course){
            caption.setText("第 "+(s.index+1)+" / "+s.course.parts.size()+" 段 · "+s.part().name+" · 本段剩余");
            big.setText(clock(s.remaining()));
            if(s.index+1<s.course.parts.size()){
                Course.Part p=s.course.parts.get(s.index+1);
                next.setText("下一段  "+p.name+"   "+km(p.speed)+" km/h");
            }else next.setText("最后一段");
            next.setTextColor(s.remaining()<=10?LIME:FG);
            courseTime.setText("课程进度   "+clock(s.elapsed/1000)+" / "+clock(s.course.seconds()));
            bars.invalidate();
            todayWideValue.setText(training.todayValueText());todayWideLabel.setText(training.todayLabelText());
            todayWideBox.setContentDescription(training.todayLabelText()+" "+training.todayValueText()+"，点按切换");
        }else if(timed){
            GoalRun g=s.run;
            caption.setText(g.distance?"剩余距离":"剩余时间");big.setText(g.left());
            bar.setProgress(g.percent()*10);progress.setText("目标 "+g.format(g.threshold)+"    "+g.percent()+"%");
            int hb=a.heart.value(now);
            if(hb>=0){
                int low=a.prefs.getInt("hrLow",HeartAuto.DEFAULT_LOW),high=a.prefs.getInt("hrHigh",HeartAuto.DEFAULT_HIGH);
                boolean lowHr=hb<low,highHr=hb>high;
                goalHeartValue.setText("♥ "+hb+" bpm");goalHeartValue.setTextColor(0xffff6b81);
                goalHeartNote.setText("实时心率 · "+(lowHr?"低于下限":highHr?"高于上限":"区间内"));
                goalHeartNote.setTextColor(highHr?RED:lowHr?0xffffb84d:LIME);
                goalHeart.setContentDescription("实时心率 "+hb+" 次每分钟，"+(lowHr?"低于下限":highHr?"高于上限":"区间内"));
            }else{
                goalHeartValue.setText("♥ — bpm");goalHeartValue.setTextColor(DIM);
                goalHeartNote.setText(a.heartSensor.connected?"等待心率数据":"未连接心率设备");goalHeartNote.setTextColor(DIM);
                goalHeart.setContentDescription(goalHeartNote.getText().toString());
            }
        }else{
            caption.setText("已跑距离");big.setText(w.metric(1,a.weight,live)+" km");
        }
        metric(0,course?"已跑距离":"已用时间",course?(sim?"—":w.metric(1,a.weight,live)+" km"):clock(w.activeMs/1000));
        metric(1,timed?"已跑距离":"实时配速",timed?w.metric(1,a.weight,live)+" km":pace(v/10.));
        metric(2,timed?"实时配速":"估算热量",timed?pace(v/10.):sim||a.weight<=0?"—":w.metric(2,a.weight,live)+" kcal");
        metric(3,"设备功率",Records.power(live&&!sim?w.watts:-1));
        if(timed){
            goalStats[0].setText(clock(w.activeMs/1000));goalLabels[0].setText("已用时间");
            goalStats[1].setText(w.metric(1,a.weight,live)+" km");goalLabels[1].setText("已跑距离");
            goalStats[2].setText(pace(v/10.));goalLabels[2].setText("实时配速");
            goalStats[3].setText(Records.power(live&&!sim?w.watts:-1));goalLabels[3].setText("设备功率");
        }
        if(!course){
            for(int i=0;i<4;i++){
                int n=w.presets[i];TextView t=quick[i];
                t.setText(n%10==0?""+n/10:km(n));
                boolean chosen=n==target;
                if(chosen!=t.isSelected()){
                    t.setSelected(chosen);t.setBackground(u.surface(chosen?LIME:BG,12,0));t.setTextColor(chosen?BG:FG);
                }
                u.enable(t,!state.locked&&(s==null||training.quick[i].isEnabled()));
            }
        }
        int step=sim?5:w.step;
        minus.setText(s==null?a.home.minus.getText():"− "+km(step));
        plus.setText(s==null?a.home.plus.getText():"+ "+km(step));
        u.enable(minus,!state.locked&&(s==null?a.home.minus:training.minus).isEnabled());
        u.enable(plus,!state.locked&&(s==null?a.home.plus:training.plus).isEnabled());
        primary.setText(a.home.primary.getText());stop.setText(a.home.stop.getText());
        u.enable(primary,canPrimary()&&a.home.primary.isEnabled());u.enable(stop,a.home.stop.isEnabled());
    }
    void metric(int i,String label,String value){labels[i].setText(label);stats[i].setText(value);}
    final class Bars extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Bars(){super(a);setContentDescription("分段速度曲线，点按切换运动数据");}
        protected void onDraw(Canvas canvas){
            if(current==null)return;
            Course course=current.course;float x=0,scale=getWidth()/(float)course.seconds(),peak=course.peak();
            for(int i=0;i<course.parts.size();i++){
                Course.Part part=course.parts.get(i);float width=scale*part.sec;
                float gap=Math.min(width*.1f,u.dp(2));
                p.setColor(i==current.index?LIME:i<current.index?0xff637c31:0xff50535b);
                canvas.drawRoundRect(x+gap,getHeight()*(1-part.speed/peak),x+width-gap,getHeight(),gap,gap,p);
                x+=width;
            }
        }
    }
}
