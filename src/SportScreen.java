package local.xq.run;

import android.app.AlertDialog;
import android.net.*;
import android.os.SystemClock;
import java.net.*;
import java.io.*;
import java.time.*;
import java.util.*;
import org.json.*;

final class SportScreen {
    private final Main a;
    private ScreenServer server;
    private InetAddress bound;
    private long retry;
    private boolean enabled;
    private final Runnable monitor=new Runnable(){
        public void run(){
            if(!enabled||a.isDestroyed())return;
            long now=SystemClock.elapsedRealtime();
            InetAddress ip=address();
            if(bound!=null&&!bound.equals(ip)){stop();retry=0;}
            if(ScreenServer.shouldStart(enabled,ip!=null,running(),opening)&&now>=retry)open(ip);
            if(!a.inForeground())update(now);
            a.handler.postDelayed(this,a.inForeground()?2500:1000);
        }
    };
    void resume(){
        enabled=a.getSharedPreferences("local_screen",0).getBoolean("enabled",true);
        retry=0;a.handler.removeCallbacks(monitor);monitor.run();
    }
    private void enable(boolean value){
        a.getSharedPreferences("local_screen",0).edit().putBoolean("enabled",value).apply();
        if(!value)stop();
        resume();refresh();
    }
    String label(){return running()?"共享中":enabled?"自动共享":"已关闭";}
    private boolean opening;
    private int generation;
    private History session;
    private ScreenStats stats=new ScreenStats();
    private long next,until;
    private Lesson finishedLesson;
    private JSONObject summary;
    private HeartZones zones=new HeartZones();
    SportScreen(Main main){a=main;}
    boolean running(){return server!=null;}
    private void refresh(){if(a.inForeground()&&a.tab==3&&a.profile.page==0)a.profile.go(0);}
    void stop(){
        generation++;opening=false;bound=null;
        if(server!=null){server.close();server=null;refresh();}
        summary=null;finishedLesson=null;session=null;zones=new HeartZones();stats=new ScreenStats();next=0;
    }
    void show(){
        String state=running()?"电脑浏览器直接打开\n\n"+server.url+"\n\n按 F11 全屏。":
            enabled?"正在等待可用 Wi-Fi 和 8088 端口，将自动重试。":"已关闭自动共享。";
        new AlertDialog.Builder(a).setTitle("运动大屏")
            .setMessage(state+"\n\n自动共享会在连接 Wi-Fi 时开启，后台尽量保持。网络内可访问地址的设备无需验证即可查看心率和运动记录摘要。仅在可信网络使用。")
            .setPositiveButton("知道了",null)
            .setNegativeButton(enabled?"关闭自动共享":"开启自动共享",(v,i)->enable(!enabled)).show();
    }
    private InetAddress address(){
        ConnectivityManager cm=a.getSystemService(ConnectivityManager.class);
        Network n=cm.getActiveNetwork();
        if(n==null)return null;
        NetworkCapabilities caps=cm.getNetworkCapabilities(n);
        if(caps==null||!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN))return null;
        LinkProperties lp=cm.getLinkProperties(n);
        if(lp!=null)for(LinkAddress l:lp.getLinkAddresses()){
            InetAddress ip=l.getAddress();
            if(ip instanceof Inet4Address&&ip.isSiteLocalAddress())return ip;
        }
        return null;
    }
    private void open(InetAddress ip){
        bound=ip;
        int id=++generation;opening=true;
        new Thread(()->{
            try(InputStream in=a.getAssets().open("screen.html")){
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))!=-1)bytes.write(buf,0,n);
                ScreenServer s=new ScreenServer(ip,8088,bytes.toString("UTF-8"));
                a.runOnUiThread(()->{
                    if(id!=generation||a.isDestroyed()||!enabled){s.close();return;}
                    if(!ip.equals(address())){s.close();stop();return;}
                    opening=false;server=s;update(SystemClock.elapsedRealtime());refresh();
                });
            }catch(Exception e){a.runOnUiThread(()->{if(id==generation){opening=false;retry=SystemClock.elapsedRealtime()+5000;}});}
        },"screen-open").start();
    }
    void finish(int status,History h){
        if(!running())return;
        summary=null;
        if(status==1&&h==session){
            try{
                finishedLesson=a.courses.training.lesson;summary=new JSONObject(server.data);
                summary.put("starting",false).put("paused",false).put("auto","已结束").put("mode","运动总结").put("seconds",h.active/1000).put("meters",h.meters);
                until=SystemClock.elapsedRealtime()+60000;
            }catch(JSONException ignored){summary=null;}
        }
        next=0;
    }
    void update(long now){
        if(server==null||now<next)return;
        next=now+350;
        try{server.data=snapshot(now).toString();}
        catch(JSONException e){server.data="{}";}
    }
    private LocalDate energyDate;
    private DailyTotals energySource;
    private double savedEnergy;
    private long todayEnergy(History h){
        LocalDate date=LocalDate.now();
        if(energySource!=a.records.daily||!date.equals(energyDate)){
            energySource=a.records.daily;energyDate=date;savedEnergy=0;
            for(JSONArray r:a.records.rows){
                if(!DailyTotals.counts(r.optInt(13),r.optInt(14))||!Records.date(r).toLocalDate().equals(date))continue;
                if(!(r.optDouble(3)>0)){savedEnergy=-1;break;}
                savedEnergy+=r.optDouble(3)*r.optDouble(6)/1000;
            }
        }
        if(savedEnergy<0)return -1;
        if(h==null||!Instant.ofEpochMilli(h.start).atZone(ZoneId.systemDefault()).toLocalDate().equals(date))return Math.round(savedEnergy);
        return h.kg>0?Math.round(savedEnergy+h.kg*h.meters/1000):-1;
    }
    private JSONObject snapshot(long now)throws JSONException{
        Workout w=a.w;
        History h=a.journal.h;
        Training t=a.courses.training;
        Lesson s=t.live()?t.lesson:null;
        GoalRun g=s==null?null:s.run;
        boolean live=a.ble.received&&w.fresh(now);
        if(h!=null||s!=null&&s!=finishedLesson||now>=until||live&&w.phase==Workout.COUNTDOWN)summary=null;
        if(h!=session){session=h;stats=new ScreenStats();}
        int bpm=a.heart.value(now),max=a.prefs.getInt("hrMax",HeartZones.estimate(a.prefs.getString("birth","")));
        int low=a.prefs.getInt("hrLow",HeartAuto.DEFAULT_LOW),high=a.prefs.getInt("hrHigh",HeartAuto.DEFAULT_HIGH);
        int zone=zones.update(bpm,max,now);
        if(h!=null)stats.sample(h.active,live?w.speed:-1,live&&w.phase==Workout.RUN?bpm:-1,max);
        JSONObject o=summary==null?new JSONObject():summary;
        DailyTotals.Day day=t.todayTotals();
        o.put("background",!a.inForeground()).put("stamp",now).put("today",day.meters).put("duration",day.ms/1000).put("energy",todayEnergy(h))
            .put("live",live).put("status",live?w.status():"等待反馈").put("connected",a.ble.active)
            .put("fault",live?w.error:-1).put("person",live?w.person:-1).put("watts",live?w.watts:-1)
            .put("locked",w.locked).put("bpm",bpm).put("zone",zone<0?"—":HeartZones.names[zone]).put("max",max)
            .put("low",low).put("high",high).put("step",w.step).put("speed",live?w.speed:-1).put("target",live?w.target:-1);
        if(summary!=null)return o;
        o.put("starting",live&&w.phase==Workout.COUNTDOWN);
        boolean idle=h==null&&s==null&&!(live&&w.phase==Workout.COUNTDOWN);
        o.put("mode",idle?"待机":s==null?"自由跑":g==null?"课程训练":g.title())
            .put("paused",s!=null&&s.paused||live&&w.phase==Workout.PAUSE)
            .put("seconds",(g!=null?g.ms:s!=null?s.elapsed:h==null?0:h.active)/1000)
            .put("meters",h==null?0:h.meters).put("peak",h==null?0:w.peak)
            .put("kcal",h==null||h.kg<=0?-1:Math.round(h.kg*h.meters/1000))
            .put("mean",stats.valid==0?-1:Math.round((double)stats.sum/stats.valid)).put("highHr",stats.peak)
            .put("fat",stats.fat/1000).put("aero",stats.aerobic/1000).put("points",new JSONArray(stats.points));
        String auto="已关闭";
        if(t.heartAuto.wanted()){
            auto=!live||!t.heartAuto.enabled()||w.locked||w.error!=0?"等待设备稳定":bpm<0?"心率信号中断":
                t.heartAuto.warming(now)?"采集心率中":w.target>w.speed?"正在加速":w.target<w.speed?"正在减速":
                bpm<low?"心率偏低 · 监测中":bpm>high?"心率偏高 · 监测中":"心率达标 · 保持速度";
        }else if(s!=null&&g==null)auto=s.manual>0?"本段手动":s.auto?"课程自动":"手动";
        o.put("auto",auto);
        if(g!=null)o.put("goal",g.threshold).put("progress",g.percent()).put("left",g.left()).put("distance",g.distance);
        else if(s!=null){
            JSONArray plan=new JSONArray();
            for(Course.Part p:s.course.parts)plan.put(new JSONArray().put(p.sec).put(p.speed));
            o.put("title",s.course.title).put("stage",s.part().name).put("index",s.index+1)
                .put("remaining",s.remaining()).put("next",StageStrip.next(s)).put("total",s.course.seconds()).put("plan",plan);
        }
        if(idle){
            LocalDate date=LocalDate.now();
            JSONArray week=new JSONArray();
            for(int i=6;i>=0;i--)week.put(a.records.daily.get(date.minusDays(i)).meters);
            o.put("week",week);
            for(JSONArray r:a.records.rows)if(DailyTotals.counts(r.optInt(13),r.optInt(14))){
                o.put("recent",r.optString(2)+" · "+Records.dist(r.optDouble(6))+" km · "+Workout.clock(r.optLong(5)/1000));break;
            }
        }
        return o;
    }
}
