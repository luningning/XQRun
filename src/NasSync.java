package local.xq.run;
import android.os.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.cert.CertificateException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.*;
import javax.net.ssl.SSLException;

/** Orchestrates full snapshot upload and full rollback without touching training or radio state. */
final class NasSync {
    interface Done { void done(boolean ok,boolean conflict,String message); }
    interface Probe { void done(String error,String fingerprint); }
    final Main a;
    final NasStore store;
    final ExecutorService io=Executors.newSingleThreadExecutor();
    final Handler main=new Handler(Looper.getMainLooper());
    NasSync(Main activity,NasStore nasStore){a=activity;store=nasStore;}
    void shutdown(){io.shutdownNow();}
    private void post(Runnable r){main.post(()->{if(!a.isDestroyed())r.run();});}
    private static String when(long t){return new SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.ROOT).format(new Date(t));}
    static boolean ssl(Throwable ex){
        for(Throwable x=ex;x!=null;x=x.getCause())if(x instanceof SSLException||x instanceof CertificateException)return true;
        return false;
    }
    static String message(Throwable ex){
        Throwable x=ex;
        while(x.getCause()!=null&&(x instanceof ExecutionException||x instanceof java.lang.reflect.UndeclaredThrowableException))x=x.getCause();
        if(x instanceof WebDavClient.HttpError){
            int c=((WebDavClient.HttpError)x).code;
            if(c==401)return "NAS 用户名或密码错误";
            if(c==403)return "NAS 账号没有该目录的读写权限";
            if(c==404)return "NAS 路径不存在";
            if(c==507)return "NAS 空间不足";
            return "WebDAV 请求失败（HTTP "+c+"）";
        }
        if(x instanceof UnknownHostException)return "找不到 NAS 地址";
        if(x instanceof SocketTimeoutException)return "连接 NAS 超时";
        if(ssl(x))return "NAS HTTPS 证书校验失败";
        if(x instanceof IOException&&x.getMessage()!=null&&!x.getMessage().isEmpty())return x.getMessage();
        return "操作失败，请检查 NAS 配置和网络";
    }
    void testConnection(String url,String user,String password,String pin,Probe cb){
        io.execute(()->{
            String error=null,fingerprint=null;
            try{new WebDavClient(url,user,password,pin).prepare();}
            catch(Exception ex){
                if((pin==null||pin.isEmpty())&&ssl(ex)){
                    try{fingerprint=WebDavClient.fetchFingerprint(url,user,password);error="NAS 证书不受系统信任";}
                    catch(Exception probe){error=message(probe);}
                }else error=message(ex);
            }
            final String e=error,f=fingerprint;post(()->cb.done(e,f));
        });
    }
    void syncToNas(boolean force, Done cb){
        if(!store.configured()){post(()->cb.done(false,false,"请先配置 NAS"));return;}
        io.execute(()->{
            synchronized(NasJob.LOCK){
                boolean ok=false,conflict=false;String msg;
                try{
                    WebDavClient w=new WebDavClient(store.url(),store.user(),store.password(),store.pin());
                    w.prepare();
                    SyncManifest remote=w.readManifest();
                    if(!force&&remote!=null&&!remote.snapshotId.equals(store.lastId())){
                        conflict=true;msg="NAS 上已有快照（"+when(remote.createdAt)+"），继续将覆盖最新标记";
                    }else{
                        NasSnapshot.Content c=a.journal.worker.submit(()->{
                            if(a.courses.training.active()||a.journal.h!=null)throw new IllegalStateException("请先结束当前运动后再同步");
                            return NasSnapshot.capture(a);
                        }).get();
                        byte[] data=c.json.getBytes(StandardCharsets.UTF_8);
                        SyncManifest m=NasSnapshot.manifest(c,data);
                        w.upload(m,data);store.synced(m.snapshotId,c.digest);
                        ok=true;msg="已同步到 NAS："+c.records+" 条记录，"+c.courses+" 门自建课程";
                    }
                }catch(Exception ex){msg=message(ex);}
                final boolean o=ok,cf=conflict;final String m=msg;post(()->cb.done(o,cf,m));
            }
        });
    }
    void restoreLatest(Done cb){
        if(!store.configured()){post(()->cb.done(false,false,"请先配置 NAS"));return;}
        io.execute(()->{
            synchronized(NasJob.LOCK){
                boolean ok=false;String msg;
                try{
                    WebDavClient w=new WebDavClient(store.url(),store.user(),store.password(),store.pin());
                    SyncManifest remote=w.readManifest();if(remote==null)throw new IOException("NAS 上没有可恢复的快照");
                    byte[] data=w.download(remote);
                    NasSnapshot.Parsed parsed=NasSnapshot.parse(new String(data,StandardCharsets.UTF_8));
                    if(!parsed.id.equals(remote.snapshotId))throw new IOException("快照编号与清单不一致");
                    if(parsed.backup.length()-2!=remote.records)throw new IOException("快照记录数与清单不一致");
                    int restored=a.journal.worker.submit(()->{
                        if(a.courses.training.active()||a.journal.h!=null)throw new IllegalStateException("请先结束当前训练");
                        NasSnapshot.Content safety=NasSnapshot.capture(a);
                        try{
                            return NasSnapshot.apply(a,parsed);
                        }catch(Exception ex){
                            try{NasSnapshot.apply(a,NasSnapshot.parse(safety.json));}catch(Exception ignored){}
                            throw ex;
                        }
                    }).get();
                    a.journal.execute(a.journal::totals);
                    String baseline="";
                    try{baseline=a.journal.worker.submit(()->NasSnapshot.capture(a).digest).get();}
                    catch(Exception ignored){/* Compare with the verified remote payload on the next check. */}
                    store.synced(remote.snapshotId,baseline);
                    ok=true;msg="已从 NAS 完整恢复 "+restored+" 条记录（"+when(remote.createdAt)+"）";
                }catch(Exception ex){msg=message(ex);}
                final boolean o=ok;final String m=msg;post(()->cb.done(o,false,m));
            }
        });
    }
}
