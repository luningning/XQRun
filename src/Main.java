package local.xq.run;

import android.app.*;
import android.os.*;
import android.content.*;
import android.text.InputType;
import android.util.SparseIntArray;
import android.view.*;
import android.widget.*;
import static local.xq.run.Ui.*;

public final class Main extends Activity implements Treadmill.Events {
    WindowLayout layout;
    final Handler handler=new Handler(Looper.getMainLooper());
    final SportScreen screen=new SportScreen(this);
    final Workout w=new Workout();
    final int[] cards=new int[Home.METRICS.length];
    SparseIntArray frame=new SparseIntArray();
    final View[] pages=new View[4];
    final TextView[] tabs=new TextView[4];
    Treadmill ble;
    Ui ui;
    Home home;
    WidePanel wide;
    DeviceBindingStore bindings;
    HeartRate heart;
    HeartSensor heartSensor;
    private Runnable pendingPermissionAction;
    double weight;
    String status="点击连接设备 · 长按快捷档可编辑";
    SharedPreferences prefs;
    Profile profile; Diagnostics logs; int milestone;
    private boolean foreground;
    int tab;
    Courses courses;
    Journal journal;
    Records records;
    LinearLayout nav;
    private long saved;
    private long lastWrite=-1000;
    private final Runnable flushSpeed=()->{
        if(foreground&&ble.received&&w.pending>0&&w.canTune(now()))write(w.pending);
    };
    private long now(){return SystemClock.elapsedRealtime();}
    private final Runnable timer=new Runnable(){
        public void run(){courses.training.tick(now());render();handler.postDelayed(this,400);}
    };
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs=getSharedPreferences("xqrun",0);
        System.arraycopy(Extras.slots(prefs),0,cards,0,cards.length);
        for(int i=0;i<4;i++){
            int value=prefs.getInt("preset"+i,w.presets[i]);
            if(Workout.validPreset(value))w.presets[i]=value;
        }
        weight=prefs.getFloat("kg",0);
        w.totalMeters=prefs.getLong("mm",0)/1000.0;
        saved=w.totalMs=prefs.getLong("active",0);
        ui=new Ui(this);bindings=new DeviceBindingStore(this);heart=new HeartRate();ble=new Treadmill(this,this);heartSensor=new HeartSensor(this);
        LinearLayout root=ui.column();root.setBackgroundColor(BG);
        FrameLayout frameRoot=new FrameLayout(this);
        frameRoot.setBackgroundColor(BG);
        home=new Home(this,root);pages[0]=home.page;
        courses=new Courses(this);journal=new Journal(this);records=new Records(this);logs=new Diagnostics(this);profile=new Profile(this);profile.apply();
        records.show();
        for(int i=1;i<4;i++){
            pages[i]=i==1?courses.view:i==2?records.view:profile.view;
            root.addView(pages[i],i,new LinearLayout.LayoutParams(-1,0,1));
        }
        nav=ui.row(root,60);nav.setBackgroundColor(0xff191b1f);
        String[] names={"运动","课程","记录","我的"};
        for(int i=0;i<4;i++){
            final int idx=i;
            TextView v=ui.label(names[i],12,DIM,true);tabs[i]=v;
            v.setOnClickListener(x->select(idx));ui.flex(nav,v,0);
        }
        home.attachHeart();
        wide=new WidePanel(this,root);
        frameRoot.addView(root,-1,-1);frameRoot.addView(wide.panel,-1,-1);
        layout=new WindowLayout(this,frameRoot);
        setContentView(frameRoot);ui.refresh();select(0);
    }
    void select(int index){
        if(index!=0)cancelGoal();
        if(index==1&&courses.training.active())courses.training.show();
        if(tab==2&&records.page<2)records.offsets[records.page]=records.view.getScrollY();
        if(index!=0)home.clearLock();
        tab=index;if(index==2){records.page=records.lastTab;records.show();}
        if(index==3)profile.go(0);home.hideDetails();
        for(int i=0;i<4;i++){
            boolean on=index==i;
            pages[i].setVisibility(on?View.VISIBLE:View.GONE);
            tabs[i].setTextColor(on?LIME:DIM);
            tabs[i].setCompoundDrawablesWithIntrinsicBounds(null,new NavIcon(i,on?LIME:DIM,ui.dp(26)),null,null);
            tabs[i].setSelected(on);
        }
        render();
    }
    void render(){
        long t=now();int pending=w.pending;w.tick(t);if(pending!=0&&w.pending==0&&w.locked)logs.status("控制反馈超时");home.render(t);
        courses.update();
        boolean trainingPage=courses.training.visible();
        home.controls.setVisibility(tab==0||trainingPage?View.VISIBLE:View.GONE);
        if(tab==3)profile.update();
        nav.setVisibility(trainingPage||tab==3&&profile.page!=0||tab==2&&records.page>=2?View.GONE:View.VISIBLE);
        home.stop.setText("■  停止");
        if(courses.training.active()){
            if(!trainingPage||courses.training.lesson.paused||courses.training.live()&&w.resting()){
                ui.enable(home.minus,false);ui.enable(home.plus,false);
            }
            courses.training.controls();
        }else if(tab>1){
            home.primary.setText("返回运动");
            ui.enable(home.primary,true);
        }
        wide.render(t);
        NasJob.training=courses.training.active()||journal.h!=null;
        if(foreground)screen.update(t);
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration config){
        super.onConfigurationChanged(config);
        if(wide!=null){render();layout.apply();}
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(focus&&layout!=null)layout.apply();
    }
    void connection(){
        if(ble.active){
            if(ble.received)home.toggleDetails();
            else ble.close("已取消连接");
            return;
        }
        if(bindings.treadmillAddress().isEmpty()){
            toast("请先在 我的 → 设备绑定 中绑定跑步机");
            select(3);profile.go(10);
            return;
        }
        ensureBluetooth(()->ble.scan());
    }
    boolean ensureBluetooth(Runnable action){
        String[] list=Build.VERSION.SDK_INT>=31?
            new String[]{"android.permission.BLUETOOTH_SCAN","android.permission.BLUETOOTH_CONNECT"}:
            new String[]{"android.permission.ACCESS_FINE_LOCATION"};
        for(String p:list)if(checkSelfPermission(p)!=0){pendingPermissionAction=action;requestPermissions(list,1);return false;}
        action.run();
        return true;
    }
    @Override public void onRequestPermissionsResult(int n,String[] list,int[] result){
        super.onRequestPermissionsResult(n,list,result);
        if(n!=1||result.length==0)return;
        for(int i:result)if(i!=0){pendingPermissionAction=null;changed("请在设置中允许附近设备权限");return;}
        Runnable action=pendingPermissionAction;pendingPermissionAction=null;
        if(action!=null)action.run();else ble.scan();
    }
    boolean inForeground(){return foreground;}
    void heartChanged(){if(!isDestroyed())render();}
    public void event(String s){logs.status(s);}
    public void changed(String s){
        if(courses.training.changedGoalDevice()){
            courses.training.end("跑步机绑定已改变，目标跑已结束，请核对原设备面板");
            journal.finish(2);
        }
        if(courses.training.live()&&!ble.active){
            if(courses.training.keepGoal())courses.training.feedbackLost("蓝牙断开，请核对面板并重新连接");
            else if(courses.training.recoverable())courses.training.detach("蓝牙连接中断，训练已暂停 · 重新连接后恢复");
            else courses.training.end("蓝牙已断开，课程终止");
        }
        if(!ble.active&&!courses.training.keepGoal())journal.finish(2);
        logs.status(s);status=s;handler.removeCallbacks(flushSpeed);home.hideDetails();
        w.gap();w.locked=false;w.pending=0;w.message="";

        if(!isDestroyed()){render();if(profile!=null)profile.refreshBindings();}
    }
    public void data(long time,SparseIntArray f){
        if(time<w.last)return;
        if(courses.training.live()&&!w.fresh(time))courses.training.feedbackLost("数据中断，调速暂停");
        journal.before(time,f.get(5,-1),f.get(7,-1),f.get(6,-1));
        frame=f;
        w.sample(time,f.get(5,-1),f.get(13,-1),f.get(7,-1),f.get(8,-1),
            f.get(6,-1),f.get(12,-1),f.get(15,-1));
        if(foreground&&ble.received&&courses.training.detached()&&w.fresh(time))
            courses.training.reconnect();
        if(courses.training.active()&&!courses.training.live()&&w.speed>0)
            courses.training.end("设备正在运行，退出模拟");
        if(ble.received)courses.training.checkGoal(time);
        if(foreground&&ble.received)courses.training.onFrame(time);
        logs.receive(f);
        journal.frame(time);
        courses.training.checkpoint();
        if(w.ended)milestone=0;
        if(foreground&&!courses.training.active()&&w.phase==3){
            int n=progressUnit();
            if(n>milestone){milestone=n;courses.coach.say(progressText(n));}
        }
        if(foreground&&tab==0&&ble.received&&!courses.training.active()){
            int goal=w.followUp(now());
            if(goal>0)send(goal);
        }
        if(w.totalMs-saved>=2000||w.ended&&saved!=w.totalMs)save();
        if(foreground)render();
    }
    int progressUnit(){
        int i=prefs.getInt("interval",1);
        return (int)(i<2?w.meters/(i==0?500:1000):w.activeMs/(i==2?300000:600000));
    }
    String progressText(int n){
        int i=prefs.getInt("interval",1);
        return "已完成 "+(i<2?(i==0?n*.5:n)+" 公里":n*(i==2?5:10)+" 分钟");
    }
    int primaryAction(){
        if(w.phase==Workout.RUN||w.phase==1)return Workout.HOLD;
        if(w.phase==Workout.PAUSE)return Workout.RESUME;
        return Workout.START;
    }
    void primary(){
        if(courses.training.active()){courses.training.primary();render();return;}
        if(tab!=0){select(0);return;}
        if(!ble.active){connection();return;}
        int action=primaryAction();
        send(action);
    }
    void step(int delta){
        selectSpeed(w.stepTarget(delta));
    }
    void cancelGoal(){
        if(w.queued!=0){w.queued=0;w.message="已取消后续调速";}
    }
    void selectSpeed(int value){
        if(courses.training.goalActive()&&courses.training.lesson.run.stopping)return;
        if(!foreground||(tab!=0&&!courses.training.visible())||!ble.received||!ble.active||!w.canSelect(value,now()))return;
        if(courses.training.active()&&(!courses.training.live()||w.resting()||courses.training.lesson.paused))return;
        if(value==Workout.HOLD||!w.resting()){
            if(value==Workout.HOLD&&courses.training.live())courses.training.lesson.pause();
            courses.training.manual(value);send(value);return;
        }
        int command=w.launch(value,now());
        if(command!=0){
            handler.removeCallbacks(flushSpeed);
            write(command);
        }
    }
    void editPreset(int index){
        NumberPicker picker=new NumberPicker(this);
        String[] speed=new String[23];
        for(int i=0;i<speed.length;i++)speed[i]=Workout.km(10+5*i)+" km/h";
        picker.setMinValue(0);picker.setMaxValue(speed.length-1);
        picker.setDisplayedValues(speed);picker.setWrapSelectorWheel(false);
        picker.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        picker.setValue((w.presets[index]-10)/5);
        new AlertDialog.Builder(this).setTitle("快捷速度 "+(index+1)).setView(picker)
            .setNegativeButton("取消",null).setPositiveButton("保存",(dialog,which)->{
                int value=10+picker.getValue()*5;
                w.presets[index]=value;
                prefs.edit().putInt("preset"+index,value).apply();profile.refresh();
                render();
            }).show();
    }
    void send(int action){
        boolean goalStop=action==Workout.STOP&&courses.training.goalActive();
        if(goalStop&&!ble.active){
            courses.training.end("离线结束记录，未发送停止，请使用实体停止键");journal.finish(2);render();return;
        }
        if(goalStop)courses.training.stopping();
        else if(action==Workout.STOP&&courses.training.active()){
            boolean simulated=!courses.training.live();
            boolean offline=courses.training.detached();
            courses.training.end(offline?"已结束训练 · 未发送停止请求":simulated?"已结束模拟":"停止请求 · 请核对面板");
            if(simulated||offline){render();return;}
        }
        if((!foreground&&!goalStop)||!ble.received||!ble.active)return;
        if(action==Workout.START&&courses.training.goalActive()){
            if(!w.requestGoalStart(now())){courses.training.end("启动条件已变化，请核对面板后重新开始");return;}
        }else if(!(goalStop?w.requestGoalStop(now()):w.request(action,now())))return;
        if(action==Workout.HOLD&&courses.training.live())courses.training.lesson.pause();
        handler.removeCallbacks(flushSpeed);
        // First command goes immediately; within one interval retain only the newest target.
        long wait=150-(now()-lastWrite);
        if(action>0&&wait>0)handler.postDelayed(flushSpeed,wait);
        else write(action);
        if(tab!=0&&tab!=1&&!courses.training.active())select(0);
        render();
    }
    void write(int action){
        lastWrite=now();
        logs.request(action);try{ble.send(action);}
        catch(Throwable e){
            logs.status("控制调用失败");w.pending=0;w.queued=0;w.locked=true;w.message="调用失败，请使用实体面板";
            android.util.Log.e("XQRun","control",e);toast(w.message);
        }
        render();
    }
    void choose(int slot){
        new AlertDialog.Builder(this).setTitle("更换数据卡片").setItems(Home.METRICS,(d,id)->{
            int old=cards[slot];
            for(int i=0;i<cards.length;i++)if(cards[i]==id)cards[i]=old;
            cards[slot]=id;
            SharedPreferences.Editor e=prefs.edit();
            for(int i=0;i<cards.length;i++)e.putInt("slot"+i,cards[i]);
            e.putBoolean("allCards",true).apply();profile.refresh();render();
        }).show();
    }
    void weightDialog(){
        EditText input=new EditText(this);
        input.setHint("体重 kg");input.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if(weight>0)input.setText(String.valueOf((float)weight));
        new AlertDialog.Builder(this).setTitle("估算运动热量").setView(input)
            .setMessage("按体重（kg）× 距离（km）粗估千卡。空载、步行时偏差较大。")
            .setNegativeButton("取消",null).setPositiveButton("保存",(d,i)->{
                try{
                    float kg=Float.parseFloat(input.getText().toString());
                    if(!(kg>0&&kg<=100))throw new NumberFormatException();
                    weight=kg;prefs.edit().putFloat("kg",kg).apply();render();
                }catch(NumberFormatException e){toast("请输入大于 0 且不超过 100 kg 的体重");}
            }).show();
    }
    void toast(String text){Toast.makeText(this,text,Toast.LENGTH_SHORT).show();}
    void save(){
        prefs.edit().putLong("active",w.totalMs).putLong("mm",Math.round(w.totalMeters*1000)).apply();
        saved=w.totalMs;
    }
    @Override protected void onResume(){
        super.onResume();foreground=true;layout.apply();wide.resume();screen.resume();NasJob.schedule(this,profile.nasStore);
        if(ble.received&&w.fresh(now())&&courses.training.detached())courses.training.reconnect();
        handler.post(timer);
    }
    @Override protected void onPause(){
        foreground=false;wide.pause();
        courses.training.interrupt("离开前台，课程暂停 · 请核对跑带");
        courses.coach.silence();
        cancelGoal();home.hideDetails();handler.removeCallbacks(flushSpeed);handler.removeCallbacks(timer);

        save();super.onPause();
    }
    @Override protected void onDestroy(){
        NasJob.training=false;screen.stop();handler.removeCallbacksAndMessages(null);if(profile!=null)profile.nasSync.shutdown();heartSensor.close();ble.close("已断开");courses.coach.close();journal.finish(2);journal.execute(()->{courses.store.close();journal.close();});journal.worker.shutdown();save();super.onDestroy();
    }
    @Override protected void onActivityResult(int code,int result,Intent intent){
        super.onActivityResult(code,result,intent);
        if(result==RESULT_OK&&intent!=null&&intent.getData()!=null){
            if(code==81)profile.photo(intent.getData());
            if(code==82)logs.export(intent.getData());
        }
        if(result==RESULT_OK&&intent!=null&&intent.getData()!=null&&code>=71&&code<=74)
            records.files.handle(code,intent.getData());
    }
    @Override public void onBackPressed(){if(home.locked())return;if(wide.visible){wide.leave();return;}if(home.detailsVisible())home.hideDetails();else if(tab==1&&courses.back())render();else if(tab==2&&records.back())return;else if(tab==3&&profile.back())return;else if(tab!=0)select(0);else moveTaskToBack(true);}
}
