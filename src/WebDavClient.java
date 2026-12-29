package local.xq.run;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.cert.*;
import java.util.Base64;
import java.util.Locale;
import javax.net.ssl.*;

/** Minimal HTTPS WebDAV client over TLS sockets, supporting arbitrary WebDAV methods. */
final class WebDavClient {
    static final class HttpError extends IOException {
        final int code;
        HttpError(String action,int code){super(action+" HTTP "+code);this.code=code;}
    }
    private static final class Reply {final int code;final byte[] body;Reply(int c,byte[] b){code=c;body=b;}}
    final String base,user,password,pin;
    private String manifestTag;
    WebDavClient(String url,String user,String password,String pin){
        String b=url==null?"":url.trim();
        this.base=b.endsWith("/")?b:b+"/";this.user=user==null?"":user;this.password=password==null?"":password;this.pin=pin==null?"":pin.trim().toLowerCase(Locale.ROOT);
    }
    static String hex(byte[] data){
        StringBuilder b=new StringBuilder();for(byte x:data)b.append(String.format("%02x",x&0xff));return b.toString();
    }
    static String fingerprint(X509Certificate cert){
        try{return hex(MessageDigest.getInstance("SHA-256").digest(cert.getEncoded()));}catch(Exception ex){throw new IllegalStateException(ex);}
    }
    private static TrustManager[] pinTrust(final String expected){
        return new TrustManager[]{new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] c,String a)throws CertificateException{throw new CertificateException("client certificate");}
            public void checkServerTrusted(X509Certificate[] c,String a)throws CertificateException{
                if(c==null||c.length==0)throw new CertificateException("no certificate");
                c[0].checkValidity();
                if(!fingerprint(c[0]).equalsIgnoreCase(expected))throw new CertificateException("certificate fingerprint mismatch");
            }
        }};
    }
    private static SSLContext context(final String pin,boolean trustAll)throws Exception{
        TrustManager[] managers;
        if(trustAll)managers=new TrustManager[]{new X509TrustManager(){
            public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
            public void checkClientTrusted(X509Certificate[] c,String a){}
            public void checkServerTrusted(X509Certificate[] c,String a){}
        }};else managers=pinTrust(pin);
        SSLContext sc=SSLContext.getInstance("TLS");sc.init(null,managers,new SecureRandom());return sc;
    }
    private SSLSocket socket(URL url,boolean trustAll)throws Exception{
        if(!"https".equalsIgnoreCase(url.getProtocol()))throw new IOException("仅支持 HTTPS WebDAV");
        String host=url.getHost();int port=url.getPort()>0?url.getPort():443;
        SSLContext ctx=trustAll?context("",true):(pin.isEmpty()?SSLContext.getDefault():context(pin,false));
        SSLSocket s=(SSLSocket)ctx.getSocketFactory().createSocket();
        s.connect(new InetSocketAddress(host,port),8000);s.setSoTimeout(20000);
        if(!trustAll&&pin.isEmpty()){
            SSLParameters params=s.getSSLParameters();params.setEndpointIdentificationAlgorithm("HTTPS");s.setSSLParameters(params);
        }
        s.startHandshake();
        if(!trustAll&&!pin.isEmpty()){
            Certificate[] certs=s.getSession().getPeerCertificates();
            if(!pin.equalsIgnoreCase(fingerprint((X509Certificate)certs[0])))throw new SSLPeerUnverifiedException("certificate fingerprint mismatch");
        }
        return s;
    }
    private static String readLine(InputStream in)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();int c;
        while((c=in.read())>=0){
            if(c=='\n')break;b.write(c);
        }
        if(c<0&&b.size()==0)return null;
        byte[] d=b.toByteArray();int n=d.length;if(n>0&&d[n-1]=='\r')n--;
        return new String(d,0,n,StandardCharsets.ISO_8859_1);
    }
    private static void readFully(InputStream in,byte[] out,int len)throws IOException{
        int off=0;while(off<len){int n=in.read(out,off,len-off);if(n<0)throw new EOFException("response truncated");off+=n;}
    }
    private Reply call(String method,String target,byte[] body,String depth,String destination)throws Exception{
        return call(method,target,body,depth,destination,null);
    }
    private Reply call(String method,String target,byte[] body,String depth,String destination,String condition)throws Exception{
        URL url=new URL(target);String path=url.getFile();if(path==null||path.isEmpty())path="/";
        String host=url.getHost(),hostHeader=host+(url.getPort()>0&&url.getPort()!=443?":"+url.getPort():"");
        StringBuilder head=new StringBuilder(method).append(' ').append(path).append(" HTTP/1.1\r\n");
        head.append("Host: ").append(hostHeader).append("\r\nConnection: close\r\nAccept: */*\r\n");
        if(!user.isEmpty())head.append("Authorization: Basic ").append(Base64.getEncoder().encodeToString((user+":"+password).getBytes(StandardCharsets.UTF_8))).append("\r\n");
        if(condition!=null)head.append(condition).append("\r\n");
        if(depth!=null)head.append("Depth: ").append(depth).append("\r\n");
        if(destination!=null)head.append("Destination: ").append(destination).append("\r\nOverwrite: T\r\n");
        if(body!=null)head.append("Content-Type: application/octet-stream\r\nContent-Length: ").append(body.length).append("\r\n");
        head.append("\r\n");
        try(SSLSocket s=socket(url,false)){
            OutputStream out=s.getOutputStream();out.write(head.toString().getBytes(StandardCharsets.UTF_8));
            if(body!=null)out.write(body);out.flush();
            InputStream in=new BufferedInputStream(s.getInputStream());
            String status=readLine(in);if(status==null)throw new EOFException("empty response");
            String[] p=status.split(" ");if(p.length<2)throw new IOException("bad response");
            int code=Integer.parseInt(p[1]);
            int length=-1;boolean chunked=false;
            String line;
            while((line=readLine(in))!=null&&!line.isEmpty()){
                int at=line.indexOf(':');if(at<=0)continue;
                String k=line.substring(0,at).trim().toLowerCase(Locale.ROOT),v=line.substring(at+1).trim();
                if(k.equals("etag")&&method.equals("GET")&&target.equals(base+"manifest.txt")&&v.matches("\"[!-~]+\""))manifestTag=v;
                if(k.equals("content-length"))length=Integer.parseInt(v);
                if(k.equals("transfer-encoding")&&v.toLowerCase(Locale.ROOT).contains("chunked"))chunked=true;
            }
            ByteArrayOutputStream all=new ByteArrayOutputStream();
            if(method.equals("HEAD")||code==204||code==304){}
            else if(chunked){
                while(true){
                    String sz=readLine(in);if(sz==null)throw new EOFException("bad chunk");int semi=sz.indexOf(';');if(semi>=0)sz=sz.substring(0,semi);
                    int n=Integer.parseInt(sz.trim(),16);
                    if(n==0){while((line=readLine(in))!=null&&!line.isEmpty()){}break;}
                    byte[] chunk=new byte[n];readFully(in,chunk,n);all.write(chunk);readLine(in);
                }
            }else if(length>=0){byte[] b=new byte[length];readFully(in,b,length);all.write(b);}
            else{byte[] buf=new byte[8192];int n;while((n=in.read(buf))>0)all.write(buf,0,n);}
            return new Reply(code,all.toByteArray());
        }
    }
    private static void accept(String action,Reply r,int... ok)throws IOException{
        for(int x:ok)if(r.code==x)return;
        throw new HttpError(action,r.code);
    }
    void prepare()throws Exception{
        Reply r=call("MKCOL",base,null,null,null);accept("创建同步目录",r,200,201,204,405);
        r=call("MKCOL",base+"snapshots/",null,null,null);accept("创建快照目录",r,200,201,204,405);
    }
    SyncManifest readManifest()throws Exception{
        manifestTag=null;
        Reply r=call("GET",base+"manifest.txt",null,null,null);
        if(r.code==404)return null;
        accept("读取manifest",r,200);
        return SyncManifest.parse(new String(r.body,StandardCharsets.UTF_8));
    }
    byte[] download(SyncManifest m)throws Exception{
        Reply r=call("GET",base+m.snapshotFile,null,null,null);accept("下载快照",r,200);
        if(r.body.length!=m.bytes)throw new IOException("快照大小不一致");
        if(!SyncManifest.sha256(r.body).equalsIgnoreCase(m.sha256))throw new IOException("快照校验失败");
        return r.body;
    }
    private void put(String target,byte[] body)throws Exception{
        accept("上传",call("PUT",target,body,null,null),200,201,204);
    }
    private void move(String from,String to)throws Exception{
        accept("移动",call("MOVE",from,null,null,to),200,201,204);
    }
    private void deleteQuietly(String target){
        try{call("DELETE",target,null,null,null);}catch(Throwable ignored){}
    }
    void upload(SyncManifest m,byte[] data)throws Exception{
        prepare();
        String finalUrl=base+m.snapshotFile,tempUrl=finalUrl+".part";
        put(tempUrl,data);
        try{move(tempUrl,finalUrl);}catch(Exception ex){deleteQuietly(tempUrl);throw ex;}
        String mt=base+"manifest.tmp",mf=base+"manifest.txt";
        put(mt,m.encode().getBytes(StandardCharsets.UTF_8));
        try{move(mt,mf);}catch(Exception ex){deleteQuietly(mt);throw ex;}
    }
    void uploadAutomatic(SyncManifest m,byte[] data,String previous,java.util.function.BooleanSupplier allowed)throws Exception{
        if(!allowed.getAsBoolean())throw new InterruptedIOException();
        if(!previous.isEmpty()&&manifestTag==null)throw new IOException("NAS 未提供强 ETag，请手动同步");
        String target=base+m.snapshotFile;
        accept("上传快照",call("PUT",target,data,null,null,"If-None-Match: *"),200,201,204);
        SyncManifest current=readManifest();
        if(!BackupPolicy.safe(previous,current==null?null:current.snapshotId))
            throw new HttpError("远端已更新",412);
        if(!allowed.getAsBoolean())throw new InterruptedIOException();
        String condition=current==null?"If-None-Match: *":manifestTag==null?null:"If-Match: "+manifestTag;
        if(condition==null)throw new IOException("NAS 未提供强 ETag，请手动同步");
        accept("更新清单",call("PUT",base+"manifest.txt",m.encode().getBytes(StandardCharsets.UTF_8),null,null,condition),200,201,204);
    }
    void removeSnapshot(SyncManifest m){deleteQuietly(base+m.snapshotFile);}
    static String fetchFingerprint(String rawUrl,String user,String password)throws Exception{
        URL url=new URL(rawUrl.trim());
        if(!"https".equalsIgnoreCase(url.getProtocol()))throw new IOException("仅支持 HTTPS WebDAV");
        String host=url.getHost();int port=url.getPort()>0?url.getPort():443;
        SSLSocket s=(SSLSocket)context("",true).getSocketFactory().createSocket();
        try{
            s.connect(new InetSocketAddress(host,port),8000);s.setSoTimeout(8000);s.startHandshake();
            Certificate[] certs=s.getSession().getPeerCertificates();
            if(certs==null||certs.length==0)throw new SSLException("no certificate");
            return fingerprint((X509Certificate)certs[0]);
        }finally{s.close();}
    }
}
