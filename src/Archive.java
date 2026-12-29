package local.xq.run;
import android.content.*;
import android.graphics.*;
import android.database.*;
import android.database.sqlite.*;
import android.net.Uri;
import android.util.JsonReader;
import android.util.JsonWriter;
import java.io.*;
import java.util.*;
import org.json.*;
import static local.xq.run.Records.*;
import static local.xq.run.Ui.*;

final class Archive {
    final Records r;final Main a;final Journal db;
    Archive(Records r){this.r=r;a=r.a;db=r.db;}
    Bitmap poster(){
        JSONArray s=r.run;Bitmap b=Bitmap.createBitmap(1080,1350,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);c.drawColor(BG);Paint p=new Paint(1);
        if(r.template==1){
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(11);p.setColor(0xff3e5026);
            for(int n=0;n<9;n++)c.drawCircle(1120,1190,320+58*n,p);
            p.setStyle(Paint.Style.FILL);
        }
        p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(43);p.setColor(LIME);
        c.drawText("乔跑    /    XQ RUN",78,118,p);
        p.setColor(FG);p.setTextSize(48);
        c.drawText(s.optString(2),78,262,p);
        if(!r.hide){p.setTextSize(35);p.setColor(DIM);c.drawText(stamp(s),78,330,p);}
        p.setColor(LIME);p.setTextSize(155);c.drawText(dist(s.optDouble(6))+" km",68,542,p);
        p.setTextSize(55);p.setColor(FG);
        c.drawText(time(s.optLong(5))+"     "+Workout.pace(avg(s.optDouble(6),s.optLong(5)))+" /km",78,686,p);
        p.setTextSize(38);c.drawText("估算热量   "+heat(s),78,794,p);
        if(r.template==2){
            c.save();c.translate(78,850);int old=r.chart;r.chart=0;Trace.drawPlot(c,r,920,213,-1);r.chart=old;c.restore();
            History h=new History();
            for(int i=0;i<r.points.length();i++){
                JSONArray x=r.points.optJSONArray(i);h.add(x.optLong(1),x.optLong(2),x.optDouble(3),x.optInt(4),x.optInt(5),x.optInt(6),0);
            }
            p.setTextSize(32);c.drawText("速度曲线   /   峰值 "+Workout.km(s.optInt(8))+" km/h",78,1130,p);
            for(int i=0;i<Math.min(4,h.splits.size());i++)c.drawText((i+1)+"km "+time(h.splits.get(i)),78+230*i,1230,p);
        }
        return b;
    }
    void pick(int code){
        Intent i=new Intent(code==72?Intent.ACTION_OPEN_DOCUMENT:Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(code==74?"image/png":code==73?"text/csv":"application/json");
        if(code!=72)i.putExtra(Intent.EXTRA_TITLE,"XQRun-"+System.currentTimeMillis()+(code==74?".png":code==73?".csv":".json"));
        try{a.startActivityForResult(i,code);}catch(ActivityNotFoundException e){a.toast("未找到文件管理器");}
    }
    void share(){
        Bitmap b=poster();
        db.execute(()->{
            String name=UUID.randomUUID().toString()+".png";
            Uri uri=PosterProvider.uri(name);
            File[] old=a.getCacheDir().listFiles();
            if(old!=null)for(File f:old)if(f.getName().matches("[a-f0-9-]{36}\\.png")&&System.currentTimeMillis()-f.lastModified()>86400000L)f.delete();
            try(OutputStream out=new FileOutputStream(new File(a.getCacheDir(),name))){writeImage(b,out);}
            a.runOnUiThread(()->{
                Intent i=new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM,uri);
                i.setClipData(ClipData.newRawUri("run",uri));i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                a.startActivity(Intent.createChooser(i,"分享运动"));
            });
        });
    }
    void writeImage(Bitmap b,OutputStream out)throws IOException{
        if(!b.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException();
        b.recycle();
    }
    void handle(int code,Uri uri){
        Bitmap b=code==74?poster():null;
        db.execute(()->{
            int n=0;
            if(code==72){
                if(a.ble.active||a.courses.training.active())throw new IOException();
                try(JsonReader in=new JsonReader(new BufferedReader(new InputStreamReader(a.getContentResolver().openInputStream(uri),"UTF-8")))){
                    n=restore(in);
                }
                db.totals();
            }else try(OutputStream out=a.getContentResolver().openOutputStream(uri,"wt")){
                if(code==74)writeImage(b,out);
                else try(Writer w=new BufferedWriter(new OutputStreamWriter(out,"UTF-8"))){
                    if(code==73)csv(w);else backup(new JsonWriter(w));
                }
            }
            String msg=code==72?"新增 "+n+" 条运动记录":"已保存";
            a.runOnUiThread(()->{a.toast(msg);if(code==72&&!a.isDestroyed()){a.profile.reload();}});
        });
    }
    void csv(Writer w)throws Exception{
        w.write("\ufeff日期,运动名称,有效毫秒,距离米,暂停毫秒,经过毫秒,峰值速度km/h,平均功率W,最大功率W,估算热量,状态,测试\r\n");
        try(Cursor c=db.getReadableDatabase().rawQuery("SELECT * FROM runs WHERE status<>0 ORDER BY start DESC",null)){
            while(c.moveToNext()){
                String title=c.getString(2).replace("\"","\"\"");
                if(title.matches("(?s)^[\\s=+@-].*"))title="'"+title;
                w.write(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ROOT).format(new Date(c.getLong(1)))+",\""+title+"\","+c.getLong(5)+","+c.getDouble(6)+","+c.getLong(7)+","+c.getLong(4)+","+c.getInt(8)/10.0+","+c.getInt(9)+","+c.getInt(10)+","+(c.getDouble(3)>0?Math.round(c.getDouble(3)*c.getDouble(6)/1000):"")+","+(c.getInt(13)==2?"中断":c.getInt(13)==3?"待保存":"完成")+","+c.getInt(14)+"\r\n");
            }
        }
    }
    static void writeRow(JsonWriter out,Cursor c)throws IOException{
        out.beginArray();for(int i=0;i<c.getColumnCount();i++)out.value(c.getString(i));out.endArray();
    }
    void backup(JsonWriter out)throws Exception{
        backup(out,db.getReadableDatabase(),Extras.snapshot(a));
    }
    static void backup(JsonWriter out,SQLiteDatabase sql,JSONObject meta)throws Exception{
        out.beginArray().value("XQRun-2").value(meta.toString());
        try(Cursor c=sql.rawQuery("SELECT * FROM runs WHERE status<>0 ORDER BY id",null)){
            while(c.moveToNext()){
                out.beginArray();writeRow(out,c);out.beginArray();
                try(Cursor p=sql.rawQuery("SELECT * FROM points WHERE id=? ORDER BY t",new String[]{c.getString(0)})){
                    while(p.moveToNext())writeRow(out,p);
                }
                out.endArray().endArray();
            }
        }
        out.endArray();out.flush();
    }
    String backupString()throws Exception{
        StringWriter w=new StringWriter();
        try(JsonWriter out=new JsonWriter(w)){backup(out);}
        return w.toString();
    }
    static void check(boolean ok)throws IOException{if(!ok)throw new IOException("Invalid archive");}
    String[] row(JsonReader in,int n)throws Exception{
        in.beginArray();String[] x=new String[n];
        for(int i=0;i<n;i++){
            x[i]=in.nextString();check(x[i].length()<4096);
            if(i==0||n==15&&(i==2||i==11))continue;
            if(n==15&&(i==3||i==6)||n==8&&i==3){
                double v=Double.parseDouble(x[i]);check(v>=0&&v<1000000);
            }else Long.parseLong(x[i]);
        }
        in.endArray();return x;
    }
    int restore(JsonReader in)throws Exception{return restore(in,false);}
    int restore(JsonReader in,boolean replace)throws Exception{
        SQLiteDatabase sql=db.getWritableDatabase();int added=0;
        sql.beginTransaction();
        try{
            in.beginArray();String tag=in.nextString();check(tag.equals("XQRun-1")||tag.equals("XQRun-2"));
            Extras extra=tag.equals("XQRun-2")?new Extras(new JSONObject(in.nextString())):null;
            if(replace){
                if(extra==null)throw new IOException("Full restore requires metadata");
                sql.execSQL("DELETE FROM runs");sql.execSQL("DELETE FROM points");
            }
            while(in.hasNext()){
                in.beginArray();String[] x=row(in,15);
                check(UUID.fromString(x[0]).toString().equals(x[0]));
                long start=Long.parseLong(x[1]),end=Long.parseLong(x[4]),active=Long.parseLong(x[5]);
                check(start>946684800000L&&start<=System.currentTimeMillis()+86400000L&&end>=active&&active>=0&&end<31536000000L);
                check(Double.parseDouble(x[3])<=100&&Double.parseDouble(x[6])<=active/300.0+.01);
                check(Long.parseLong(x[7])>=0&&Long.parseLong(x[7])<=end);
                check(x[13].matches("[123]")&&x[14].matches("[01]")&&x[2].length()<=160);
                long total=0;
                if(!x[11].isEmpty()&&GoalRun.parse(x[11])==null){
                    check(x[11].matches("([1-9][0-9]{0,4}/[1-9][0-9]{0,2},){1,120}"));
                    for(String s:x[11].split(","))total+=Long.parseLong(s.split("/")[0])*1000;
                }
                check(Long.parseLong(x[12])>=0&&Long.parseLong(x[12])<=total);
                if(DatabaseUtils.longForQuery(sql,"SELECT count(*) FROM runs WHERE id=?",new String[]{x[0]})>0){
                    in.skipValue();in.endArray();continue;
                }
                sql.execSQL("INSERT INTO runs VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",x);
                in.beginArray();long last=-1,ms=0;double meters=0;
                while(in.hasNext()){
                    String[] p=row(in,8);long t=Long.parseLong(p[1]),current=Long.parseLong(p[2]);double m=Double.parseDouble(p[3]);
                    check(p[0].equals(x[0])&&t>last&&t<=end&&current>=ms&&current<=active&&m>=meters&&m<=Double.parseDouble(x[6])+.001);
                    last=t;ms=current;meters=m;
                    sql.execSQL("INSERT INTO points VALUES(?,?,?,?,?,?,?,?)",p);
                }
                check(last==end&&ms==active&&Math.abs(meters-Double.parseDouble(x[6]))<.001);
                in.endArray();in.endArray();added++;
            }
            in.endArray();check(in.peek()==android.util.JsonToken.END_DOCUMENT);if(extra!=null)extra.merge(a,sql,replace);sql.setTransactionSuccessful();
        }finally{sql.endTransaction();}
        return added;
    }
    int restoreText(String text,boolean replace)throws Exception{
        try(JsonReader in=new JsonReader(new StringReader(text))){return restore(in,replace);}
    }
}
