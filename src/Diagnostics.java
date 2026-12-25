package local.xq.run;
import android.content.*;
import android.net.Uri;
import android.widget.*;
import android.view.*;
import android.graphics.Typeface;
import android.util.SparseIntArray;
import java.util.*;
import java.io.*;
import java.text.SimpleDateFormat;
import org.json.*;
import static local.xq.run.Ui.*;

final class Diagnostics {
    final Main a;final Ui u;
    final ArrayDeque<String> entries=new ArrayDeque<>();
    final SimpleDateFormat clock=new SimpleDateFormat("MM-dd HH:mm:ss.SSS",Locale.ROOT);
    final File dir;
    int rx,tx,filter,version,last=-1,format;
    String session="",query="";
    boolean paused,history,eventsOnly;
    long painted;int cap=60;
    TextView title,attributes;
    LinearLayout feed;
    List<String> archive=new ArrayList<>(),pending;
    final String[] names={"全部","收","发","事件","错误"};
    Diagnostics(Main a){this.a=a;u=a.ui;dir=new File(a.getFilesDir(),"diagnostics");dir.mkdirs();rotate();}
    void rotate(){previous.clear();live.clear();session=System.currentTimeMillis()+".txt";rx=tx=0;entries.clear();version++;}
    File[] sessions(){
        File[] files=dir.listFiles(f->f.getName().matches("[0-9]+\\.txt"));
        if(files==null)return new File[0];
        Arrays.sort(files,Comparator.reverseOrder());return files;
    }
    long bytes(){long sum=0;for(File f:sessions())sum+=f.length();return sum;}
    void clear(){rotate();a.journal.execute(()->{for(File f:sessions())f.delete();});}
    void add(int type,String data){
        String row=type+"|"+clock.format(new Date())+"|"+data;
        if(entries.size()>=1000)entries.removeFirst();entries.add(row);version++;
        if(!a.prefs.getBoolean("logging",false)||a.journal.worker.isShutdown())return;
        String id=session;
        a.journal.execute(()->{
            File f=new File(dir,id);
            if(!f.exists()){
                File[] all=sessions();for(int i=9;i<all.length;i++)all[i].delete();
            }
            if(f.length()<1048576)try(FileWriter out=new FileWriter(f,true)){out.write(row+"\n");}
        });
    }
    void status(String s){
        if(s.equals("搜索中"))rotate();
        add(s.matches(".*(失败|错误|超时|异常|故障|断开|Err).*")?4:3,s);
    }
    void request(int n){tx++;add(2,"APP 请求  "+(n>0?"目标 "+Workout.km(n)+" km/h":n==-2?"开始":n==-3?"停止":n==-4?"暂停":"继续"));}
    String attr(int key){
        switch(key){case 5:return "状态";case 6:return "秒数";case 7:return "实速";case 8:return "目标";case 12:return "人体";case 13:return "故障";case 15:return "功率";default:return "属性";}
    }
    SparseIntArray previous=new SparseIntArray();
    android.text.SpannableStringBuilder live=new android.text.SpannableStringBuilder();
    void receive(SparseIntArray f){
        rx++;StringBuilder line=new StringBuilder();live=new android.text.SpannableStringBuilder();
        for(int i=0;i<f.size();i++){
            int k=f.keyAt(i),v=f.valueAt(i);
            line.append(k).append('=').append(v).append(' ');
            int start=live.length();
            live.append(attr(k)+"["+k+"] "+(k==7||k==8?Workout.km(v):v+"")+"   ");
            if(previous.indexOfKey(k)<0||previous.get(k)!=v)live.setSpan(new android.text.style.ForegroundColorSpan(LIME),start,live.length(),33);
        }
        if(f.get(13)>0&&f.get(13)!=previous.get(13))status("设备故障 "+f.get(13));
        previous=f.clone();add(1,"SDK 属性  "+line);
    }
    void show(Profile p,boolean events){
        cap=60;filter=0;query="";paused=history=false;eventsOnly=events;last=-1;
        title=u.label("",14,LIME,true);p.body.addView(title,-1,u.dp(52));
        if(!events){
            u.note(p.body,a.ble.boundAddress()+"   ·   扫描信号 "+(a.ble.scanRssi==0?"—":a.ble.scanRssi+" dBm"),DIM);
            attributes=u.label("",13,DIM,false);attributes.setGravity(Gravity.START);p.body.addView(attributes,-1,-2);
            u.note(p.body,"SDK 属性与应用请求 · 无原始 GATT 报文",DIM);
        }else attributes=null;
        LinearLayout bar=u.row(p.body,42);
        if(events)bar.setVisibility(View.GONE);else for(int i=0;i<5;i++){
            int k=i;u.key(bar,names[i],13,CARD,FG,()->{filter=k;last=-1;paint();});
        }
        EditText search=new EditText(a);search.setHint("搜索属性编号、值或事件");search.setSingleLine();search.setTextSize(14);p.body.addView(search);
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int x,int y,int z){}
            public void onTextChanged(CharSequence s,int x,int y,int z){query=s.toString().toLowerCase(Locale.ROOT);last=-1;paint();}
            public void afterTextChanged(android.text.Editable s){}
        });
        p.toggle("保存会话 · 最近 10 份，每份上限 1 MB",a.prefs.getBoolean("logging",false)).setOnCheckedChangeListener((v,b)->a.prefs.edit().putBoolean("logging",b).apply());
        LinearLayout l=u.row(p.body,42);
        TextView pause=u.key(l,"暂停",13,CARD,FG,()->{});
        pause.setOnClickListener(v->{paused=!paused;pause.setText(paused?"继续":"暂停");last=-1;paint();});
        u.key(l,"会话",13,CARD,FG,()->{
            File[] files=sessions();String[] list=new String[files.length+1];list[0]="当前会话";
            for(int i=0;i<files.length;i++)list[i+1]=clock.format(new Date(files[i].lastModified()));
            p.choose("日志会话",list,k->{
                if(k==0){history=false;last=-1;paint();return;}
                a.journal.execute(()->{
                    List<String> rows=java.nio.file.Files.readAllLines(files[k-1].toPath());
                    a.runOnUiThread(()->{archive=rows;history=true;last=-1;paint();});
                });
            });
        });
        u.key(l,"清屏",13,CARD,FG,()->{if(history)archive.clear();else entries.clear();last=-1;paint();});
        u.key(l,"导出",13,CARD,LIME,()->p.choose("导出筛选结果",new String[]{"TXT","CSV","JSON"},i->{
            format=i;pending=filtered();
            a.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(new String[]{"text/plain","text/csv","application/json"}[i]).putExtra(Intent.EXTRA_TITLE,"XQ-"+System.currentTimeMillis()+new String[]{".txt",".csv",".json"}[i]),82);
        }));
        feed=u.column();p.body.addView(feed,-1,-2);paint();
    }
    List<String> filtered(){
        List<String> out=new ArrayList<>();
        for(String row:history?archive:entries){
            if(row.length()<3)continue;
            int type=row.charAt(0)-48;
            if((!eventsOnly||type>=3)&&(filter==0||type==filter)&&row.toLowerCase(Locale.ROOT).contains(query))out.add(row);
        }
        return out;
    }
    void paint(){
        if(feed==null)return;
        if(attributes!=null&&!a.w.fresh(android.os.SystemClock.elapsedRealtime()))attributes.setText("");
        long now=android.os.SystemClock.elapsedRealtime();
        if(last==version||paused&&last!=-1||last!=-1&&now-painted<500)return;
        painted=now;
        last=version;
        title.setText((history?"历史会话":a.ble.boundName()+"    收 "+rx+"  请求 "+tx)+"   /   "+names[filter]);
        if(attributes!=null)attributes.setText(!history&&a.ble.received&&a.w.fresh(android.os.SystemClock.elapsedRealtime())?live:"");
        feed.removeAllViews();List<String> rows=filtered();
        u.note(feed,"最新在上 · 最近 "+Math.min(rows.size(),cap)+" 条 / "+rows.size()+" 条",DIM);
        for(int i=rows.size()-1;i>=Math.max(0,rows.size()-cap);i--){
            String row=rows.get(i);int kind=row.charAt(0)-48;
            String text=names[kind]+"   "+row.substring(2).replace('|','\n');
            TextView t=u.label(text,12,new int[]{FG,LIME,0xff81ccff,DIM,RED}[kind],false);t.setTypeface(Typeface.MONOSPACE);
            t.setGravity(Gravity.START);t.setPadding(8,14,8,14);feed.addView(t,-1,-2);
            t.setOnClickListener(v->{
                StringBuilder detail=new StringBuilder(text);
                if(kind==1)for(String part:row.split(" "))if(part.matches("[0-9]+=-?[0-9]+")){
                    String[] pair=part.split("=");int n=Integer.parseInt(pair[1]);
                    detail.append("\n"+attr(Integer.parseInt(pair[0]))+" "+part+"   0x"+Integer.toHexString(n)+"   "+Integer.toBinaryString(n));
                }
                new android.app.AlertDialog.Builder(a).setTitle("交互详情 · 属性数值").setMessage(detail).setPositiveButton("复制",(d,j)->a.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("XQ",detail.toString()))).setNegativeButton("关闭",null).show();
            });
        }
        if(rows.size()>cap)u.key(u.row(feed,44),"加载更早的交互",14,CARD,LIME,()->{cap+=60;last=-1;paint();});
    }
    void export(Uri uri){
        if(pending==null)return;
        List<String> rows=pending;int type=format;
        a.journal.execute(()->{
            try(Writer w=new BufferedWriter(new OutputStreamWriter(a.getContentResolver().openOutputStream(uri,"wt"),"UTF-8"))){
                if(type==2)w.write(new JSONArray(rows).toString());
                else{
                    if(type==1)w.write("\ufeff类别,时间,内容\n");
                    for(String line:rows){
                        String[] s=line.split("\\|",3);
                        if(s.length==3)w.write(type==0?line+"\n":names[Integer.parseInt(s[0])]+","+s[1]+",\""+s[2].replace("\"","\"\"")+"\"\n");
                    }
                }
            }
            a.runOnUiThread(()->a.toast("已导出 "+rows.size()+" 条"));
        });
    }
}
