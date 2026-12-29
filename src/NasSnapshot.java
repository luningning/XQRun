package local.xq.run;
import java.util.*;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.DatabaseUtils;
import android.util.JsonWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import org.json.*;

/** Full local snapshot used only by the user-configured NAS sync page. */
final class NasSnapshot {
    static final String FORMAT="XQRun-NAS-1";
    static final class Content {
        final String snapshotId,json,digest;
        final int records,courses;
        Content(String snapshotId,String json,int records,int courses,String digest){
            this.digest=digest;
            this.snapshotId=snapshotId;this.json=json;this.records=records;this.courses=courses;
        }
    }
    static final class Parsed {
        final JSONObject root;
        final JSONArray backup;
        final String id,treadmillName,treadmillAddress,heartName,heartAddress;
        Parsed(JSONObject root)throws Exception{
            if(!FORMAT.equals(root.getString("format")))throw new IllegalArgumentException("unsupported snapshot");
            id=root.getString("snapshotId");
            if(!id.matches("[A-Za-z0-9-]{8,80}"))throw new IllegalArgumentException("snapshot id");
            backup=root.getJSONArray("backup");
            if(backup.length()<2||!"XQRun-2".equals(backup.getString(0)))throw new IllegalArgumentException("backup payload");
            new JSONObject(backup.getString(1));
            treadmillName=root.optString("treadmillName","");treadmillAddress=root.optString("treadmillAddress","");
            heartName=root.optString("heartName","");heartAddress=root.optString("heartAddress","");
            binding(treadmillName,treadmillAddress);binding(heartName,heartAddress);
            this.root=root;
        }
        private static void binding(String name,String address){
            if(name.length()>64||name.indexOf('\n')>=0||address.length()>32)throw new IllegalArgumentException("device binding");
            if(name.isEmpty()!=address.isEmpty())throw new IllegalArgumentException("device binding");
            if(!address.isEmpty()&&!address.matches("([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}"))throw new IllegalArgumentException("device address");
        }
    }
    static Content capture(Main a)throws Exception{
        return content(a.bindings,new JSONArray(a.records.files.backupString()));
    }
    static Content background(Context app)throws Exception{
        // Never construct Journal here: its startup recovery would interrupt a live recording.
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(app.getDatabasePath("history.db").getPath(),null,SQLiteDatabase.OPEN_READONLY);
            CourseStore courses=new CourseStore(app)){
            if(DatabaseUtils.longForQuery(db,"SELECT count(*) FROM runs WHERE status=0",null)>0)return null;
            StringWriter text=new StringWriter();
            try(JsonWriter out=new JsonWriter(text)){
                Archive.backup(out,db,Extras.snapshot(app,db,courses));
            }
            return content(new DeviceBindingStore(app),new JSONArray(text.toString()));
        }
    }
    private static JSONObject sortedObject(JSONObject source)throws Exception{
        JSONObject out=new JSONObject();TreeSet<String> keys=new TreeSet<>();
        for(Iterator<String> it=source.keys();it.hasNext();)keys.add(it.next());
        for(String key:keys){
            Object value=source.get(key);
            out.put(key,value instanceof JSONObject?sortedObject((JSONObject)value):value);
        }
        return out;
    }
    static String digest(JSONObject root)throws Exception{
        JSONArray rows=root.getJSONArray("backup");
        JSONObject meta=new JSONObject(rows.getString(1));
        JSONObject appearance=meta.optJSONObject("appearance");
        if(appearance!=null){
            for(Map.Entry<String,Object> e:ThemePrefs.export(Collections.emptyMap()).entrySet())
                if(!appearance.has(e.getKey()))appearance.put(e.getKey(),e.getValue());
        }
        JSONArray stars=meta.optJSONArray("stars");
        if(stars!=null){
            TreeSet<String> sorted=new TreeSet<>();
            for(int i=0;i<stars.length();i++)sorted.add(stars.getString(i));
            meta.put("stars",new JSONArray(sorted));
        }
        JSONArray fields=new JSONArray().put(rows.getString(0)).put(sortedObject(meta));
        TreeMap<String,JSONArray> records=new TreeMap<>();
        for(int i=2;i<rows.length();i++){
            JSONArray record=rows.getJSONArray(i);
            records.put(record.getJSONArray(0).getString(0),record);
        }
        for(JSONArray row:records.values())fields.put(row);
        for(String key:new String[]{"treadmillName","treadmillAddress","heartName","heartAddress"})
            fields.put(root.optString(key,""));
        return SyncManifest.sha256(fields.toString().getBytes(StandardCharsets.UTF_8));
    }
    private static Content content(DeviceBindingStore bindings,JSONArray backup)throws Exception{
        JSONObject meta=new JSONObject(backup.getString(1));
        int records=backup.length()-2,courses=meta.getJSONArray("plans").length();
        String id=System.currentTimeMillis()+"-"+UUID.randomUUID().toString().substring(0,8);
        JSONObject root=new JSONObject();
        root.put("format",FORMAT).put("snapshotId",id).put("createdAt",System.currentTimeMillis()).put("appVersion",BuildInfo.VERSION);
        root.put("backup",backup).put("treadmillName",bindings.treadmillName()).put("treadmillAddress",bindings.treadmillAddress())
            .put("heartName",bindings.heartName()).put("heartAddress",bindings.heartAddress());
        return new Content(id,root.toString(),records,courses,digest(root));
    }
    static SyncManifest manifest(Content c,byte[] data){
        return new SyncManifest(c.snapshotId,"snapshots/"+c.snapshotId+".xqsnap",System.currentTimeMillis(),BuildInfo.VERSION,
            data.length,SyncManifest.sha256(data),c.records,c.courses);
    }
    static Parsed parse(String json)throws Exception{return new Parsed(new JSONObject(json));}
    static int apply(Main a,JSONArray backup,String treadmillName,String treadmillAddress,String heartName,String heartAddress)throws Exception{
        int records=new Archive(a.records).restoreText(backup.toString(),true);
        a.bindings.bindTreadmill(treadmillName,treadmillAddress);
        a.bindings.bindHeart(heartName,heartAddress);
        return records;
    }
    static int apply(Main a,Parsed p)throws Exception{
        return apply(a,p.backup,p.treadmillName,p.treadmillAddress,p.heartName,p.heartAddress);
    }
}
