package local.xq.run;
import android.content.*;
import android.database.sqlite.*;
import android.database.*;
import android.graphics.BitmapFactory;
import org.json.*;
import java.util.*;
import static local.xq.run.Archive.check;

/** Validated v2 metadata. Never restore an active connection or pending command. */
final class Extras {
    static JSONObject snapshot(Main a)throws Exception{
        JSONObject obj=new JSONObject(),settings=new JSONObject();
        for(Map.Entry<String,?> e:a.prefs.getAll().entrySet()){
            String key=e.getKey();if(!key.equals("mm")&&!key.equals("active"))settings.put(key,e.getValue());
        }
        for(int i=0;i<a.cards.length;i++)settings.put("slot"+i,a.cards[i]);
        for(int i=0;i<4;i++)settings.put("preset"+i,a.w.presets[i]);
        settings.put("allCards",true);
        obj.put("settings",settings).put("voice",a.courses.prefs.getBoolean("voice",true));
        JSONArray plans=new JSONArray();
        CourseStore store=a.courses.store;
        for(Course c:store.load())if(c.level==0){
            JSONArray steps=new JSONArray();
            for(Course.Part p:c.parts)steps.put(new JSONArray().put(p.name).put(p.sec).put(p.speed));
            plans.put(new JSONArray().put(c.id).put(c.title).put(steps));
        }
        return obj.put("runGoals",new JSONObject(a.getSharedPreferences("runGoals",0).getAll())).put("plans",plans).put("stars",new JSONArray(store.stars()))
            .put("baseline",a.journal.query("SELECT * FROM baseline").getJSONArray(0));
    }
    final List<Course> courses=new ArrayList<>();
    final List<String> favorites=new ArrayList<>();
    final Map<String,Object> settings=new HashMap<>();
    final Map<String,Integer> targets=new HashMap<>();
    final boolean voice;final long mm,ms;
    Extras(JSONObject obj)throws Exception{
        voice=obj.getBoolean("voice");
        JSONObject goals=obj.optJSONObject("runGoals");
        if(goals!=null)for(Iterator<String> keys=goals.keys();keys.hasNext();){
            String key=keys.next();int n=goals.getInt(key);
            check(key.matches("time|distance[0-3]?|(time|distance)Speed"));
            check(key.endsWith("Speed")?Workout.validPreset(n):n==GoalRun.limit(key.startsWith("distance"),n));
            targets.put(key,n);
        }
        JSONArray base=obj.getJSONArray("baseline");
        mm=base.getLong(0);ms=base.getLong(1);check(mm>=0&&ms>=0&&mm<10000000000000L&&ms<10000000000000L);
        JSONObject data=obj.getJSONObject("settings");Set<Integer> slots=new HashSet<>();
        for(Iterator<String> it=data.keys();it.hasNext();){
            String k=it.next();Object v=data.get(k);
            if(k.equals("kg")){
                double kg=data.getDouble(k);check(kg>=0&&kg<=100);settings.put(k,(float)kg);
            }else if(k.matches("nick|sex|birth|height|avatar")){
                String s=data.getString(k);
                if(k.equals("avatar")&&!s.isEmpty()){
                    check(s.length()<400000);byte[] bytes=android.util.Base64.decode(s,0);
                    BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;
                    BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
                    check(options.outWidth==256&&options.outHeight==256);
                }else check(s.length()<=48);
                if(k.equals("birth")&&!s.isEmpty())check(!java.time.LocalDate.parse(s).isAfter(java.time.LocalDate.now()));
                settings.put(k,s);
            }else if(k.matches("allCards|awake|auto|autosave|todayTime|on[0-4]"))settings.put(k,data.getBoolean(k));
            else if(v instanceof Integer){
                int n=data.getInt(k);check(Goals.valid(k,n));if(k.startsWith("slot"))slots.add(n);settings.put(k,n);
            }
        }
        int hrLow=settings.containsKey("hrLow")?(Integer)settings.get("hrLow"):HeartAuto.DEFAULT_LOW;
        int hrHigh=settings.containsKey("hrHigh")?(Integer)settings.get("hrHigh"):HeartAuto.DEFAULT_HIGH;
        check(HeartAuto.validZone(hrLow,hrHigh));
        check(slots.size()==21);
        JSONArray plans=obj.getJSONArray("plans");check(plans.length()<=10000);
        for(int i=0;i<plans.length();i++){
            JSONArray x=plans.getJSONArray(i);
            Course c=new Course(UUID.fromString(x.getString(0)).toString(),x.getString(1),0);
            JSONArray steps=x.getJSONArray(2);check(steps.length()<=120);
            for(int j=0;j<steps.length();j++){
                JSONArray row=steps.getJSONArray(j);
                c.parts.add(new Course.Part(row.getString(0),row.getInt(1),row.getInt(2)));
            }
            check(c.valid());courses.add(c);
        }
        JSONArray stars=obj.getJSONArray("stars");
        for(int i=0;i<stars.length();i++){String s=stars.getString(i);check(s.length()<=64);favorites.add(s);}
    }
    void merge(Main a,SQLiteDatabase db)throws Exception{merge(a,db,false);}
    void merge(Main a,SQLiteDatabase db,boolean replace)throws Exception{
        if(a.ble.active||a.courses.training.active())throw new IllegalStateException();
        CourseStore store=a.courses.store;SQLiteDatabase plans=store.getWritableDatabase();
        plans.beginTransaction();
        try{
            Set<String> ids=new HashSet<>();
            if(replace){
                for(Course c:Course.library())ids.add(c.id);
                plans.execSQL("DELETE FROM plans");plans.execSQL("DELETE FROM stars");
                for(Course c:courses){store.save(c);ids.add(c.id);}
                for(String id:favorites)if(ids.contains(id))store.star(id,true);
                db.execSQL("UPDATE baseline SET mm=?,ms=?",new Object[]{mm,ms});
            }else{
                for(Course c:store.load())ids.add(c.id);
                for(Course c:courses)if(ids.add(c.id))store.save(c);
                for(String id:favorites)if(ids.contains(id))store.star(id,true);
                db.execSQL("UPDATE baseline SET mm=?,ms=? WHERE mm=0 AND ms=0",new Object[]{mm,ms});
            }
            plans.setTransactionSuccessful();
        }finally{plans.endTransaction();}
        SharedPreferences.Editor e=a.prefs.edit();
        for(String key:a.prefs.getAll().keySet())if(!key.matches("mm|active|logging"))e.remove(key);
        for(Map.Entry<String,Object> entry:settings.entrySet()){
            String k=entry.getKey();Object v=entry.getValue();
            if(v instanceof Float)e.putFloat(k,(Float)v);
            if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);
            if(v instanceof Integer)e.putInt(k,(Integer)v);
            if(v instanceof String)e.putString(k,(String)v);
        }
        e.putBoolean("auto",false).apply();
        SharedPreferences.Editor goals=a.getSharedPreferences("runGoals",0).edit();
        if(replace)goals.clear();
        for(Map.Entry<String,Integer> item:targets.entrySet())goals.putInt(item.getKey(),item.getValue());
        goals.apply();
        SharedPreferences.Editor cp=a.courses.prefs.edit();
        if(replace)cp.clear();
        cp.putBoolean("voice",voice).apply();
    }
}
