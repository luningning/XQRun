package local.xq.run;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

final class ScreenServer implements Closeable {
    private final ServerSocket socket;
    private final ThreadPoolExecutor pool=new ThreadPoolExecutor(3,3,5,TimeUnit.SECONDS,new ArrayBlockingQueue<>(6));
    final String url,html;
    volatile String data="{}";
    static boolean shouldStart(boolean enabled,boolean available,boolean running,boolean opening){
        return enabled&&available&&!running&&!opening;
    }

    ScreenServer(InetAddress ip,int port,String page)throws IOException{
        html=page;
        socket=new ServerSocket(port,8,ip);
        url="http://"+ip.getHostAddress()+":"+socket.getLocalPort()+"/";
        new Thread(()->{
            while(!socket.isClosed()){
                try{
                    Socket c=socket.accept();
                    try{pool.execute(()->serve(c));}
                    catch(RejectedExecutionException e){c.close();}
                }catch(IOException e){close();}
            }
        },"screen-listener").start();
    }
    private void serve(Socket c){
        try(Socket client=c){
            c.setSoTimeout(2000);
            BufferedInputStream in=new BufferedInputStream(c.getInputStream());
            StringBuilder b=new StringBuilder();
            long start=System.nanoTime();
            while(b.length()<8192){
                int x=in.read();
                if(x<0||System.nanoTime()-start>3000000000L)return;
                b.append((char)x);
                if(x==10&&b.length()>=4&&b.substring(b.length()-4).equals("\r\n\r\n"))break;
            }
            if(b.length()>=8192||socket.isClosed())return;
            String[] lines=b.toString().split("\r\n");
            String host="";
            for(String line:lines){
                if(line.regionMatches(true,0,"Host:",0,5))host=line.substring(5).trim();
            }
            boolean page=lines[0].startsWith("GET / HTTP/");
            int status=!url.equals("http://"+host+"/")?403:page?200:
                !lines[0].startsWith("GET /live HTTP/")?404:200;
            byte[] body=(status==200?(page?html:data):"{}").getBytes(StandardCharsets.UTF_8);
            String headers="HTTP/1.1 "+status+(status==200?" OK":" Error")+"\r\nContent-Type: "+
                (page?"text/html":"application/json")+"; charset=utf-8\r\nCache-Control: no-store\r\n"+
                "X-Frame-Options: DENY\r\nContent-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'\r\n"+
                "Connection: close\r\nContent-Length: "+body.length+"\r\n\r\n";
            OutputStream out=c.getOutputStream();
            out.write(headers.getBytes(StandardCharsets.US_ASCII));
            if(!socket.isClosed())out.write(body);
        }catch(IOException ignored){}
    }
    public void close(){
        try{socket.close();}catch(IOException ignored){}
        pool.shutdown();
    }
}
