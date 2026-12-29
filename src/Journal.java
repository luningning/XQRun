package local.xq.run;
import android.database.sqlite.*;
import android.database.Cursor;
import android.content.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;
import org.json.*;

final class Journal extends SQLiteOpenHelper {
    final Main a;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    History h;
    Lesson link;
    Journal(Main a){
        super(a,"history.db",null,1);this.a=a;
        execute(()->{
            SQLiteDatabase db=getWritableDatabase();
            db.execSQL("UPDATE runs SET status=2 WHERE status=0");
            totals();
        });
    }
    interface Job {void run() throws Exception;}
    void execute(Job j){
        worker.execute(()->{try{j.run();}catch(Exception e){
            android.util.Log.e("History","storage",e);
            a.runOnUiThread(()->a.toast("记录读写失败，请检查文件和可用空间"));
        }});
    }
    public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE runs(id TEXT PRIMARY KEY, start INTEGER, title TEXT, kg REAL, elapsed INTEGER, active INTEGER, meters REAL, pause INTEGER, peak INTEGER, mean INTEGER, power INTEGER, plan TEXT, progress INTEGER,status INTEGER,test INTEGER DEFAULT 0)");
        db.execSQL("CREATE TABLE points(id TEXT,t INTEGER,active INTEGER,m REAL,state INTEGER,v INTEGER,w INTEGER,goal INTEGER,PRIMARY KEY(id,t))");
        SharedPreferences p=a.getSharedPreferences("xqrun",0);
        db.execSQL("CREATE TABLE baseline(mm INTEGER,ms INTEGER)");
        db.execSQL("INSERT INTO baseline VALUES(?,?)",new Object[]{p.getLong("mm",0),p.getLong("active",0)});
    }
    public void onUpgrade(SQLiteDatabase db,int from,int to){throw new IllegalStateException();}
    void totals(){
        try(Cursor c=getReadableDatabase().rawQuery("SELECT mm/1000.0+coalesce(sum(meters),0),ms+coalesce(sum(active),0) FROM baseline LEFT JOIN runs ON test=0 AND status<>3",null)){
            c.moveToFirst();double m=c.getDouble(0);long ms=c.getLong(1);
            a.runOnUiThread(()->{if(h==null&&!a.isDestroyed()){
                a.w.totalMeters=m;a.w.totalMs=ms;a.save();
            }});
        }
    }
    void before(long time,int state,int v,int sec){
        Workout w=a.w;
        if(h!=null){
            if(GoalRun.stopped(state,v)){
                if(w.fresh(time)){
                    h.add(time-h.origin,h.active,h.meters,state,0,-1,h.progress);

                }
                finish(1);
            }
            else if(state==3&&w.phase==3&&sec>=0&&sec<w.seconds)finish(2);
        }
    }
    void frame(long time){
        Workout w=a.w;
        if(h==null){
            if(w.phase!=3||w.speed<=0||w.speed>120)return;
            h=new History();h.origin=time;h.kg=a.weight;
            if(a.courses.training.live()){
                link=a.courses.training.lesson;h.title=link.course.title;
                StringBuilder b=new StringBuilder();
                for(Course.Part p:link.course.parts)b.append(p.sec).append('/').append(p.speed).append(',');
                h.plan=link.run==null?b.toString():link.run.code();
            }
        }
        boolean change=h.state!=w.phase;
        h.add(time-h.origin,w.activeMs,w.meters,w.phase,w.speed,w.watts,link==null?0:link.elapsed);
        if(change||h.elapsed-h.lastSaved>=1000)persist(0);
    }
    void finish(int status){
        if(h==null)return;
        a.screen.finish(status,h);
        persist(status==1&&(link==null||link.run==null)&&!a.prefs.getBoolean("autosave",true)?3:status);h=null;link=null;
        a.w.ended=true;
    }
    void persist(int status){
        History r=h;r.lastSaved=r.elapsed;
        Object[] row={r.id,r.start,r.title,r.kg,r.elapsed,r.active,r.meters,r.pause,r.peak,r.mean(),r.maxPower,r.plan,r.progress,status};
        Object[] point={r.id,r.elapsed,r.active,r.meters,r.state,r.state==5?0:a.w.speed,r.state==5?-1:a.w.watts,link==null?-1:link.part().speed};
        execute(()->{
            SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
            try{
                db.execSQL("INSERT OR REPLACE INTO runs VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,0)",row);
                db.execSQL("INSERT OR REPLACE INTO points VALUES(?,?,?,?,?,?,?,?)",point);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            if(status!=0){
                totals();a.runOnUiThread(()->{
                    if(a.isDestroyed())return;
                    a.records.show();
                    NasJob.schedule(a,a.profile.nasStore);
                    if(a.tab==3&&a.profile.page==0)a.profile.go(0);
                });
            }
        });
    }
    JSONArray query(String sql,String... args)throws JSONException{
        JSONArray rows=new JSONArray();
        try(Cursor c=getReadableDatabase().rawQuery(sql,args)){
            while(c.moveToNext()){
                JSONArray row=new JSONArray();
                for(int i=0;i<c.getColumnCount();i++)row.put(c.getString(i));
                rows.put(row);
            }
        }
        return rows;
    }
    void edit(String id,boolean delete){
        execute(()->{
            SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
            try{
                if(delete)db.delete("points","id=?",new String[]{id});
                db.execSQL(delete?"DELETE FROM runs WHERE id=?":"UPDATE runs SET test=1-test,status=CASE WHEN status=3 THEN 1 ELSE status END WHERE id=?",new Object[]{id});
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            totals();a.runOnUiThread(()->{if(!a.isDestroyed()&&a.tab==2){a.records.selected.clear();a.records.page=a.records.from;a.records.show();a.render();}});
        });
    }
}
