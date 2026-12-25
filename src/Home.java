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
    final LinearLayout page,details,controls;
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
    final Dial dial;
    final TextView connection,state,target,minus,plus,primary,stop,human,power,fault,tip;
    final TextView[] quick=new TextView[4],values=new TextView[METRICS.length],labels=new TextView[METRICS.length];
    Home(Main app,LinearLayout root){
        a=app;ui=app.ui;
        page=ui.column();page.setPadding(ui.dp(14),0,ui.dp(14),0);
        LinearLayout head=ui.row(page,54);
        TextView title=ui.label("自由跑",25,FG,true);
        title.setGravity(Gravity.CENTER_VERTICAL);ui.flex(head,title,4);
        connection=ui.label("连接蓝牙",14,0xff81ccff,true);
        connection.setOnClickListener(v->a.connection());
        head.addView(connection,ui.dp(104),-1);
        state=ui.label("未连接",14,DIM,false);head.addView(state,ui.dp(66),-1);
        title.setSingleLine();title.setAutoSizeTextTypeUniformWithConfiguration(12,25,1,1);
        TextView expand=ui.label("横屏",14,FG,true);expand.setOnClickListener(v->a.wide.enter());
        head.addView(expand,ui.dp(44),-1);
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
        body.addView(dial,-1,ui.dp(Math.max(136,Math.min(222,a.getResources().getConfiguration().screenHeightDp-602))));
        LinearLayout speed=ui.row(body,48);
        minus=ui.key(speed,"− 0.5",19,CARD,FG,()->a.step(-a.w.step));
        target=ui.label("目标 —",16,FG,false);ui.flex(speed,target,0);
        plus=ui.key(speed,"+ 0.5",19,CARD,FG,()->a.step(a.w.step));
        ui.space(body,10);
        LinearLayout presets=ui.column();presets.setBackground(ui.surface(CARD,17,0));
        presets.setPadding(ui.dp(6),0,ui.dp(6),ui.dp(9));
        TextView qt=ui.label("  快捷速度    km/h",14,FG,true);
        qt.setGravity(Gravity.CENTER_VERTICAL);presets.addView(qt,-1,ui.dp(34));
        LinearLayout tiles=ui.row(presets,48);
        for(int i=0;i<4;i++){
            int slot=i;
            quick[i]=ui.key(tiles,"",22,BG,LIME,()->a.selectSpeed(a.w.presets[slot]));
            quick[i].setOnLongClickListener(v->{a.editPreset(slot);return true;});
        }
        body.addView(presets,-1,-2);ui.space(body,5);
        LinearLayout sensors=ui.row(body,40);sensors.setBackground(ui.surface(CARD,12,LINE));
        human=ui.label("人体 —",12,FG,false);power=ui.label("功率 —",12,FG,false);fault=ui.label("—",12,DIM,false);
        ui.flex(sensors,human,0);ui.flex(sensors,power,0);ui.flex(sensors,fault,0);
        for(int r=0;r<4;r++){
            LinearLayout row=rows[r]=ui.row(body,Math.max(49,Math.min(64,(a.getResources().getConfiguration().screenHeightDp-558)/4)));
            for(int j=0;j<3;j++){
                int slot=r*3+j;
                LinearLayout cell=ui.column();cell.setGravity(Gravity.CENTER);
                values[slot]=ui.label("—",23,FG,true);
                values[slot].setSingleLine();
                values[slot].setAutoSizeTextTypeUniformWithConfiguration(13,24,1,2);
                labels[slot]=ui.label("",12,DIM,false);
                cell.addView(values[slot],-1,ui.dp(31));cell.addView(labels[slot],-1,ui.dp(20));
                cell.setOnLongClickListener(v->{a.choose(slot);return true;});
                cell.setOnClickListener(v->{if(a.cards[slot]==2)a.weightDialog();});
                ui.flex(row,cell,0);
            }
        }
        tip=ui.label("",12,DIM,false);page.addView(tip,-1,ui.dp(28));
        root.addView(page,new LinearLayout.LayoutParams(-1,0,1));
        controls=ui.column();root.addView(controls,-1,-2);
        LinearLayout commands=ui.row(controls,54);
        commands.setPadding(ui.dp(10),0,ui.dp(10),0);
        primary=ui.key(commands,"开始",18,LIME,BG,()->a.primary());
        stop=ui.key(commands,"■  停止",18,RED,BG,()->a.send(Workout.STOP));
        ui.space(controls,8);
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
        connection.setText(link?(live?"蓝牙已连接":"信号中断"):a.ble.active?"取消连接":"连接蓝牙");
        state.setText(live?w.status():link?"无反馈":a.ble.active?a.status:"未连接");
        state.setTextColor(live?(w.error>0?RED:LIME):DIM);
        dial.update(live?w.speed:-1);
        target.setText("目标 "+Workout.km(live?w.desired():-1));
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
                quick[i].setBackground(ui.surface(selected?LIME:BG,14,0));
                quick[i].setTextColor(selected?BG:LIME);
            }
            quick[i].setAlpha(selected||live&&w.canSelect(to,t)?1f:.62f);
        }
        for(int i=0;i<4;i++)rows[i].setVisibility(i<a.prefs.getInt("rows",4)?View.VISIBLE:View.GONE);
        for(int i=0;i<12;i++){
            int id=a.cards[i];labels[i].setText(METRICS[id]);
            values[i].setText(metric(id,live));
        }
        human.setText(!live||w.person<0?"人体 —":w.person==1?"已检测人体":"未检测到人体");
        power.setText("功率 "+(live&&w.watts>=0?w.watts+" W":"—"));
        fault.setText(!live||w.error<0?"故障 —":w.error==0?"设备正常":"故障 "+w.error);
        fault.setTextColor(live&&w.error>0?RED:DIM);
        int action=a.primaryAction();
        boolean stopping=live&&w.phase==Workout.STOPPING;
        primary.setText(stopping?"停止中":!a.ble.active?"连接设备":!live?"等待数据":action==Workout.HOLD?"Ⅱ  暂停":
                action==Workout.RESUME?"继续运动":"开始");
        ui.enable(primary,!stopping&&(!a.ble.active||live&&w.allowed(action,t)));
        ui.enable(stop,link);
        tip.setText(link&&!live?"数据已过期，请检查面板":!a.ble.active?a.status:
            w.phase==Workout.STOPPING?"停止中 · 等待跑步机确认停机":
            !w.message.isEmpty()?w.message:!live?"正在等待蓝牙数据":
            w.phase==Workout.IDLE&&w.target!=10?"启动前请在面板设置 1.0 km/h":
            w.resting()?"点快捷档启动 · 长按编辑 · ＋ 从 1.0 起步":
            a.weight<=0?"点热量设置体重 · 长按快捷档编辑":"长按任一指标更换数据卡片");
    }
}
