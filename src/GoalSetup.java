package local.xq.run;
import android.app.AlertDialog;
import android.widget.*;
import android.view.*;
import android.content.SharedPreferences;
import static local.xq.run.Ui.*;

final class GoalSetup {
    final Courses c;final Main a;final Ui u;final SharedPreferences prefs;
    boolean distance;
    int amount,speed;
    TextView number,velocity,estimate,start;
    TextView[] presets=new TextView[4],quick=new TextView[4],buttons=new TextView[4];
    int[] values=new int[4];
    GoalSetup(Courses c){this.c=c;a=c.a;u=c.u;prefs=a.getSharedPreferences("runGoals",0);}
    String key(){return distance?"distance":"time";}
    void show(boolean d){
        if(c.training.active()){c.training.show();return;}
        distance=d;amount=prefs.getInt(key(),d?50:30);speed=prefs.getInt(key()+"Speed",60);
        c.begin("goal");c.title("目标跑",c::list,"",null);
        LinearLayout tabs=u.row(c.body,46);
        for(int i=0;i<2;i++){
            boolean mode=i==1;
            u.key(tabs,mode?"目标距离":"目标时间",16,d==mode?LIME:CARD,d==mode?BG:FG,()->show(mode));
        }
        u.space(c.body,18);
        if(u.glass)u.note(c.body,d?"目标距离":"目标时间",d?MINT:GOLD);
        number=adjuster(c.body,true);number.setOnClickListener(v->input(-1));
        c.body.addView(u.label(d?"公里 km   ·   每次 0.1 km":"分钟 / 秒   ·   每次 1 分钟",14,DIM,false),-1,u.dp(34));
        LinearLayout options=u.row(c.body,50);
        for(int i=0;i<4;i++){
            int k=i;values[k]=d?prefs.getInt("distance"+i,new int[]{10,30,50,100}[i]):new int[]{15,30,45,60}[i];
            presets[k]=u.key(options,"",14,CARD,FG,()->{amount=values[k];refresh();});
            if(d)presets[k].setOnLongClickListener(v->{input(k);return true;});
        }
        u.note(c.body,d?"点击数字输入 · 长按快捷距离可修改":"点击数字输入分钟数",DIM);
        LinearLayout card=u.column();card.setBackground(u.surface(CARD,18,0));
        c.body.addView(card,-1,-2);u.note(card,"起始速度   km/h",FG);
        velocity=adjuster(card,false);
        LinearLayout row=u.row(card,48);
        for(int i=0;i<4;i++){
            int k=i;quick[i]=u.key(row,Workout.km(a.w.presets[i]),17,BG,FG,()->{speed=a.w.presets[k];refresh();});
        }
        u.space(card,12);
        estimate=u.label("",21,LIME,true);c.body.addView(estimate,-1,u.dp(58));
        u.note(c.body,"按起始速度估算 · 达标自动请求停止，请核对面板",DIM);
        start=c.action("开始目标跑",()->{
            if(!a.ble.active){a.connection();return;}
            if(!a.ble.received)return;
            c.training.startGoal(new GoalRun(distance,amount,speed));
        });
        refresh();
    }
    void input(int slot){
        boolean d=distance;EditText field=new EditText(a);
        field.setInputType(d?8194:2);
        int n=slot<0?amount:values[slot];field.setText(d?Workout.km(n):""+n);field.selectAll();
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle(d?"距离 0.1–42.2 km":"时间 1–240 分钟").setView(field)
            .setNegativeButton("取消",null).setPositiveButton("完成",null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            int value=GoalRun.input(d,field.getText().toString().trim());
            if(value<0){field.setError(d?"按 0.1 km 输入有效距离":"请输入有效整数分钟");return;}
            if(slot<0)amount=value;
            else{values[slot]=value;prefs.edit().putInt("distance"+slot,value).apply();}
            refresh();dialog.dismiss();
        });
    }
    LinearLayout.LayoutParams fill(){return new LinearLayout.LayoutParams(0,-1,1);}
    TextView adjuster(LinearLayout parent,boolean goal){
        LinearLayout l=u.row(parent,goal?100:80);
        TextView value=u.label("",goal?48:38,FG,true);
        value.setSingleLine();value.setAutoSizeTextTypeUniformWithConfiguration(18,goal?55:41,1,2);
        for(int i=0;i<2;i++){
            int sign=i==0?-1:1;
            Runnable action=()->{
                if(goal)amount=GoalRun.limit(distance,amount+sign);
                else speed=Math.max(10,Math.min(120,speed+sign*5));
                refresh();
            };
            TextView b=u.label(i==0?"−":"+",28,FG,true);buttons[(goal?0:2)+i]=b;
            b.setBackground(u.surface(goal?CARD:BG,14,0));l.addView(b,u.dp(54),u.dp(54));
            b.setOnClickListener(v->action.run());
            Runnable repeat=new Runnable(){
                public void run(){
                    if(!b.isPressed()||!b.isEnabled()||!b.isShown()||!b.hasWindowFocus())return;
                    action.run();b.postDelayed(this,110);
                }
            };
            b.setOnLongClickListener(v->{b.removeCallbacks(repeat);repeat.run();return true;});
            b.setOnTouchListener((v,e)->{
                if(e.getActionMasked()!=MotionEvent.ACTION_MOVE||e.getX()<0||e.getX()>v.getWidth()||e.getY()<0||e.getY()>v.getHeight())b.removeCallbacks(repeat);
                return false;
            });
            if(i==0)l.addView(value,fill());
        }
        return value;
    }
    void refresh(){
        prefs.edit().putInt(key(),amount).putInt(key()+"Speed",speed).apply();
        GoalRun g=new GoalRun(distance,amount,speed);
        number.setTextColor(u.color(FG,distance?MINT:GOLD));velocity.setTextColor(u.color(FG,LIME));
        estimate.setTextColor(u.color(LIME,distance?GOLD:MINT));
        number.setText(distance?Records.dist(g.threshold):Workout.clock(amount*60L));
        velocity.setText(Workout.km(speed));
        for(int i=0;i<4;i++){
            presets[i].setText(distance?Workout.km(values[i])+" km":values[i]+" 分钟");
            select(presets[i],amount==values[i]);select(quick[i],speed==a.w.presets[i]);
        }
        u.enable(buttons[0],amount>1);u.enable(buttons[1],amount<(distance?422:240));
        u.enable(buttons[2],speed>10);u.enable(buttons[3],speed<120);
        estimate.setText(distance?"预计用时  "+Workout.clock(Math.round(amount*3600.0/speed)):
            "预计距离  "+Records.fmt("%.2f km",amount*speed/600.));
        update();
    }
    void select(TextView v,boolean yes){v.setBackground(u.surface(yes?LIME:CARD,12,0));v.setTextColor(yes?BG:FG);}
    void update(){
        if(start!=null)start.setText(!a.ble.active?"连接蓝牙":!a.ble.received?"正在连接…":"开始目标跑");
    }
}
