package local.xq.run;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import static local.xq.run.Ui.*;

final class Home {
    static final String[] METRICS={"时长","距离 km","估算 kcal","均速 km/h","配速 /km","最高 km/h",
        "平均配速 /km","有效采集","累计 km","累计时长","实速 km/h","目标 km/h",
        "设备距离¹","设备热量¹","设备步数","心率 bpm","坡度¹","运动阶段","训练计划","工作模式","步频"};
    static final int[] RAW={0,1,2,3,4,9,10,11,14};
    String metric(int id,boolean live){
        if(id==15){int hr=a.heart.value(android.os.SystemClock.elapsedRealtime());return hr<0?"—":String.valueOf(hr);}
        if(id==7)return Workout.clock(a.w.activeMs/1000);
        if(id<10)return a.w.metric(id,a.weight,live);
        if(!live)return "—";
        if(id==10)return Workout.km(a.w.speed);
        if(id==11)return Workout.km(a.w.target);
        int key=RAW[id-12];
        return a.frame.indexOfKey(key)<0?"—":String.valueOf(a.frame.get(key));
    }
    final LinearLayout[] rows=new LinearLayout[4];
    final Main a;
    final Ui ui;
    final LinearLayout page,details,controls,commands;
    final TextView info;
    final ScrollView scroll;
    final PopupWindow popup;
    void hideDetails(){popup.dismiss();}
    boolean detailsVisible(){return popup.isShowing();}
    void toggleDetails(){
        if(detailsVisible()){hideDetails();return;}
        popup.setWidth(Math.max(ui.dp(240),page.getWidth()-ui.dp(28)));
        popup.showAsDropDown(connection,0,ui.dp(4),Gravity.END);
        render(android.os.SystemClock.elapsedRealtime());
    }
    private static final int[] DEFAULT_GRID={1,0,3,4,2,5};
    private boolean customized(){return a.prefs.contains("slot0")||a.prefs.contains("rows");}
    private int metricId(int slot){return !customized()&&slot<6?DEFAULT_GRID[slot]:a.cards[slot];}
    final LinearLayout heartSlot,tiles;
    final View cameraGap;
    final TextView daily,lock,expand;
    private boolean locked,connecting;
    boolean locked(){return locked;}
    private final Runnable unlock=()->unlockPortrait();
    private void unlockPortrait(){
        if(!locked||!lock.isPressed())return;
        locked=false;lock.setPressed(false);a.render();
    }
    void clearLock(){
        lock.removeCallbacks(unlock);locked=false;
    }
    HeartCard monitor;
    void attachHeart(){
        monitor=new HeartCard(a.courses.training,true);heartSlot.addView(monitor,-1,-2);
    }
    final Dial dial;
    final TextView connection,state,target,minus,plus,primary,stop,human,power,fault,tip;
    final TextView[] quick=new TextView[4],values=new TextView[METRICS.length],labels=new TextView[METRICS.length];
    Home(Main app,LinearLayout root){
        a=app;ui=app.ui;
        page=ui.column();
        LinearLayout head=ui.row(page,54);
        LinearLayout left=new LinearLayout(a),right=new LinearLayout(a);
        ui.flex(head,left,0);cameraGap=new View(a);head.addView(cameraGap,0,-1);ui.flex(head,right,0);
        TextView title=ui.label("自由跑",25,FG,true);
        title.setGravity(Gravity.CENTER_VERTICAL);ui.flex(left,title,2);
        connection=ui.label("连接蓝牙",14,0xff81ccff,true);
        connection.setOnClickListener(v->a.connection());
        left.addView(connection,new LinearLayout.LayoutParams(0,-1,1.12f));
        state=ui.label("未连接",14,DIM,false);ui.flex(right,state,0);
        title.setSingleLine();title.setHorizontallyScrolling(false);title.setAutoSizeTextTypeUniformWithConfiguration(12,25,1,1);
        lock=ui.label("锁定",12,FG,true);
        lock.setOnClickListener(v->{if(!locked){locked=true;hideDetails();a.render();}});
        lock.setOnTouchListener((v,e)->{
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN&&locked){
                v.setPressed(true);v.postDelayed(unlock,2000);return true;
            }
            if(e.getActionMasked()==MotionEvent.ACTION_CANCEL||e.getActionMasked()==MotionEvent.ACTION_UP||
                e.getActionMasked()==MotionEvent.ACTION_MOVE&&(e.getX()<0||e.getX()>v.getWidth()||e.getY()<0||e.getY()>v.getHeight())){
                v.removeCallbacks(unlock);
                if(locked||!v.isPressed()){v.setPressed(false);return true;}
            }
            return false;
        });
        right.addView(lock,ui.dp(48),-1);
        expand=ui.label("横屏",14,FG,true);expand.setOnClickListener(v->a.wide.enter());
        right.addView(expand,ui.dp(44),-1);
        for(TextView label:new TextView[]{connection,state,lock,expand}){
            label.setMaxLines(2);label.setAutoSizeTextTypeUniformWithConfiguration(9,14,1,1);
        }
        scroll=new ScrollView(a);scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body=ui.column();body.setGravity(Gravity.CENTER_VERTICAL);
        scroll.addView(body);page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        details=ui.column();
        details.setBackground(ui.surface(CARD,16,LINE));
        details.setPadding(ui.dp(8),ui.dp(8),ui.dp(8),ui.dp(8));
        LinearLayout top=ui.row(details,48);
        ui.flex(top,ui.label("蓝牙状态",17,FG,true),0);
        ui.key(top,"断开连接",15,BG,RED,()->a.ble.close("已断开 · 断开蓝牙不会停车"));
        info=ui.label("",14,FG,false);info.setGravity(Gravity.START);
        info.setPadding(ui.dp(10),ui.dp(8),0,0);info.setLineSpacing(ui.dp(4),1);
        details.addView(info,-1,-2);
        ui.note(details,"断开不会停车 · 点浮层外关闭",DIM);
        popup=new PopupWindow(details,ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT,true);
        popup.setOutsideTouchable(true);
        popup.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        popup.setElevation(ui.dp(10));
        dial=new Dial(a);
        body.addView(dial,new LinearLayout.LayoutParams(-1,ui.dp(136),1.6f));
        target=ui.label("目标速度 —",15,FG,true);body.addView(target,-1,ui.dp(30));
        daily=ui.label("",15,FG,true);daily.setBackground(ui.surface(CARD,15,0));
        daily.setOnClickListener(v->a.courses.training.toggleTodayMetric());
        body.addView(daily,-1,ui.dp(36));ui.space(body,6);
        heartSlot=ui.column();body.addView(heartSlot,-1,-2);
        tiles=ui.row(page,48);
        for(int i=0;i<4;i++){
            int slot=i;
            quick[i]=ui.key(tiles,"",21,CARD,FG,()->a.selectSpeed(a.w.presets[slot]));
            quick[i].setOnLongClickListener(v->{a.editPreset(slot);return true;});
        }
        LinearLayout sensors=new LinearLayout(a);
        human=ui.label("人体 —",14,FG,true);power=ui.label("功率 —",14,FG,true);fault=ui.label("—",12,DIM,false);
        for(TextView item:new TextView[]{human,power,fault}){
            item.setBackground(ui.surface(CARD,15,0));ui.flex(sensors,item,2);
        }
        for(int r=0;r<4;r++){
            ui.space(body,4);
            LinearLayout row=rows[r]=ui.row(body,Math.max(49,Math.min(64,(a.getResources().getConfiguration().screenHeightDp-558)/4)));
            ((LinearLayout.LayoutParams)row.getLayoutParams()).weight=1;
            for(int j=0;j<3;j++){
                int slot=r*3+j;
                LinearLayout cell=ui.column();cell.setGravity(Gravity.CENTER);cell.setBackground(ui.surface(CARD,15,0));
                values[slot]=ui.label("—",23,FG,true);
                values[slot].setSingleLine();values[slot].setHorizontallyScrolling(false);
                values[slot].setAutoSizeTextTypeUniformWithConfiguration(13,24,1,2);
                labels[slot]=ui.label("",12,DIM,false);
                cell.addView(labels[slot],-1,ui.dp(19));cell.addView(values[slot],-1,ui.dp(29));
                cell.setOnLongClickListener(v->{a.choose(slot);return true;});
                cell.setOnClickListener(v->{if(metricId(slot)==2)a.weightDialog();});
                ui.flex(row,cell,2);
            }
        }
        body.addView(sensors,-1,ui.dp(42));ui.space(body,5);
        tip=ui.label("",12,DIM,false);page.addView(tip,-1,ui.dp(28));
        root.addView(page,new LinearLayout.LayoutParams(-1,0,1));
        controls=ui.column();root.addView(controls,-1,-2);
        commands=ui.row(controls,54);
        minus=ui.key(commands,"− 0.5",18,CARD,FG,()->adjust(-1));
        plus=ui.key(commands,"+ 0.5",18,CARD,FG,()->adjust(1));
        primary=ui.key(commands,"开始",18,LIME,BG,()->a.primary());
        stop=ui.key(commands,"■  停止",18,RED,BG,()->a.send(Workout.STOP));
        for(TextView b:new TextView[]{minus,plus,primary,stop}){
            b.setSingleLine();b.setHorizontallyScrolling(false);b.setAutoSizeTextTypeUniformWithConfiguration(10,19,1,1);
        }
        ui.space(controls,8);
    }
    private void adjust(int sign){
        if(locked&&a.tab==0)return;
        if(a.courses.training.active()){
            if(a.courses.training.visible())a.courses.training.adjust(sign*5);
        }else if(a.tab==0)a.step(sign*a.w.step);
    }
    void render(long t){
        Workout w=a.w;
        boolean link=a.ble.active&&a.ble.received;
        boolean live=link&&w.fresh(t);
        if(detailsVisible()){
            String health=live?"已连接":"数据中断";
            info.setText(a.ble.boundName()+"   ·   "+health+"\n"+a.ble.boundAddress()+
                "\n扫描信号  "+a.ble.scanRssi+" dBm    ·    "+w.status()+
                "\n采集时长  "+Workout.clock((t-a.ble.firstFrame)/1000)+"    ·    "+a.ble.frameCount+" 帧"+
                "\n最近数据  "+Math.max(0,t-w.last)+" ms 前"+
                "\n设备目标  "+Workout.km(w.target)+" km/h    ·    故障码 "+w.error);
        }
        boolean searching=a.ble.active&&!link&&page.isShown();
        if(connecting!=searching){
            connecting=searching;
            connection.clearAnimation();
            if(searching&&ui.motionAllowed()){
                android.view.animation.AlphaAnimation anim=new android.view.animation.AlphaAnimation(.5f,1);
                anim.setDuration(700);anim.setRepeatMode(2);anim.setRepeatCount(-1);connection.startAnimation(anim);
            }
        }
        connection.setText(link?(live?"蓝牙已连接":"信号中断"):a.ble.active?"取消连接":"连接蓝牙");
        state.setText(live?w.status():link?"无反馈":a.ble.active?a.status:"未连接");
        state.setTextColor(live?(w.error>0?RED:LIME):DIM);
        dial.update(live?w.speed:-1);
        target.setText("目标速度  "+Workout.km(live?w.desired():-1)+" km/h");
        daily.setTextColor(ui.color(FG,MINT));target.setTextColor(ui.color(FG,LIME));power.setTextColor(ui.color(FG,GOLD));
        if(a.tab==0&&monitor!=null){
            daily.setText(a.courses.training.todayLabelText()+"     "+a.courses.training.todayValueText());
            monitor.render(t,true);
        }
        minus.setText(live&&!w.resting()&&w.desired()<=10?"降至 0":"− "+Workout.km(w.step));
        plus.setText(live&&w.resting()?"+ 1.0":"+ "+Workout.km(w.step));
        ui.enable(minus,live&&!w.resting()&&w.canSelect(w.stepTarget(-5),t));
        ui.enable(plus,live&&w.canSelect(w.stepTarget(5),t));
        for(int i=0;i<4;i++){
            int to=w.presets[i];
            String caption=to%10==0?String.valueOf(to/10):Workout.km(to);
            if(!caption.contentEquals(quick[i].getText())){
                quick[i].setText(caption);
                quick[i].setContentDescription(caption+" 千米每小时，长按编辑");
            }
            boolean selected=live&&!w.resting()&&w.desired()==to;
            if(selected!=quick[i].isSelected()){
                quick[i].setSelected(selected);
                quick[i].setBackground(ui.surface(selected?LIME:CARD,ui.glass?26:14,0));
                quick[i].setTextColor(selected?BG:FG);
            }
            quick[i].setAlpha(selected||live&&w.canSelect(to,t)?1f:.62f);
        }
        boolean custom=customized();
        for(int i=0;i<4;i++)rows[i].setVisibility(i<(custom?a.prefs.getInt("rows",4):2)?View.VISIBLE:View.GONE);
        fault.setVisibility(custom||live&&w.error!=0?View.VISIBLE:View.GONE);
        for(int i=0;i<12;i++){
            View cell=(View)values[i].getParent();
            cell.setVisibility(!custom&&i%3==2?View.GONE:View.VISIBLE);
            int id=metricId(i);
            labels[i].setText(METRICS[id]);
            values[i].setTextColor(ui.color(FG,ui.metric(id)));
            values[i].setText(metric(id,live));
        }
        human.setText(!live||w.person<0?"人体检测  —":w.person==1?"人体检测  在位":"人体检测  未在位");
        human.setTextColor(live&&w.person==1?LIME:FG);
        power.setText("功率 "+(live&&w.watts>=0?w.watts+" W":"—"));
        fault.setText(!live||w.error<0?"故障 —":w.error==0?"设备正常":"故障 "+w.error);
        fault.setTextColor(live&&w.error>0?RED:DIM);
        int action=a.primaryAction();
        boolean stopping=live&&w.phase==Workout.STOPPING;
        primary.setText(stopping?"停止中":!a.ble.active?"连接设备":!live?"等待数据":action==Workout.HOLD?"Ⅱ  暂停":
                action==Workout.RESUME?"继续运动":"开始");
        ui.enable(primary,!stopping&&(!a.ble.active||live&&w.allowed(action,t)));
        ui.enable(stop,link);
        for(TextView tab:a.tabs)if(tab!=null)tab.setEnabled(!locked);
        lock.setText(locked?"长按解锁":"锁定");
        lock.setTextColor(locked?LIME:FG);
        ui.enable(expand,!locked);connection.setEnabled(!locked);
        for(TextView key:quick)key.setEnabled(!locked);
        for(TextView value:values)if(value!=null)((View)value.getParent()).setEnabled(!locked);
        if(locked){
            ui.enable(minus,false);ui.enable(plus,false);
            if(action!=Workout.HOLD||!live)ui.enable(primary,false);
        }
        tip.setText(link&&!live?"数据已过期，请检查面板":!a.ble.active?a.status:
            w.phase==Workout.STOPPING?"停止中 · 等待跑步机确认停机":
            !w.message.isEmpty()?w.message:!live?"正在等待蓝牙数据":
            w.phase==Workout.IDLE&&w.target!=10?"启动前请在面板设置 1.0 km/h":
            w.resting()?"点快捷档启动 · 长按编辑 · ＋ 从 1.0 起步":
            a.weight<=0?"点热量设置体重 · 长按快捷档编辑":"长按任一指标更换数据卡片");
    }
}
