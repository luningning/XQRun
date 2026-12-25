package local.xq.run;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

/** Pure metadata pointer for one immutable NAS snapshot. Contains no personal data or device addresses. */
final class SyncManifest {
    static final String FORMAT="XQRun-NAS-1";
    final String snapshotId,snapshotFile,appVersion,sha256;
    final long createdAt,bytes;
    final int records,courses;
    SyncManifest(String snapshotId,String snapshotFile,long createdAt,String appVersion,long bytes,String sha256,int records,int courses){
        if(snapshotId==null||!snapshotId.matches("[A-Za-z0-9-]{8,80}"))throw new IllegalArgumentException("snapshotId");
        if(snapshotFile==null||!snapshotFile.matches("snapshots/[A-Za-z0-9._-]+\\.xqsnap"))throw new IllegalArgumentException("snapshotFile");
        if(createdAt<=0||bytes<=0||sha256==null||!sha256.matches("[0-9a-f]{64}")||records<0||courses<0)throw new IllegalArgumentException("manifest");
        if(appVersion==null||appVersion.length()>32||appVersion.indexOf('\n')>=0)throw new IllegalArgumentException("appVersion");
        this.snapshotId=snapshotId;this.snapshotFile=snapshotFile;this.createdAt=createdAt;this.appVersion=appVersion;
        this.bytes=bytes;this.sha256=sha256;this.records=records;this.courses=courses;
    }
    String encode(){
        return "format="+FORMAT+"\nsnapshotId="+snapshotId+"\nsnapshotFile="+snapshotFile+"\ncreatedAt="+createdAt+
            "\nappVersion="+appVersion+"\nbytes="+bytes+"\nsha256="+sha256+"\nrecords="+records+"\ncourses="+courses+"\n";
    }
    static SyncManifest parse(String text){
        if(text==null)throw new IllegalArgumentException("empty manifest");
        Map<String,String> m=new LinkedHashMap<>();
        for(String line:text.split("\n")){
            if(line.isEmpty())continue;
            int at=line.indexOf('=');if(at<=0)throw new IllegalArgumentException("manifest line");
            m.put(line.substring(0,at),line.substring(at+1));
        }
        if(!FORMAT.equals(m.get("format")))throw new IllegalArgumentException("unsupported manifest");
        try{
            return new SyncManifest(m.get("snapshotId"),m.get("snapshotFile"),Long.parseLong(m.get("createdAt")),m.get("appVersion"),
                Long.parseLong(m.get("bytes")),m.get("sha256"),Integer.parseInt(m.get("records")),Integer.parseInt(m.get("courses")));
        }catch(RuntimeException ex){throw new IllegalArgumentException("invalid manifest");}
    }
    static String sha256(byte[] data){
        try{
            byte[] d=MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder b=new StringBuilder();for(byte x:d)b.append(String.format("%02x",x&0xff));return b.toString();
        }catch(Exception ex){throw new IllegalStateException(ex);}
    }
}
