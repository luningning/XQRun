package local.xq.run;
import java.util.UUID;
import org.json.*;

/** Full local snapshot used only by the user-configured NAS sync page. */
final class NasSnapshot {
    static final String FORMAT="XQRun-NAS-1";
    static final class Content {
        final String snapshotId,json;
        final int records,courses;
        Content(String snapshotId,String json,int records,int courses){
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
        JSONArray backup=new JSONArray(a.records.files.backupString());
        JSONObject meta=new JSONObject(backup.getString(1));
        int records=backup.length()-2,courses=meta.getJSONArray("plans").length();
        String id=System.currentTimeMillis()+"-"+UUID.randomUUID().toString().substring(0,8);
        JSONObject root=new JSONObject();
        root.put("format",FORMAT).put("snapshotId",id).put("createdAt",System.currentTimeMillis()).put("appVersion",BuildInfo.VERSION);
        root.put("backup",backup).put("treadmillName",a.bindings.treadmillName()).put("treadmillAddress",a.bindings.treadmillAddress())
            .put("heartName",a.bindings.heartName()).put("heartAddress",a.bindings.heartAddress());
        return new Content(id,root.toString(),records,courses);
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
