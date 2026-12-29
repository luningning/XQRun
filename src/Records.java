package local.xq.run;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import org.json.*;
import static local.xq.run.Ui.*;
import static local.xq.run.Workout.*;

final class Records {
    final Main a;final Ui u;final Journal db;final Archive files;
    final ScrollView view;final LinearLayout body;
    LocalDate day=LocalDate.now(),anchor=day;
    int page,period=1,metric,chart,template,revision,limit=30,from;
    boolean hide;
    JSONArray run,points,base;
    DailyTotals daily=new DailyTotals();
    ArrayList<JSONArray> rows=new ArrayList<>();
    Records(Main a){
        this.a=a;u=a.ui;db=a.journal;files=new Archive(this);
        view=new ScrollView(a){
            float sx,sy;
            public boolean dispatchTouchEvent(MotionEvent e){
                if(e.getAction()==0){sx=e.getX();sy=e.getY();}
                if(base!=null&&page<2&&e.getAction()==1&&Math.abs(e.getX()-sx)>u.dp(64)&&Math.abs(e.getY()-sy)<u.dp(42)){
                    int k=e.getX()<sx?1:0;
                    e.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(e);
                    if(k!=page)go(k);return true;
                }
                return super.dispatchTouchEvent(e);
            }
        };body=u.column();view.addView(body);
        int p=u.dp(16);body.setPadding(p,p,p,p);
    }
    static String fmt(String f,Object... args){return String.format(Locale.ROOT,f,args);}
    static LocalDateTime date(JSONArray r){return LocalDateTime.ofInstant(Instant.ofEpochMilli(r.optLong(1)),ZoneId.systemDefault());}
    static String stamp(JSONArray r){return date(r).format(DateTimeFormatter.ofPattern("yyyy-MM-dd  HH:mm"));}
    static String dist(double m){return fmt("%.2f",m/1000);}
    static String time(long t){return clock(t/1000);}
    static double avg(double m,long t){return t>0?3600*m/t:0;}
    static String heat(JSONArray r){return r.optDouble(3)>0?Math.round(r.optDouble(3)*r.optDouble(6)/1000)+" kcal":"—";}
    static String power(int p){return p<0?"—":p+" W";}
    void show(){
        int n=++revision;
        db.execute(()->{
            JSONArray result=db.query("SELECT * FROM runs WHERE status<>0 ORDER BY start DESC");
            JSONArray old=db.query("SELECT * FROM baseline").getJSONArray(0);
            a.runOnUiThread(()->{
                if(n!=revision||a.isDestroyed())return;
                rows.clear();base=old;DailyTotals index=new DailyTotals();
                for(int i=0;i<result.length();i++){
                    JSONArray r=result.optJSONArray(i);rows.add(r);
                    index.addRun(date(r).toLocalDate(),r.optDouble(6),r.optLong(5),r.optInt(13),r.optInt(14));
                }
                daily=index;
                if(a.tab!=2)return;
                draw();if(page<2)view.post(()->{if(page<2)view.scrollTo(0,offsets[page]);});
            });
        });
    }
    void open(JSONArray r){
        int n=++revision;
        db.execute(()->{
            JSONArray samples=db.query("SELECT * FROM points WHERE id=? ORDER BY t",r.optString(0));
            a.runOnUiThread(()->{if(!a.isDestroyed()&&n==revision&&a.tab==2){
                run=r;points=samples;from=page;chart=0;go(2);
            }});
        });
    }
    int lastTab,filter;
    final int[] offsets=new int[2];
    final Set<String> selected=new HashSet<>();
    void go(int p){
        if(page<2&&p==page)offsets[page]=0;
        if(page<2&&p!=page)offsets[page]=view.getScrollY();
        revision++;page=p;if(page<2)lastTab=page;
        draw();a.render();
        if(p<2)view.post(()->view.scrollTo(0,offsets[p]));
    }
    boolean back(){
        if(page<2)return false;
        if(page==4){selected.clear();a.select(3);a.profile.go(5);return true;}
        go(page==3?2:from);return true;
    }
    void manage(int kind){
        filter=kind;selected.clear();a.select(2);page=4;show();a.render();
    }
    void draw(){
        body.removeAllViews();view.scrollTo(0,0);
        if(page<2&&u.glass){
            TextView heading=u.label(page==0?"运动记录":"运动日历",29,FG,true);
            heading.setGravity(Gravity.CENTER_VERTICAL);body.addView(heading,-1,u.dp(54));
        }
        LinearLayout bar=u.row(body,48);
        if(page<2){
            for(int i=0;i<2;i++){
                int k=i;LinearLayout col=u.column();u.flex(bar,col,0);
                if(u.glass){
                    col.setBackground(u.surface(k==page?LIME:CARD,23,0));
                    col.addView(u.label(k==0?"运动记录":"运动日历",16,k==page?BG:FG,true),-1,-1);
                }else col.addView(u.label(k==0?"运动记录":"运动日历",21,k==page?FG:DIM,true),-1,u.dp(41));
                if(page==i&&!u.glass){
                    View indicator=new View(a);indicator.setBackground(u.surface(LIME,2,0));
                    col.setGravity(Gravity.CENTER_HORIZONTAL);col.addView(indicator,u.dp(74),u.dp(3));
                }
                col.setOnClickListener(v->{if(k!=page)go(k);});
            }
        }else{
            u.arrow(bar,this::back);
            u.flex(bar,u.label(page==2?"运动详情":page==3?"分享预览":"记录管理",20,FG,true),0);bar.addView(new View(a),u.dp(48),-1);
        }
        u.space(body,16);
        if(db.h!=null&&page<2)u.note(body,"运动记录中",LIME);
        if(page==0)overview();
        if(page==1)calendar();
        if(page==2)detail();
        if(page==3)poster();
        if(page==4){
            if(filter==3)u.note(body,"勾选记录后点恢复计入，加入正式统计。",DIM);
            chips("全部 空载测试 中断 待保存",filter,k->{filter=k;selected.clear();draw();});
            ArrayList<JSONArray> items=new ArrayList<>();
            for(JSONArray r:rows)if(filter==0||filter==1&&r.optInt(14)==1||filter==2&&r.optInt(13)==2||filter==3&&r.optInt(13)==3)items.add(r);
            LinearLayout l=u.row(body,44);
            u.key(l,"标为测试",13,CARD,FG,()->batch(1));
            u.key(l,"恢复计入",13,CARD,LIME,()->batch(0));
            TextView del=u.key(l,"长按删除",13,CARD,RED,()->a.toast("勾选后长按删除"));
            del.setOnLongClickListener(v->{batch(-1);return true;});list(items);
        }
    }
    void batch(int mode){
        if(selected.isEmpty()){a.toast("请勾选记录");return;}
        Set<String> ids=new HashSet<>(selected);selected.clear();
        db.execute(()->{
            android.database.sqlite.SQLiteDatabase sql=db.getWritableDatabase();sql.beginTransaction();
            try{
                for(String id:ids){
                    if(mode<0){
                        sql.delete("points","id=?",new String[]{id});sql.delete("runs","id=?",new String[]{id});
                    }else sql.execSQL("UPDATE runs SET test=?,status=CASE WHEN status=3 THEN 1 ELSE status END WHERE id=?",new Object[]{mode,id});
                }
                sql.setTransactionSuccessful();
            }finally{sql.endTransaction();}
            db.totals();a.runOnUiThread(()->{if(!a.isDestroyed()&&page==4)show();});
        });
    }
    interface Choice{void pick(int i);}
    void chips(String labels,int selected,Choice action){
        LinearLayout row=u.row(body,40);int i=0;
        for(String text:labels.split(" ")){
            final int k=i++;
            u.key(row,text,13,k==selected?LIME:CARD,k==selected?BG:FG,()->action.pick(k));
        }
        u.space(body,12);
    }
    void arrows(String text,Choice change){
        LinearLayout l=u.row(body,44);
        u.key(l,"‹",20,CARD,FG,()->change.pick(-1));
        l.addView(u.label(text,15,FG,true),u.dp(178),-1);
        u.key(l,"›",20,CARD,FG,()->change.pick(1));u.space(body,12);
    }
    void list(List<JSONArray> src){
        if(src.isEmpty())u.card(body,"暂无运动记录","连接跑步机运动，结束后自动保存。");
        int i=0;
        for(JSONArray r:src){
            if(i++>=limit)break;
            if(page==4){
                CheckBox box=new CheckBox(a);String id=r.optString(0);box.setText("选择  ·  "+stamp(r));box.setChecked(selected.contains(id));
                box.setOnCheckedChangeListener((v,b)->{if(b)selected.add(id);else selected.remove(id);});body.addView(box);
            }
            int at=body.getChildCount();
            String tag=(r.optInt(13)==3?"待保存 · ":"")+(r.optInt(14)==1?"测试 · ":"")+(r.optInt(13)==2?"中断 · ":"");
            if(u.glass){
                LinearLayout tile=u.column();tile.setBackground(u.surface(CARD,18,0));
                tile.setPadding(u.dp(14),u.dp(10),u.dp(14),u.dp(10));
                body.addView(tile,-1,-2);
                LinearLayout header=u.row(tile,32);
                TextView name=u.label(tag+r.optString(2),16,FG,true);
                name.setGravity(Gravity.CENTER_VERTICAL);u.flex(header,name,0);
                header.addView(u.label(stamp(r)+"  ›",12,DIM,false));
                LinearLayout data=u.row(tile,36);
                u.flex(data,u.label(dist(r.optDouble(6))+" km",16,MINT,true),0);
                u.flex(data,u.label(time(r.optLong(5)),15,GOLD,true),0);
                u.flex(data,u.label(heat(r),14,ORANGE,true),0);
                tile.addView(u.label("配速  "+pace(avg(r.optDouble(6),r.optLong(5)))+" /km   ·   热量为估算值",12,DIM,false));
                u.space(body,9);
            }else u.card(body,(r.optString(11).isEmpty()?"›   ":"▥   ")+dist(r.optDouble(6))+" km    "+time(r.optLong(5)),tag+r.optString(2)+"    "+stamp(r)+"\n"+
                pace(avg(r.optDouble(6),r.optLong(5)))+" /km     ·     "+heat(r)+"   估算     ›");
            body.getChildAt(at).setOnClickListener(v->open(r));
        }
        if(src.size()>limit)u.key(u.row(body,46),"加载更多",14,CARD,LIME,()->{int y=view.getScrollY();limit+=30;draw();view.post(()->view.scrollTo(0,y));});
    }
    void overview(){
        chips("周 月 年 全部",period,k->{period=k;anchor=LocalDate.now();go(0);});
        LocalDate first=period==0?anchor.with(DayOfWeek.MONDAY):period==1?anchor.withDayOfMonth(1):anchor.withDayOfYear(1);
        if(period==3)for(JSONArray r:rows)if(r.optInt(14)==0&&date(r).toLocalDate().isBefore(first))first=date(r).toLocalDate().withDayOfYear(1);
        final LocalDate start=first;
        int count=period==0?7:period==1?start.lengthOfMonth():period==2?12:LocalDate.now().getYear()-start.getYear()+1;
        if(period!=3)arrows(period==0?start+" 起":period==1?YearMonth.from(start).toString():start.getYear()+" 年",k->{
            LocalDate next=period==0?start.plusWeeks(k):period==1?start.plusMonths(k):start.plusYears(k);
            if(!next.isAfter(LocalDate.now())){anchor=next;go(0);}
        });
        double m=0,cal=0;long ms=0;boolean known=true;
        double[] bars=new double[count];boolean[] unknown=new boolean[count];
        List<JSONArray> picked=new ArrayList<>();
        for(JSONArray r:rows){
            LocalDate d=date(r).toLocalDate();if(d.isBefore(start)||r.optInt(14)!=0||r.optInt(13)==3)continue;
            int i=period<2?(int)(d.toEpochDay()-start.toEpochDay()):period==2?(d.getYear()-start.getYear())*12+d.getMonthValue()-1:d.getYear()-start.getYear();
            if(i>=count)continue;
            picked.add(r);double x=r.optDouble(6),kg=r.optDouble(3);long t=r.optLong(5);
            m+=x;ms+=t;cal+=kg*x/1000;if(kg<=0){known=false;unknown[i]=true;}
            bars[i]+=metric==0?x/1000:metric==1?t/60000.:kg*x/1000;
        }
        LinearLayout box=u.column();box.setBackground(u.surface(CARD,20,0));body.addView(box,-1,-2);
        u.space(box,18);box.addView(u.label(dist(m)+" km",38,u.color(LIME,MINT),true));
        u.note(box,picked.size()+" 次运动      "+time(ms)+"      "+(known?Math.round(cal)+" kcal 估算":"热量 —"),FG);
        u.note(box,fmt("均速  %.1f km/h       均配速  %s",avg(m,ms),pace(avg(m,ms))),DIM);
        if(period==3&&base.optLong(0)+base.optLong(1)>0)u.note(box,"另有升级前累计  "+dist(base.optDouble(0)/1000)+" km · "+time(base.optLong(1)),DIM);
        u.space(body,14);chips("距离 时长 热量",metric,k->{metric=k;draw();});
        TextView label=u.label(metric==2&&!known?"部分记录缺少体重，仅绘制已知热量":"点击柱形查看数据",13,DIM,false);
        LinearLayout plot=u.row(body,122);plot.setGravity(Gravity.BOTTOM);
        double max=0;for(double v:bars)max=Math.max(max,v);
        for(int j=0;j<count;j++){
            int i=j;View bar=new View(a);
            int height=max==0?2:Math.max(2,(int)(118*bars[i]/max));
            bar.setBackground(u.surface(bars[i]>0?u.color(LIME,metric==0?MINT:metric==1?GOLD:ORANGE):LINE,4,0));
            LinearLayout cell=u.column();cell.setGravity(Gravity.BOTTOM);cell.addView(bar,-1,u.dp(height));u.flex(plot,cell,count>15?1:3);
            cell.setOnClickListener(v->label.setText((period<2?start.plusDays(i):period==2?start.plusMonths(i).getMonthValue()+"月":start.getYear()+i+"年")+"   "+
              (metric==2&&unknown[i]?"热量不完整":fmt("%.2f",bars[i])+new String[]{" km"," 分钟"," kcal"}[metric])));
        }
        body.addView(label,-1,u.dp(38));a.profile.goalLine(body,rows);u.note(body,"最近运动   /   "+picked.size(),LIME);list(picked);
    }
    static final class DayRing extends android.graphics.drawable.Drawable {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final long ms;
        DayRing(long ms,int width){this.ms=ms;paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(width);paint.setStrokeCap(Paint.Cap.ROUND);}
        public void draw(Canvas c){
            if(ms<0)return;
            Rect b=getBounds();float x=b.exactCenterX(),y=b.exactCenterY(),r=Math.min(x,y)-paint.getStrokeWidth();
            if(r<=0)return;
            paint.setColor(0xff16463f);c.drawCircle(x,y,r,paint);
            paint.setColor(MINT);c.drawArc(x-r,y-r,x+r,y+r,-90,Math.min(360,ms/10000f),false,paint);
        }
        public void setAlpha(int a){paint.setAlpha(a);}
        public void setColorFilter(ColorFilter f){paint.setColorFilter(f);}
        public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    void calendar(){
        YearMonth ym=YearMonth.from(day);
        arrows(ym.toString(),k->{day=ym.plusMonths(k).atDay(1);go(1);});
        List<JSONArray> chosen=new ArrayList<>();
        for(JSONArray r:rows)if(DailyTotals.counts(r.optInt(13),r.optInt(14))&&date(r).toLocalDate().equals(day))chosen.add(r);
        int n=0,best=0,streak=0;LocalDate last=null;
        for(LocalDate d:daily.days.keySet()){
            if(ym.equals(YearMonth.from(d)))n++;
            streak=last!=null&&d.equals(last.plusDays(1))?streak+1:1;last=d;best=Math.max(streak,best);
        }
        if(last==null||last.isBefore(LocalDate.now().minusDays(1)))streak=0;
        u.note(body,"本月 "+n+" 天     连续 "+streak+" 天     最长 "+best+" 天",LIME);
        LinearLayout line=u.row(body,34);
        for(char c:"一二三四五六日".toCharArray())u.flex(line,u.label(""+c,13,DIM,false),0);
        int offset=ym.atDay(1).getDayOfWeek().getValue()-1;
        for(int i=0;i<42;i++){
            if(i%7==0){u.space(body,4);line=u.row(body,39);}
            int num=i-offset+1;
            if(num<1||num>ym.lengthOfMonth()){u.flex(line,new View(a),2);continue;}
            LocalDate d=ym.atDay(num);long ms=daily.days.containsKey(d)?daily.get(d).ms:-1L;
            int level=ms<0?0:ms<900000?1:ms<1800000?2:ms<3600000?3:4;
            TextView cell=u.label(""+num,14,level>2?BG:FG,true);
            cell.setBackground(u.surface(new int[]{CARD,0xff344728,0xff527230,0xff95c938,LIME}[level],10,d.equals(day)?FG:0));
            if(u.glass){
                boolean selected=d.equals(day);
                cell.setTextColor(selected?BG:FG);
                cell.setBackground(selected?u.surface(LIME,13,0):new DayRing(ms,u.dp(3)));
            }
            cell.setOnClickListener(v->{day=d;go(1);});u.flex(line,cell,2);
        }
        u.note(body,u.glass?"每日运动时长 · 满环为 60 分钟":"运动时长   浅 → 亮     15 / 30 / 60 分钟",DIM);
        DailyTotals.Day stat=daily.get(day);
        if(u.glass){
            double kcal=0;boolean known=true;
            for(JSONArray row:chosen){
                double kg=row.optDouble(3);
                if(kg<=0)known=false;else kcal+=kg*row.optDouble(6)/1000;
            }
            u.note(body,day.toString(),FG);
            LinearLayout summary=u.row(body,68);
            summary.setBackground(u.surface(CARD,18,0));
            u.flex(summary,u.label(dist(stat.meters)+" km",15,MINT,true),1);
            u.flex(summary,u.label(time(stat.ms),15,GOLD,true),1);
            u.flex(summary,u.label(known?Math.round(kcal)+" kcal":"—",15,ORANGE,true),1);
            u.space(body,10);
        }else u.note(body,day+"    当日累计距离 "+dist(stat.meters)+" km    累计时间 "+time(stat.ms),LIME);
        list(chosen);
    }
    void detail(){
        JSONArray r=run;long t=r.optLong(5);double m=r.optDouble(6);
        u.card(body,r.optString(2),stamp(r)+(r.optInt(13)==2?"   ·  中断":"")+(r.optInt(14)==1?"   ·  测试":""));
        body.addView(u.label(dist(m)+" km",36,LIME,true),-1,u.dp(66));
        u.card(body,time(t)+"   ·   "+pace(avg(m,t))+" /km",
           "总经过 "+time(r.optLong(4))+"     暂停 "+time(r.optLong(7))+"\n"+
           fmt("均速 %.1f    最高 %s km/h",avg(m,t),km(r.optInt(8)))+"\n设备功率  均值 "+power(r.optInt(9))+"   峰值 "+power(r.optInt(10))+"\n热量估算  "+heat(r));
        GoalRun goal=GoalRun.parse(r.optString(11));
        if(goal!=null){
            goal.update(t,m);
            u.card(body,goal.title(),goal.summary()+"\n起始设定 "+Workout.km(goal.speed)+" km/h");
        }else if(!r.optString(11).isEmpty()){
            long plan=0;int done=0;String[] parts=r.optString(11).split(",");
            for(String p:parts){plan+=Long.parseLong(p.split("/")[0])*1000;if(plan<=r.optLong(12))done++;}
            u.card(body,"课程完成 "+(100*r.optLong(12)/plan)+"%","计划 "+time(plan)+"     实际进度 "+time(r.optLong(12))+"\n完成 "+done+" / "+parts.length+" 段"+(done<parts.length?" · 提前结束":"")+"\n绿线 实际速度    白线 计划速度");
        }
        chips("速度 配速 功率",chart,k->{chart=k;draw();});
        TextView hint=u.label("按住曲线查看采样   ·   灰色为暂停",13,DIM,false);
        body.addView(new Trace(this,hint),-1,u.dp(150));body.addView(hint,-1,u.dp(42));
        u.key(u.row(body,48),"生成分享卡",16,LIME,BG,()->go(3));
        u.note(body,"公里分段       用时       均速 km/h",LIME);
        History splits=new History();
        for(int i=0;i<points.length();i++){
            JSONArray p=points.optJSONArray(i);
            splits.add(p.optLong(1),p.optLong(2),p.optDouble(3),p.optInt(4),p.optInt(5),p.optInt(6),0);
        }
        long best=splits.splits.isEmpty()?0:Collections.min(splits.splits);int n=0;
        for(long dt:splits.splits)u.note(body,fmt("%02d km         %s       %.2f   %s",++n,time(dt),avg(1000,dt),dt==best?"最快":""),dt==best?LIME:FG);
        if(m-n*1000>.001)u.note(body,fmt("尾段 %.0f m     %s     %.2f",m-n*1000,time(t-splits.splitAt),avg(m-n*1000,t-splits.splitAt)),DIM);
    }
    void poster(){
        chips("极简 跑道 数据",template,k->{template=k;draw();});
        ImageView image=new ImageView(a);image.setAdjustViewBounds(true);
        image.setImageBitmap(files.poster());body.addView(image,-1,-2);
        u.key(u.row(body,44),hide?"显示日期":"隐藏日期",14,CARD,FG,()->{hide=!hide;draw();});
        u.space(body,10);LinearLayout l=u.row(body,48);
        u.key(l,"保存图片",15,LIME,BG,()->files.pick(74));
        u.key(l,"分享",15,CARD,LIME,files::share);
    }
}
