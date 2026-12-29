package local.xq.run;
import java.nio.charset.StandardCharsets;

final class SyncManifestTest {
    static void invalid(String text){try{SyncManifest.parse(text);assert false;}catch(RuntimeException expected){}}
    static void invalidArgs(String id,String file,long bytes,String sha,int records){
        try{new SyncManifest(id,file,System.currentTimeMillis(),"0.9.0",bytes,sha,records,0);assert false;}catch(RuntimeException expected){}
    }
    public static void main(String[] args){
        long day=86400000L,base=5000;
        assert !BackupPolicy.due(base+day,base);
        assert BackupPolicy.due(base+day+1,base);
        assert !BackupPolicy.due(base-10,base);
        assert !BackupPolicy.due(day+1,0);
        assert !BackupPolicy.changed("same","same");
        assert BackupPolicy.changed("previous","current");
        assert BackupPolicy.safe("local","local");
        assert !BackupPolicy.safe("local","newer");
        assert !BackupPolicy.safe("local",null);
        assert BackupPolicy.safe("",null);
        assert !BackupPolicy.safe("","other");
        System.out.println("PASS NAS: 24h boundary, content change and remote conflict");
        String sha=SyncManifest.sha256("abc".getBytes(StandardCharsets.UTF_8));
        assert sha.equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        SyncManifest m=new SyncManifest("20261225-abcdef12","snapshots/20261225-abcdef12.xqsnap",1766630000000L,"0.9.0",12345,sha,7,2);
        SyncManifest p=SyncManifest.parse(m.encode());
        assert p.snapshotId.equals(m.snapshotId)&&p.snapshotFile.equals(m.snapshotFile)&&p.bytes==12345&&p.records==7&&p.courses==2&&p.sha256.equals(sha);
        invalid("");invalid("format=XQRun-NAS-2\n");invalid(m.encode().replace("records=7","records=-1"));
        invalid(m.encode().replace("sha256="+sha,"sha256=xyz"));
        invalid(m.encode().replace("snapshotFile=snapshots/","snapshotFile=../"));
        invalidArgs("short","snapshots/a.xqsnap",1,sha,0);
        invalidArgs("20261225-abcdef12","../evil.xqsnap",1,sha,0);
        invalidArgs("20261225-abcdef12","snapshots/a.xqsnap",0,sha,0);
        invalidArgs("20261225-abcdef12","snapshots/a.xqsnap",1,"00",0);
        invalidArgs("20261225-abcdef12","snapshots/a.xqsnap",1,sha,-1);
        System.out.println("PASS sync manifest round-trip, path safety, bounds and sha256");
    }
}
