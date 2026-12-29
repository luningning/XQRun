package local.xq.run;
import java.net.*;
import java.io.*;
public class ScreenTest {
 static int get(String path,String method) throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(path).openConnection();
  c.setRequestMethod(method);c.setReadTimeout(3000);
  try{return c.getResponseCode();}finally{c.disconnect();}
 }
 public static void main(String[] args)throws Exception{
  try(ScreenServer s=new ScreenServer(InetAddress.getByName("127.0.0.1"),0,"page")){
   s.data="{\"speed\":5}";
   assert get(s.url,"GET")==200;
   assert get(s.url+"live","GET")==200;
   assert get(s.url+"live","POST")==404;
   assert get(s.url+"start","GET")==404;
  }
  assert ScreenServer.shouldStart(true,true,false,false);
  assert !ScreenServer.shouldStart(false,true,false,false);
  assert !ScreenServer.shouldStart(true,false,false,false);
  assert !ScreenServer.shouldStart(true,true,true,false);
  assert !ScreenServer.shouldStart(true,true,false,true);
  ScreenStats stats=new ScreenStats();
  stats.sample(0,60,115,180);
  stats.sample(1000,70,138,180);
  stats.sample(2000,70,138,180);
  stats.sample(7000,70,-1,180);
  assert stats.aerobic==1000&&stats.fat==1000&&stats.valid==2000&&stats.peak==138;
  for(int i=8;i<15000;i++)stats.sample(i*1000,70,130,180);
  assert stats.points.size()<=240;
  System.out.println("ScreenTest OK");
 }
}
