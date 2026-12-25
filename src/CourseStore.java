package local.xq.run;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import org.json.*;
import java.util.*;

final class CourseStore extends SQLiteOpenHelper {
    CourseStore(Context context){super(context,"courses.db",null,1);}
    public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE plans(id TEXT PRIMARY KEY,title TEXT NOT NULL,steps TEXT NOT NULL)");
        db.execSQL("CREATE TABLE stars(id TEXT PRIMARY KEY)");
    }
    public void onUpgrade(SQLiteDatabase db,int from,int to){throw new IllegalStateException("Migration required");}
    List<Course> load(){
        ArrayList<Course> rows=new ArrayList<>(Course.library());
        try(Cursor cursor=getReadableDatabase().rawQuery("SELECT id,title,steps FROM plans ORDER BY rowid DESC",null)){
            while(cursor.moveToNext()){
                Course c=new Course(cursor.getString(0),cursor.getString(1),0);
                try{
                    JSONArray arr=new JSONArray(cursor.getString(2));
                    for(int i=0;i<arr.length();i++){
                        JSONArray step=arr.getJSONArray(i);
                        c.parts.add(new Course.Part(step.getString(0),step.getInt(1),step.getInt(2)));
                    }
                    if(c.valid())rows.add(c);
                }catch(JSONException ex){android.util.Log.w("XQRun","Invalid local course");}
            }
        }
        return rows;
    }
    Set<String> stars(){
        Set<String> ids=new HashSet<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT id FROM stars",null)){
            while(c.moveToNext())ids.add(c.getString(0));
        }
        return ids;
    }
    void star(String id,boolean yes){
        if(yes)getWritableDatabase().execSQL("INSERT OR IGNORE INTO stars VALUES(?)",new Object[]{id});
        else getWritableDatabase().delete("stars","id=?",new String[]{id});
    }
    void save(Course c){
        if(!c.valid()||c.level!=0)throw new IllegalArgumentException();
        JSONArray a=new JSONArray();
        for(Course.Part p:c.parts)a.put(new JSONArray().put(p.name).put(p.sec).put(p.speed));
        getWritableDatabase().execSQL("INSERT OR REPLACE INTO plans VALUES(?,?,?)",new Object[]{c.id,c.title,a.toString()});
    }
    void remove(Course c){
        if(c.level!=0)return;
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            star(c.id,false);db.delete("plans","id=?",new String[]{c.id});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
}
