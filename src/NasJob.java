package local.xq.run;

import android.app.job.*;
import android.content.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;

/** Runs without Main, Bluetooth or workout recovery. All NAS writers share LOCK. */
public final class NasJob extends JobService {
    static final Object LOCK=new Object();
    static volatile boolean training;
    private static final int PERIODIC=7201,CATCH_UP=7202;
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final ConcurrentMap<Integer,JobParameters> active=new ConcurrentHashMap<>();

    static void schedule(Context context,NasStore store){
        try{scheduleChecked(context,store);}
        catch(IllegalStateException|SecurityException ex){store.result("系统未允许后台调度，请手动同步");}
    }
    private static void scheduleChecked(Context context,NasStore store){
        JobScheduler jobs=context.getSystemService(JobScheduler.class);
        if(jobs==null)return;
        if(!store.ready()){
            if(jobs.getPendingJob(PERIODIC)!=null)jobs.cancel(PERIODIC);
            if(jobs.getPendingJob(CATCH_UP)!=null)jobs.cancel(CATCH_UP);
            return;
        }
        ComponentName name=new ComponentName(context,NasJob.class);
        if(jobs.getPendingJob(PERIODIC)==null&&
            jobs.schedule(new JobInfo.Builder(PERIODIC,name).setPersisted(true)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(3600000L).build())!=JobScheduler.RESULT_SUCCESS)
            store.result("系统未能安排定期备份，请检查后台运行权限");
        long now=System.currentTimeMillis();
        if(BackupPolicy.due(now,store.baseline())&&now-store.checked()>900000L&&jobs.getPendingJob(CATCH_UP)==null)
            jobs.schedule(new JobInfo.Builder(CATCH_UP,name).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
    }
    @Override public boolean onStartJob(JobParameters params){
        int id=params.getJobId();active.put(id,params);
        worker.execute(()->{
            try{
                synchronized(LOCK){check(params);}
            }finally{
                if(active.remove(id,params))jobFinished(params,false);
            }
        });
        return true;
    }
    @Override public boolean onStopJob(JobParameters params){
        active.remove(params.getJobId(),params);
        return true;
    }
    private void check(JobParameters params){
        NasStore store=new NasStore(this);
        long rev=store.revision(),now=System.currentTimeMillis();
        BooleanSupplier allowed=()->active.get(params.getJobId())==params&&store.ready()&&
            rev==store.revision()&&!training;
        if(!allowed.getAsBoolean()||!BackupPolicy.due(now,store.baseline())||now-store.checked()<900000L)return;
        try{
            NasSnapshot.Content c=NasSnapshot.background(this);
            if(c==null||!allowed.getAsBoolean())return;
            if(!BackupPolicy.changed(store.digest(),c.digest)){
                store.result("上次检查：数据没有变化");return;
            }
            WebDavClient web=new WebDavClient(store.url(),store.user(),store.password(),store.pin());
            if(!allowed.getAsBoolean())return;
            web.prepare();
            SyncManifest remote=web.readManifest();
            if(!BackupPolicy.safe(store.lastId(),remote==null?null:remote.snapshotId)){
                store.result("NAS 快照有变化，请手动确认同步或恢复");return;
            }
            if(remote!=null&&store.digest().isEmpty()){
                NasSnapshot.Parsed old=NasSnapshot.parse(new String(web.download(remote),StandardCharsets.UTF_8));
                if(!remote.snapshotId.equals(old.id))throw new IllegalArgumentException();
                if(c.digest.equals(NasSnapshot.digest(old.root))){
                    if(allowed.getAsBoolean())store.unchanged(c.digest);
                    return;
                }
            }
            if(!allowed.getAsBoolean())return;
            byte[] data=c.json.getBytes(StandardCharsets.UTF_8);
            SyncManifest manifest=NasSnapshot.manifest(c,data);
            web.uploadAutomatic(manifest,data,store.lastId(),allowed);
            if(store.revision()==rev){
                store.synced(c.snapshotId,c.digest);
                store.result("自动备份成功");
            }
        }catch(Exception ex){
            if(allowed.getAsBoolean()){
                boolean conflict=ex instanceof WebDavClient.HttpError&&((WebDavClient.HttpError)ex).code==412;
                store.result(conflict?"NAS 发生并发更新，请手动确认":ex instanceof java.io.IOException&&
                    "NAS 未提供强 ETag，请手动同步".equals(ex.getMessage())?ex.getMessage():"自动备份未成功，将在后续检查时重试");
            }
        }
    }
}
