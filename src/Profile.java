package local.xq.run;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.net.Uri;
import java.io.*;
import java.time.*;
import java.util.*;
import org.json.*;
import static local.xq.run.Ui.*;
import static local.xq.run.Records.*;

final class Profile {
    final Main a;final Ui u;final SharedPreferences p;
    final LinearLayout body;final ScrollView view;
    final NasStore nasStore;final NasSync nasSync;
    int page,rev;TextView device,sensors,signal,treadmillBind,heartBind;ImageView avatar;
    final String[] intervals={"每 500 米","每 1 公里","每 5 分钟","每 10 分钟"};
    final String[] titles={"我的","个人资料","我的设备","运动目标","运动偏好","数据管理","关于乔跑","蓝牙诊断","运行日志","首页数据卡片","设备绑定","NAS 同步","外观设置"};
    Profile(Main a){
        this.a=a;p=a.prefs;u=a.ui;view=new ScrollView(a);body=u.column();view.addView(body);
        int pad=u.dp(16);body.setPadding(pad,pad,pad,pad);
        nasStore=new NasStore(a);nasSync=new NasSync(a,nasStore);
    }
    void apply(){
        int step=p.getInt("step",5);a.w.step=Workout.validStep(step)?step:5;
        if(p.getBoolean("awake",true))a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    void reload(){
        u.refresh();apply();a.weight=p.getFloat("kg",0);
        for(int i=0;i<4;i++)a.w.presets[i]=p.getInt("preset"+i,a.w.presets[i]);
        for(int i=0;i<a.cards.length;i++){
            a.cards[i]=p.getInt("slot"+i,i);
        }
        a.courses.coach.enabled=a.courses.prefs.getBoolean("voice",true);
        if(!a.courses.training.active())a.courses.list();
        if(a.tab==3)go(5);else if(a.tab==2)a.records.show();
    }
    void refresh(){if(a.tab==3&&(page==4||page==9))go(page);}
    boolean back(){
        if(page==0)return false;
        go(page==7?2:page==8?6:page==9?4:page==11?5:0);return true;
    }
    TextView item(String name,String value,Runnable tap){
        LinearLayout l=u.row(body,55);l.setBackground(u.surface(CARD,14,0));
        boolean screen=name.equals("运动大屏");
        if(u.glass||screen){
            int kind=screen?10:name.contains("外观")?4:name.contains("目标")?5:name.contains("偏好")?6:
                name.contains("绑定")?7:name.contains("NAS")||name.contains("备份")||name.contains("恢复")?8:
                name.contains("资料")?3:2;
            ImageView icon=new ImageView(a);
            int color=kind==4?PURPLE:kind==5?LIME:kind==7?PINK:kind==8?MINT:BLUE;
            icon.setImageDrawable(new NavIcon(kind,color,u.dp(24)));
            l.addView(icon,u.dp(40),-1);
        }
        TextView n=u.label((u.glass?"":"   ")+name,15,FG,true);n.setGravity(Gravity.CENTER_VERTICAL);u.flex(l,n,1);
        TextView v=u.label(value+(tap==null?"   ":"   ›   "),14,DIM,false);
        v.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);u.flex(l,v,1);
        if(tap!=null)l.setOnClickListener(x->tap.run());u.space(body,4);return v;
    }
    void action(String name,Runnable fn){u.space(body,10);u.key(u.row(body,48),name,16,LIME,BG,fn);}
    void section(String s){u.space(body,6);u.note(body,s,LIME);}
    void go(int k){
        int ticket=++rev;page=k;body.removeAllViews();view.scrollTo(0,0);device=null;sensors=null;signal=null;treadmillBind=null;heartBind=null;
        LinearLayout bar=u.row(body,48);
        if(k>0)u.arrow(bar,this::back);
        TextView title=u.label(titles[k],k==0?26:20,FG,true);
        if(u.glass)title.setTextSize(k==0?30:24);
        if(k==0)title.setGravity(Gravity.CENTER_VERTICAL);u.flex(bar,title,0);
        if(k>0)bar.addView(new View(a),u.dp(48),-1);u.space(body,14);
        if(k==0||k==3||k==5){
            a.journal.execute(()->{
                JSONArray data=a.journal.query("SELECT * FROM runs WHERE status<>0 ORDER BY start DESC");
                JSONArray base=a.journal.query("SELECT * FROM baseline").getJSONArray(0);
                ArrayList<JSONArray> list=new ArrayList<>();
                for(int i=0;i<data.length();i++)list.add(data.getJSONArray(i));
                a.runOnUiThread(()->{
                    if(a.isDestroyed()||ticket!=rev||a.tab!=3)return;
                    if(k==0)root(list,base);else if(k==3)goals(list);else management(list);
                    update();
                });
            });
        }
        if(k==1)personal();
        if(k==2)equipment();
        if(k==4)options();
        if(k==6)about();
        if(k==7||k==8)a.logs.show(this,k==8);
        if(k==9){
            item("显示行数",p.getInt("rows",4)+" 行",()->choose("显示行数",new String[]{"1 行","2 行","3 行","4 行"},i->{p.edit().putInt("rows",i+1).apply();go(9);}));
            for(int i=0;i<3*p.getInt("rows",4);i++){
                int j=i;item("位置 "+(i+1),Home.METRICS[a.cards[i]],()->a.choose(j));
            }
        }
        if(k==10)bindings();
        if(k==11)nas();
        if(k==12)new Appearance(this).show();
        a.render();
    }
    void update(){
        boolean live=a.ble.received&&a.w.fresh(android.os.SystemClock.elapsedRealtime());
        if(signal!=null)signal.setText(a.ble.scanRssi==0?"—   ":a.ble.scanRssi+" dBm   ");
        if(device!=null)device.setText(live?"蓝牙已连接  ›   ":a.ble.received?"数据中断  ›   ":a.ble.active?"正在连接  ›   ":"未连接  ›   ");
        if(sensors!=null)sensors.setText((live?a.w.status()+"   ·   "+(a.w.person<0?"人体 —":a.w.person==1?"检测到人":"未检测到人")+"   ·   "+power(a.w.watts):"等待实时数据")+"\n"+(a.ble.active?"断开连接":"连接设备"));
        if(treadmillBind!=null){
            String state=a.ble.active?(a.ble.received?"已连接":"正在连接…"):"未连接";
            treadmillBind.setText(a.ble.boundName()+"\n"+a.ble.boundAddress()+"   ·   "+state);
        }
        if(heartBind!=null){
            int hr=a.heart.value(android.os.SystemClock.elapsedRealtime());
            String state=a.heartSensor.status()+(hr>=0?" · "+hr+" bpm":a.heartSensor.connected?" · 等待心率":"");
            heartBind.setText(a.bindings.heartName()+"\n"+a.bindings.heartAddress()+"   ·   "+state);
        }
        if(page==7||page==8)a.logs.paint();
    }
    void image(String data){
        avatar=new ImageView(a);avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        avatar.setBackground(u.surface(CARD,60,0));avatar.setClipToOutline(true);
        LinearLayout l=u.row(body,page==0?80:102);l.setGravity(Gravity.CENTER);
        l.addView(avatar,u.dp(page==0?72:96),u.dp(page==0?72:96));
        setImage(data);
        if(page==0){
            u.flex(l,u.label(p.getString("nick","卢小沐")+"   ›",21,FG,true),0);
            l.setOnClickListener(v->go(1));
        }else avatar.setOnClickListener(v->a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),81));
        u.space(body,12);
    }
    void setImage(String data){
        if(data.isEmpty())avatar.setImageDrawable(a.getApplicationInfo().loadIcon(a.getPackageManager()));
        else{byte[] buf=android.util.Base64.decode(data,0);avatar.setImageBitmap(BitmapFactory.decodeByteArray(buf,0,buf.length));}
    }
    void photo(Uri uri){
        int ticket=rev;
        a.journal.execute(()->{
            BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
            try(InputStream in=a.getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
            if(o.outWidth<=0||o.outHeight<=0)throw new IOException();
            o.inJustDecodeBounds=false;o.inSampleSize=1;
            while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1024)o.inSampleSize*=2;
            Bitmap b;
            try(InputStream in=a.getContentResolver().openInputStream(uri)){b=BitmapFactory.decodeStream(in,null,o);}
            int size=Math.min(b.getWidth(),b.getHeight());
            Bitmap square=Bitmap.createBitmap(b,(b.getWidth()-size)/2,(b.getHeight()-size)/2,size,size);
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            Bitmap.createScaledBitmap(square,256,256,true).compress(Bitmap.CompressFormat.JPEG,88,out);
            String encoded=android.util.Base64.encodeToString(out.toByteArray(),2);
            a.runOnUiThread(()->{if(ticket==rev){p.edit().putString("avatar",encoded).apply();setImage(encoded);}});
        });
    }
    void root(List<JSONArray> list,JSONArray base){
        image(p.getString("avatar",""));long t=base.optLong(1);double m=base.optDouble(0)/1000;int n=0;
        for(JSONArray r:list)if(r.optInt(14)==0&&r.optInt(13)!=3){n++;m+=r.optDouble(6);t+=r.optLong(5);}
        LinearLayout l=u.row(body,80);
        if(u.glass)l.setBackground(u.surface(CARD,20,0));
        for(String s:new String[]{dist(m)+" km\n累计距离",n+" 次\n运动次数",time(t)+"\n累计时长"})u.flex(l,u.label(s,15,u.color(FG,s.contains("距离")?MINT:s.contains("时长")?GOLD:FG),true),0);
        l.setOnClickListener(v->{a.records.period=3;a.records.lastTab=0;a.records.offsets[0]=0;a.select(2);});
        u.space(body,12);deviceCard();
        item("设备绑定","跑步机 / 心率设备",()->go(10));
        u.space(body,12);item("个人资料",a.weight>0?fmt("%.1f kg",a.weight):"设置体重",()->go(1));
        item("运动目标",p.getBoolean("on0",true)?"每周 "+p.getInt("goal0",3)+" 次":"查看",()->go(3));
        item("运动大屏",a.screen.label(),a.screen::show);item("运动偏好","",()->go(4));item("外观设置",u.glass?"灵动玻璃":"经典运动",()->go(12));item("数据管理","",()->go(5));item("关于乔跑","V"+BuildInfo.VERSION,()->go(6));
    }
    EditText input(String label,String value,boolean number){
        LinearLayout l=u.row(body,59);u.flex(l,u.label(label,15,DIM,false),0);
        EditText e=new EditText(a);e.setSingleLine();e.setTextSize(16);e.setTextColor(FG);
        if(number)e.setInputType(8194);e.setText(value);u.flex(l,e,0);return e;
    }
    interface Pick{void set(int i);}
    interface TextDone{void done(String value);}
    void choose(String name,String[] options,Pick action){new AlertDialog.Builder(a).setTitle(name).setItems(options,(d,i)->action.set(i)).show();}
    void saved(){
        body.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        go(1);
    }
    void field(String name,String value,Runnable fn){
        TextView text=item(name,value.isEmpty()?"未设置":value,null);
        View row=(View)text.getParent();
        row.setOnLongClickListener(v->{fn.run();return true;});
    }
    void editField(String name,String key,String value){
        EditText e=new EditText(a);e.setSingleLine();e.setBackground(null);
        e.setPadding(u.dp(26),u.dp(18),u.dp(26),u.dp(18));
        if(!key.equals("nick"))e.setInputType(8194);
        e.setText(value);e.selectAll();
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle(name).setView(e)
            .setNegativeButton("取消",null).setPositiveButton("完成",null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            String x=e.getText().toString().trim();
            try{
                if(key.equals("nick")){
                    if(x.isEmpty()||x.length()>24)throw new IllegalArgumentException();
                }else if(!x.isEmpty()){
                    float n=Float.parseFloat(x);
                    if(!(n>0&&n<=(key.equals("kg")?100:260)))throw new IllegalArgumentException();
                }
                if(key.equals("kg")){
                    float kg=x.isEmpty()?0:Float.parseFloat(x);
                    p.edit().putFloat(key,kg).apply();a.weight=kg;
                }else p.edit().putString(key,x).apply();
                dialog.dismiss();saved();
            }catch(IllegalArgumentException ex){e.setError("请检查输入范围");}
        });
        e.setOnEditorActionListener((v,id,event)->{dialog.getButton(-1).performClick();return true;});
    }
    void personal(){
        image(p.getString("avatar",""));
        String nick=p.getString("nick","卢小沐"),height=p.getString("height","");
        String kg=a.weight>0?""+(float)a.weight:"";
        field("昵称",nick,()->editField("昵称","nick",nick));
        String[] gender={"未设置","男","女"};
        field("性别",p.getString("sex","未设置"),()->choose("性别",gender,i->{p.edit().putString("sex",gender[i]).apply();saved();}));
        String birth=p.getString("birth","");
        field("出生日期",age(birth),()->{
            LocalDate dt=birth.isEmpty()?LocalDate.now().minusYears(30):LocalDate.parse(birth);
            DatePickerDialog picker=new DatePickerDialog(a,(v,y,m,d)->{
                p.edit().putString("birth",LocalDate.of(y,m+1,d).toString()).apply();saved();
            },dt.getYear(),dt.getMonthValue()-1,dt.getDayOfMonth());
            picker.getDatePicker().setMaxDate(System.currentTimeMillis());picker.show();
        });
        field("身高",height.isEmpty()?"":height+" cm",()->editField("身高 cm","height",height));
        field("体重",kg.isEmpty()?"":kg+" kg",()->editField("体重 kg","kg",kg));
        u.note(body,"长按对应项目可修改资料，点击头像更换照片。体重用于之后的热量估算。",DIM);
    }
    String age(String s){return s.isEmpty()?"未设置":s+" · "+Period.between(LocalDate.parse(s),LocalDate.now()).getYears()+"岁";}
    void deviceCard(){
        LinearLayout row=u.row(body,102);row.setBackground(u.surface(CARD,16,0));
        row.addView(new MillArt(a),u.dp(118),-1);
        LinearLayout text=u.column();text.setGravity(Gravity.CENTER_VERTICAL);
        text.addView(u.label("小乔 Smart Run",17,FG,true));
        device=u.label("",14,LIME,false);text.addView(device,-1,u.dp(35));
        u.flex(row,text,0);row.setOnClickListener(v->go(2));
    }
    void equipment(){
        String tn=a.bindings.treadmillName(),ta=a.bindings.treadmillAddress();
        body.addView(new MillArt(a),-1,u.dp(135));device=item(tn.isEmpty()?"小乔 Smart Run":tn,"",null);device.setTextColor(LIME);
        u.card(body,tn.isEmpty()?"未绑定跑步机":tn,(ta.isEmpty()?"请到 我的 → 设备绑定 扫描并选择设备":ta)+"\n软件版本   SDK 未提供");
        signal=item("扫描信号","",null);
        item("蓝牙诊断","查看交互",()->go(7));
        u.note(body,"断开蓝牙不会停止跑带。",DIM);
        sensors=u.key(u.row(body,78),"",15,CARD,LIME,()->{if(a.ble.active)a.ble.close("已断开");else a.connection();});
    }
    Goals calc(List<JSONArray> rows){
        Goals g=new Goals();
        for(JSONArray r:rows)if(r.optInt(14)==0&&r.optInt(13)!=3)g.add(date(r).toLocalDate(),r.optDouble(6),r.optLong(5));
        return g;
    }
    void goalLine(LinearLayout l,List<JSONArray> rows){
        Goals g=calc(rows);StringBuilder s=new StringBuilder();
        for(int i=0;i<Goals.names.length;i++)if(p.getBoolean("on"+i,true)){
            if(s.length()>0)s.append("   ");
            s.append(Goals.names[i]).append(" ").append(Goals.percent(g.actual[i],p.getInt("goal"+i,Goals.defaults[i]))).append("%");
        }
        if(s.length()>0)u.note(l,s.toString(),FG);
    }
    void goals(List<JSONArray> list){
        Goals g=calc(list);int count=Goals.names.length;
        int[] target=new int[count];Switch[] sw=new Switch[count];EditText[] fields=new EditText[count];
        for(int i=0;i<count;i++)target[i]=p.getInt("goal"+i,Goals.defaults[i]);
        int pct=Goals.percent(g.actual[0],target[0]);
        if(p.getBoolean("on0",true))body.addView(new View(a){
            protected void onDraw(Canvas c){
                Paint b=new Paint(1);float y=getHeight()/2f,x=getWidth()/2f,r=y*.8f;
                b.setStyle(Paint.Style.STROKE);b.setStrokeWidth(u.dp(8));b.setColor(LINE);c.drawCircle(x,y,r,b);
                b.setColor(LIME);c.drawArc(x-r,y-r,x+r,y+r,-90,3.6f*pct,false,b);
                b.setStyle(Paint.Style.FILL);b.setTextAlign(Paint.Align.CENTER);b.setTextSize(u.dp(26));c.drawText(pct+"%",x,y+u.dp(9),b);
            }
        },-1,u.dp(132));
        for(int i=0;i<count;i++){
            sw[i]=toggle(Goals.names[i]+"   已完成 "+fmt("%.1f",g.actual[i])+Goals.units[i],p.getBoolean("on"+i,true));
            fields[i]=input("目标 · "+Goals.units[i],""+target[i],true);
        }
        action("保存目标",()->{
            SharedPreferences.Editor e=p.edit();
            try{for(int i=0;i<count;i++){
                int n=Integer.parseInt(fields[i].getText().toString());if(!Goals.valid("goal"+i,n))throw new NumberFormatException();
                e.putInt("goal"+i,n).putBoolean("on"+i,sw[i].isChecked());
            }}catch(Exception ex){a.toast("请输入 1 至 10000 的整数");return;}
            e.apply();go(0);
        });
    }
    Switch toggle(String label,boolean on){
        Switch sw=new Switch(a);sw.setText(label);sw.setTextSize(15);sw.setTextColor(FG);sw.setChecked(on);u.tintSwitch(sw);body.addView(sw,-1,u.dp(52));return sw;
    }
    void option(String key,String label,boolean fallback){
        toggle(label,p.getBoolean(key,fallback)).setOnCheckedChangeListener((v,on)->{p.edit().putBoolean(key,on).apply();apply();});
    }
    private String[] stepLabels(){
        String[] values=new String[Workout.STEPS.length];
        for(int i=0;i<values.length;i++)values[i]=Workout.km(Workout.STEPS[i])+" km/h";
        return values;
    }
    void options(){
        section("快捷速度   km/h");LinearLayout l=u.row(body,50);
        for(int i=0;i<4;i++){int k=i;u.key(l,Workout.km(a.w.presets[i]),17,CARD,LIME,()->a.editPreset(k));}
        u.space(body,12);
        item("调速步长",Workout.km(a.w.step)+" km/h",()->choose("调速步长",stepLabels(),i->{
            p.edit().putInt("step",Workout.STEPS[i]).apply();apply();go(4);
        }));
        item("首页数据卡片",p.getInt("rows",4)*3+" 项",()->go(9));
        toggle("运动语音播报",a.courses.coach.enabled).setOnCheckedChangeListener((v,b)->{
            a.courses.coach.enabled=b;a.courses.prefs.edit().putBoolean("voice",b).apply();if(!b)a.courses.coach.silence();
        });
        item("播报间隔",intervals[p.getInt("interval",1)],()->choose("播报间隔",intervals,i->{p.edit().putInt("interval",i).apply();a.milestone=a.progressUnit();go(4);}));
        option("auto","课程自动调速 · 下次打开课程生效",false);
        section("心率分区");
        int estimate=HeartZones.estimate(p.getString("birth",""));
        int max=p.getInt("hrMax",estimate);
        item("最大心率",max==0?"请设置生日或手动输入":max+" bpm · "+(p.contains("hrMax")?"手动":"估算"),()->{
            NumberPicker picker=new NumberPicker(a);
            picker.setMinValue(100);picker.setMaxValue(240);picker.setValue(max==0?180:max);
            picker.setWrapSelectorWheel(false);
            new AlertDialog.Builder(a).setTitle("最大心率 bpm").setView(picker)
                .setNegativeButton("取消",null)
                .setNeutralButton("按年龄估算",(d,i)->{p.edit().remove("hrMax").apply();go(4);})
                .setPositiveButton("保存",(d,i)->{picker.clearFocus();p.edit().putInt("hrMax",picker.getValue()).apply();go(4);}).show();
        });
        option("hrBadge","显示运动状态",true);
        option("hrBar","显示心率分区条",true);
        u.note(body,"最大心率默认按 220 减年龄估算。分区仅表示估算强度，不测量实际燃脂量，也不改变调速目标。",DIM);
        section("心率自动调速");
        item("心率下限",p.getInt("hrLow",HeartAuto.DEFAULT_LOW)+" bpm",()->pickHeartRange(true));
        item("心率上限",p.getInt("hrHigh",HeartAuto.DEFAULT_HIGH)+" bpm",()->pickHeartRange(false));
        item("最高速度",Workout.km(p.getInt("hrMaxSpeed",HeartAuto.DEFAULT_MAX_SPEED))+" km/h",this::pickHeartMaxSpeed);
        int hrStep=p.getInt("hrStep",HeartAuto.DEFAULT_STEP);
        item("调速步长",Workout.km(hrStep)+" km/h",()->choose("心率调速步长",stepLabels(),i->{
            p.edit().putInt("hrStep",Workout.STEPS[i]).apply();
            a.courses.training.suspendHeart("设置已修改，等待重新采集心率");go(4);
        }));
        u.note(body,"低于下限逐级加速、高于上限逐级减速，最高不超过设定速度，最低 1.0 km/h。临时中断后，同一目标跑在前台恢复稳定运行且心率有效时重新等待 10 秒。手动关闭、结束或更换心率设备后不恢复。",DIM);
        option("awake","屏幕常亮",true);option("autosave","运动结束自动保存",true);
        u.note(body,"关闭后普通运动暂存到数据管理。目标跑在停机确认后自动保存。",DIM);
    }
    void pickHeartRange(boolean low){
        String key=low?"hrLow":"hrHigh";
        int cur=p.getInt(key,low?HeartAuto.DEFAULT_LOW:HeartAuto.DEFAULT_HIGH);
        NumberPicker pick=new NumberPicker(a);
        String[] vals=new String[HeartRate.MAX_BPM-HeartRate.MIN_BPM+1];
        for(int i=0;i<vals.length;i++)vals[i]=String.valueOf(HeartRate.MIN_BPM+i);
        pick.setMinValue(0);pick.setMaxValue(vals.length-1);pick.setDisplayedValues(vals);pick.setValue(cur-HeartRate.MIN_BPM);
        pick.setWrapSelectorWheel(false);pick.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        new AlertDialog.Builder(a).setTitle(low?"心率下限 bpm":"心率上限 bpm").setView(pick)
            .setNegativeButton("取消",null).setPositiveButton("保存",(d,i)->{
                int n=HeartRate.MIN_BPM+pick.getValue();
                int lo=low?n:p.getInt("hrLow",HeartAuto.DEFAULT_LOW),hi=low?p.getInt("hrHigh",HeartAuto.DEFAULT_HIGH):n;
                if(!HeartAuto.validZone(lo,hi)){a.toast("心率下限必须小于上限");return;}
                p.edit().putInt("hrLow",lo).putInt("hrHigh",hi).apply();
                a.courses.training.suspendHeart("设置已修改，等待重新采集心率");go(4);
            }).show();
    }
    void pickHeartMaxSpeed(){
        int cur=p.getInt("hrMaxSpeed",HeartAuto.DEFAULT_MAX_SPEED);
        NumberPicker pick=new NumberPicker(a);
        String[] vals=new String[111];
        for(int i=0;i<vals.length;i++)vals[i]=Workout.km(10+i)+" km/h";
        pick.setMinValue(0);pick.setMaxValue(vals.length-1);pick.setDisplayedValues(vals);pick.setValue(Math.max(0,Math.min(110,cur-10)));
        pick.setWrapSelectorWheel(false);pick.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        new AlertDialog.Builder(a).setTitle("心率自动调速最高速度").setView(pick)
            .setNegativeButton("取消",null).setPositiveButton("保存",(d,i)->{
                p.edit().putInt("hrMaxSpeed",10+pick.getValue()).apply();
                a.courses.training.suspendHeart("设置已修改，等待重新采集心率");go(4);
            }).show();
    }
    long size(boolean clear){
        long bytes=0;File[] files=a.getCacheDir().listFiles();
        if(files!=null)for(File f:files)if(f.getName().matches("[a-f0-9-]{36}\\.png")||f.getName().equals("run.png")){
            if(!clear||!f.delete())bytes+=f.length();
        }
        return bytes;
    }
    void management(List<JSONArray> list){
        int[] nums={list.size(),0,0,0};
        for(JSONArray r:list){if(r.optInt(14)==1)nums[1]++;if(r.optInt(13)==2)nums[2]++;if(r.optInt(13)==3)nums[3]++;}
        long bytes=0;for(String n:a.databaseList())bytes+=a.getDatabasePath(n).length();
        u.card(body,"本地数据库",fmt("%.2f MB",bytes/1048576.));
        for(int i=0;i<4;i++){int k=i;item(new String[]{"全部运动记录","空载测试","中断记录","待保存"}[i],nums[i]+" 条",()->a.records.manage(k));}
        section("备份与恢复");
        item("NAS 同步",nasStore.configured()?"WebDAV · HTTPS":"未配置",()->go(11));
        item("备份数据","JSON",()->a.records.files.pick(71));
        item("恢复数据","JSON",()->{if(a.ble.active||a.courses.training.active())a.toast("请先结束运动并断开设备");else a.records.files.pick(72);});
        item("导出运动记录","CSV",()->a.records.files.pick(73));
        u.note(body,"备份含外观设置、资料和体重，请妥善保管。恢复合并记录和课程，覆盖偏好及个人资料，课程自动调速将关闭。",DIM);
        item("清理分享缓存",fmt("%.1f KB",size(false)/1024.),()->{size(true);go(5);});
        item("清理诊断日志",fmt("%.1f KB",a.logs.bytes()/1024.),()->{a.logs.clear();a.journal.execute(()->a.runOnUiThread(()->{if(page==5&&a.tab==3)go(5);}));});
    }
    void refreshBindings(){
        if(a.isDestroyed()||a.tab!=3||page!=10)return;
        go(10);
    }
    void deviceHeader(TextView text,boolean heart){
        if(!u.glass){body.addView(text,-1,-2);return;}
        LinearLayout line=u.row(body,112);line.setBackground(u.surface(CARD,20,0));
        ImageView icon=new ImageView(a);icon.setImageDrawable(new NavIcon(heart?7:9,heart?PINK:MINT,u.dp(56)));
        line.addView(icon,u.dp(76),-1);
        text.setGravity(Gravity.CENTER_VERTICAL);text.setTextColor(heart?PINK:MINT);
        text.setAutoSizeTextTypeUniformWithConfiguration(11,17,1,1);u.flex(line,text,5);
    }
    void bindings(){
        treadmillBind=null;heartBind=null;
        section("跑步机设备");
        String ta=a.bindings.treadmillAddress();
        if(ta.isEmpty()){
            u.note(body,"未绑定。扫描附近蓝牙设备，点选你的跑步机后保存并尝试连接。只建立蓝牙连接，不会启动跑带。",DIM);
            if(a.ble.bindingScanning)u.note(body,"正在扫描附近蓝牙设备…",LIME);
            else u.key(u.row(body,48),"扫描并绑定跑步机",15,LIME,BG,()->a.ensureBluetooth(()->a.ble.scanNearby()));
            List<Treadmill.Found> list=a.ble.found();
            if(!list.isEmpty()){
                u.note(body,"请选择跑步机设备（信号越强越靠前）",LIME);
                for(Treadmill.Found f:list)u.key(u.row(body,52),f.name+"\n"+f.address+"   ·   "+f.rssi+" dBm",13,CARD,FG,()->confirmBindTreadmill(f));
            }
        }else{
            treadmillBind=u.label("",15,FG,true);treadmillBind.setGravity(Gravity.START);deviceHeader(treadmillBind,false);u.space(body,6);
            LinearLayout row=u.row(body,48);
            if(a.ble.active)u.key(row,"断开连接",14,CARD,FG,()->a.ble.close("已断开 · 断开蓝牙不会停车"));
            else u.key(row,"直接连接",14,LIME,BG,()->a.connection());
            boolean lockedBinding=a.ble.active||a.courses.training.active();
            TextView change=u.key(row,"更换绑定",14,CARD,LIME,()->confirmRebindTreadmill());
            TextView clear=u.key(row,"解除绑定",14,CARD,RED,()->confirmUnbindTreadmill());
            u.enable(change,!lockedBinding);u.enable(clear,!lockedBinding);
            if(lockedBinding)u.note(body,"训练中或跑步机连接中不能更换或解除绑定。",DIM);
            u.note(body,"已绑定后主界面连接直接使用此设备；找不到时不自动连接其他设备。",DIM);
        }
        u.space(body,14);section("心率设备");
        String ha=a.bindings.heartAddress();
        if(ha.isEmpty()){
            u.note(body,"未绑定。支持标准 BLE 心率服务（乐心手环5s）。只订阅读取心率，不向手环写入，也不启动跑步机。",DIM);
            if(a.heartSensor.scanning)u.note(body,"正在扫描附近蓝牙设备…",LIME);
            else if(a.heartSensor.connecting)u.note(body,"正在连接并验证标准心率服务…",LIME);
            else u.key(u.row(body,48),"扫描心率设备",15,LIME,BG,()->a.ensureBluetooth(()->a.heartSensor.scan()));
            List<HeartSensor.Entry> entries=a.heartSensor.found();
            if(!entries.isEmpty()&&!a.heartSensor.connecting){
                u.note(body,"请选择心率设备（优先选择带「心率服务」的设备）",LIME);
                for(HeartSensor.Entry e:entries)u.key(u.row(body,54),e.name+(e.hr?"   ·   心率服务":"")+"\n"+e.address+"   ·   "+e.rssi+" dBm",13,CARD,FG,()->confirmBindHeart(e));
            }
        }else{
            heartBind=u.label("",15,FG,true);heartBind.setGravity(Gravity.START);deviceHeader(heartBind,true);u.space(body,6);
            LinearLayout row=u.row(body,48);
            if(a.heartSensor.connected||a.heartSensor.connecting)u.key(row,"断开",14,CARD,RED,()->a.heartSensor.disconnect());
            else u.key(row,"直接连接",14,LIME,BG,()->a.ensureBluetooth(()->a.heartSensor.connectBound()));
            u.key(row,"更换绑定",14,CARD,LIME,()->confirmRebindHeart());
            u.key(row,"解除绑定",14,CARD,RED,()->confirmUnbindHeart());
            u.note(body,"心率自动调速开启时解除或更换绑定会立即退出自动调速，不会自动重新开启。",DIM);
        }
    }
    void confirmBindTreadmill(Treadmill.Found f){
        new AlertDialog.Builder(a).setTitle("绑定跑步机").setMessage(f.name+"\n"+f.address+"\n\n绑定后只建立蓝牙连接，不会启动跑带。")
            .setNegativeButton("取消",null).setPositiveButton("绑定",(d,w)->{
                a.ble.stopBindingScan();a.bindings.bindTreadmill(f.name,f.address);a.ble.scan();refreshBindings();
            }).show();
    }
    void confirmRebindTreadmill(){
        new AlertDialog.Builder(a).setTitle("更换跑步机绑定").setMessage("将解除当前绑定并重新扫描附近的蓝牙设备。")
            .setNegativeButton("取消",null).setPositiveButton("继续",(d,w)->{
                a.ble.stopBindingScan();if(a.ble.active)a.ble.close("已断开 · 请重新绑定");
                a.bindings.clearTreadmill();a.ensureBluetooth(()->a.ble.scanNearby());refreshBindings();
            }).show();
    }
    void confirmUnbindTreadmill(){
        new AlertDialog.Builder(a).setTitle("解除跑步机绑定").setMessage("解除后需要重新扫描绑定才能连接。已保存的运动记录不受影响。")
            .setNegativeButton("取消",null).setPositiveButton("解除",(d,w)->{
                a.ble.stopBindingScan();if(a.ble.active)a.ble.close("已断开 · 已解除跑步机绑定");
                a.bindings.clearTreadmill();refreshBindings();
            }).show();
    }
    void confirmBindHeart(HeartSensor.Entry e){
        new AlertDialog.Builder(a).setTitle("绑定心率设备").setMessage(e.name+"\n"+e.address+"\n\n将验证标准心率服务，收到有效心率后保存绑定。")
            .setNegativeButton("取消",null).setPositiveButton("绑定",(d,w)->{
                a.heartSensor.stopScan();a.heartSensor.connectCandidate(e.address,e.name);refreshBindings();
            }).show();
    }
    void confirmRebindHeart(){
        new AlertDialog.Builder(a).setTitle("更换心率设备绑定").setMessage("将解除当前绑定并重新扫描。正在使用的心率自动调速会退出。")
            .setNegativeButton("取消",null).setPositiveButton("继续",(d,w)->{
                a.courses.training.cancelHeartAuto("心率设备已更换，自动调速已退出");
                a.bindings.clearHeart();a.heartSensor.disconnect();
                a.ensureBluetooth(()->a.heartSensor.scan());refreshBindings();
            }).show();
    }
    void confirmUnbindHeart(){
        new AlertDialog.Builder(a).setTitle("解除心率设备绑定").setMessage("解除后心率卡片将显示 —，目标跑心率开关不可用。")
            .setNegativeButton("取消",null).setPositiveButton("解除",(d,w)->{
                a.courses.training.cancelHeartAuto("心率设备已解除，自动调速已退出");
                a.bindings.clearHeart();a.heartSensor.disconnect();refreshBindings();
            }).show();
    }
    AlertDialog nasBusy(String text){
        AlertDialog d=new AlertDialog.Builder(a).setMessage(text).setCancelable(false).create();d.show();return d;
    }
    void nasEdit(String title,String initial,boolean secret,TextDone done){
        EditText e=new EditText(a);e.setSingleLine();e.setTextSize(16);e.setTextColor(FG);e.setText(initial);
        if(secret)e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(a).setTitle(title).setView(e).setNegativeButton("取消",null).setPositiveButton("保存",(d,w)->done.done(e.getText().toString())).show();
    }
    void nas(){
        section("NAS 同步 · WebDAV / HTTPS");
        u.note(body,"同步包含全部运动记录、全部设置、个人信息、自建课程及跑步机/心率设备蓝牙绑定。仅连接你配置的 NAS，不接入其他云服务。",DIM);
        String url=nasStore.url(),user=nasStore.user(),pw=nasStore.password();
        item("WebDAV 目录地址",url.isEmpty()?"未设置":url,()->nasEdit("WebDAV 目录地址",nasStore.url(),false,s->{
            s=s.trim();if(!s.startsWith("https://")){a.toast("只支持 HTTPS WebDAV 地址");return;}
            String old=nasStore.url();
            if(!nasStore.save(s,nasStore.user(),nasStore.password(),s.equals(old)?nasStore.pin():"")){a.toast("保存失败，请检查系统密钥库");return;}
            go(11);
        }));
        item("用户名",user.isEmpty()?"未设置":user,()->nasEdit("WebDAV 用户名",nasStore.user(),false,s->{
            if(!nasStore.save(nasStore.url(),s.trim(),nasStore.password(),nasStore.pin())){a.toast("保存失败，请检查系统密钥库");return;}go(11);
        }));
        item("密码",pw.isEmpty()?"未设置":"已加密保存",()->nasEdit("WebDAV 密码（留空保持不变）","",true,s->{
            if(s.isEmpty())return;
            if(!nasStore.save(nasStore.url(),nasStore.user(),s,nasStore.pin())){a.toast("保存失败，请检查系统密钥库");return;}go(11);
        }));
        u.space(body,10);u.key(u.row(body,48),"测试连接并保存",16,LIME,BG,()->nasTest(nasStore.pin()));
        if(!nasStore.pin().isEmpty())u.key(u.row(body,42),"清除已信任证书指纹",13,CARD,DIM,()->{
            nasStore.save(nasStore.url(),nasStore.user(),nasStore.password(),"");go(11);
        });
        if(nasStore.configured()){
            Switch autoSync=new Switch(a);autoSync.setText("有变动时自动备份");autoSync.setTextColor(FG);
            autoSync.setChecked(nasStore.automatic());u.tintSwitch(autoSync);body.addView(autoSync,-1,u.dp(52));
            autoSync.setOnCheckedChangeListener((v,on)->{nasStore.automatic(on);go(11);});
            if(nasStore.automatic()){
                u.note(body,nasStore.baseline()==0?"请先测试连接或手动同步一次。":"距上次同步或首次验证超过 24 小时后，有变动才上传。运动中延后，系统调度可能延迟。",DIM);
                if(!nasStore.note().isEmpty())u.note(body,nasStore.note(),DIM);
            }
            u.space(body,10);
            u.key(u.row(body,48),"立即同步到 NAS",16,LIME,BG,()->nasSyncNow(false));
            u.space(body,6);
            u.key(u.row(body,48),"从 NAS 完整恢复",16,CARD,RED,()->nasRestoreNow());
            u.note(body,"完整恢复会用 NAS 最新快照覆盖本机记录、全部设置、个人信息、自建课程和蓝牙绑定；恢复前自动保留本机安全副本。",DIM);
        }
        if(nasStore.lastSync()>0){
            String time=new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.ROOT).format(new Date(nasStore.lastSync()));
            u.note(body,"上次同步："+time,DIM);
        }
        if(!url.isEmpty()||!user.isEmpty())u.key(u.row(body,42),"清除 NAS 配置",13,CARD,RED,()->new AlertDialog.Builder(a).setTitle("清除 NAS 配置").setMessage("只清除本机保存的地址、账号和密码，不删除 NAS 上的快照。")
            .setNegativeButton("取消",null).setPositiveButton("清除",(d,w)->{nasStore.clear();a.toast("已清除 NAS 配置");go(11);}).show());
    }
    void nasTest(String pin){
        if(nasStore.url().isEmpty()||nasStore.user().isEmpty()){a.toast("请先填写 NAS 地址和用户名");return;}
        AlertDialog busy=nasBusy("正在测试 NAS 连接…");
        nasSync.testConnection(nasStore.url(),nasStore.user(),nasStore.password(),pin==null?"":pin,(error,fingerprint)->{
            if(busy.isShowing())busy.dismiss();
            if(error==null){
                if(!nasStore.save(nasStore.url(),nasStore.user(),nasStore.password(),pin==null?"":pin)){a.toast("配置保存失败，请检查系统密钥库");return;}
                nasStore.verified();a.toast("连接成功，配置已保存");go(11);return;
            }
            if(fingerprint!=null&&!fingerprint.isEmpty()){
                new AlertDialog.Builder(a).setTitle("NAS HTTPS 证书不受系统信任")
                    .setMessage("SHA-256 指纹：\n"+fingerprint+"\n\n仅在确认这是你的飞牛 NAS 时信任。")
                    .setNegativeButton("取消",null).setPositiveButton("信任并保存",(d,w)->nasTest(fingerprint)).show();
            }else a.toast(error);
        });
    }
    void nasSyncNow(boolean force){
        if(a.courses.training.active()||a.journal.h!=null||a.w.phase==Workout.RUN||a.w.phase==1){a.toast("请先结束当前运动，保持待机后再同步");return;}
        AlertDialog busy=nasBusy(force?"正在覆盖同步到 NAS…":"正在同步到 NAS…");
        nasSync.syncToNas(force,(ok,conflict,msg)->{
            if(busy.isShowing())busy.dismiss();
            if(conflict){
                new AlertDialog.Builder(a).setTitle("NAS 已有其他快照").setMessage(msg+"\n\n是否用本机当前数据覆盖最新标记？旧快照文件仍保留。")
                    .setNegativeButton("取消",null).setPositiveButton("覆盖上传",(d,w)->nasSyncNow(true)).show();
            }else if(ok){a.toast(msg);go(11);}else a.toast(msg);
        });
    }
    void nasRestoreNow(){
        if(a.ble.active||a.heartSensor.connected||a.heartSensor.connecting||a.courses.training.active()||a.journal.h!=null||a.w.phase==Workout.RUN||a.w.phase==1){
            a.toast("请先结束训练并断开跑步机和心率设备");return;
        }
        new AlertDialog.Builder(a).setTitle("从 NAS 完整恢复").setMessage("本机全部记录、设置、个人资料、自建课程和蓝牙设备绑定将回滚到 NAS 最新快照。\n\n本机比快照多出的记录、课程和设置将被删除或覆盖。恢复前会在本机保留安全副本。")
            .setNegativeButton("取消",null).setPositiveButton("完整恢复",(d,w)->{
                AlertDialog busy=nasBusy("正在下载并完整恢复 NAS 快照…");
                nasSync.restoreLatest((ok,conflict,msg)->{
                    if(busy.isShowing())busy.dismiss();
                    a.toast(msg);
                    if(ok)a.profile.reload();
                });
            }).show();
    }
    void about(){
        ImageView icon=new ImageView(a);icon.setImageDrawable(a.getApplicationInfo().loadIcon(a.getPackageManager()));body.addView(icon,-1,u.dp(88));
        body.addView(u.label("乔跑   XQ RUN\nV"+BuildInfo.VERSION,22,FG,true),-1,u.dp(92));
        item("版本更新记录","",()->info("版本更新记录","当前版本 "+BuildInfo.VERSION+"\n\n• 沉浸式全屏与 NAS 变动自动备份\n• 新增局域网只读运动大屏\n• 新增外观设置：经典运动与灵动玻璃主题\n• NAS HTTPS WebDAV 一键同步与完整恢复\n• 运动仪表盘改版、课程心率分区、含 0.2 km/h 的六档步长\n• 跑步机与心率设备扫描绑定\n• 运动日历、每日目标、训练现场恢复\n\n完整历史见仓库 CHANGELOG.md"));
        item("开源项目致谢","",()->info("项目致谢","感谢 bejaylee/xiaoqiao-treadmill 提供参考。\n设备通信使用 OVICX 原厂组件，仅供个人设备测试。"));
        item("隐私说明","",()->info("隐私说明","默认本机存储。运动大屏默认自动开启，后台尽量保持。局域网内能访问地址的设备可直接通过明文 HTTP 查看运动、心率及近期统计，可在运动大屏中关闭。NAS 配置验证后默认启用有变动时自动备份，可在 我的→数据管理→NAS 同步 关闭。通过 HTTPS WebDAV 上传到自己的 NAS：快照包含全部运动记录、设置、个人资料及蓝牙设备绑定，不包含 NAS 密码或诊断日志，不接入其他服务器。NAS 密码由系统密钥库加密。诊断只采集应用可见的状态和属性。"));
        item("运行日志","",()->go(8));
    }
    void info(String title,String text){new AlertDialog.Builder(a).setTitle(title).setMessage(text).setPositiveButton("关闭",null).show();}
}
