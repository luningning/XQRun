package local.xq.run;

import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import static local.xq.run.Ui.*;

/** Local preview only. No sample data enters a workout. */
final class Appearance {
    final Profile screen;
    final Main a;
    final Ui u;
    final LinearLayout body;
    final SharedPreferences prefs;
    Appearance(Profile host){
        screen=host;a=host.a;u=host.u;body=host.body;prefs=host.p;
    }
    private void apply(){
        int y=screen.view.getScrollY();
        boolean switched=u.glass!=prefs.getBoolean("glass",false);
        u.refresh();screen.apply();
        if(switched&&!a.courses.training.active()&&a.courses.screen.equals("list"))a.courses.list();
        screen.go(12);screen.view.post(()->{if(screen.page==12)screen.view.scrollTo(0,y);});
    }
    void show(){
        u.note(body,"选择主题",DIM);
        LinearLayout previews=u.row(body,184);
        for(boolean glass:new boolean[]{false,true}){
            boolean chosen=glass==u.glass;
            LinearLayout box=u.column();
            GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                glass?new int[]{0xff15574d,0xff111e21,0xff101316}:new int[]{CARD,BG});
            bg.setCornerRadius(u.dp(20));bg.setStroke(u.dp(chosen?2:1),chosen?LIME:LINE);
            box.setBackground(bg);box.setPadding(u.dp(8),u.dp(8),u.dp(8),u.dp(6));
            box.addView(new View(a){
                protected void onDraw(Canvas canvas){
                    Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
                    float cx=getWidth()/2f,r=Math.min(cx-6,getHeight()*.69f);
                    if(r<1)return;
                    p.setStrokeWidth(Math.max(1,r*.055f));
                    for(int i=0;i<48;i++){
                        double rad=Math.toRadians(165+i*210f/47);
                        float x=(float)Math.cos(rad)*r,y=(float)Math.sin(rad)*r;
                        p.setColor(i<29?(glass?MINT:LIME):0xff50545a);
                        canvas.drawLine(cx+x*.84f,r+y*.84f,cx+x,r+y,p);
                    }
                    p.setTextAlign(Paint.Align.CENTER);p.setColor(FG);p.setFakeBoldText(true);p.setTextSize(r*.58f);
                    canvas.drawText("7.2",cx,r,p);
                }
            },-1,u.dp(76));
            box.addView(u.label("3.60 km",15,glass?MINT:FG,true),-1,u.dp(22));
            box.addView(u.label("♥ 118 bpm",13,glass?PINK:FG,true),-1,u.dp(24));
            String name=glass?"灵动玻璃":"经典运动";
            box.addView(u.label((chosen?"✓  ":"")+name,15,chosen?LIME:FG,true),-1,u.dp(42));
            box.setSelected(chosen);
            box.setOnClickListener(v->{if(!chosen){prefs.edit().putBoolean("glass",glass).apply();apply();}});
            u.flex(previews,box,4);
        }
        u.space(body,16);
        LinearLayout options=u.column();options.setBackground(u.surface(CARD,20,0));
        options.setPadding(u.dp(16),u.dp(10),u.dp(16),u.dp(6));body.addView(options,-1,-2);
        TextView label=u.label("玻璃透明度    "+u.opacity+"%",15,FG,true);
        label.setGravity(Gravity.CENTER_VERTICAL);options.addView(label,-1,u.dp(34));
        SeekBar slider=new SeekBar(a);slider.setMax(100);slider.setProgress(u.opacity);
        slider.setProgressTintList(android.content.res.ColorStateList.valueOf(LIME));
        slider.setThumbTintList(android.content.res.ColorStateList.valueOf(LIME));
        slider.setEnabled(u.glass);label.setAlpha(u.glass?1:.5f);
        slider.setContentDescription("玻璃透明度");
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){}
            public void onProgressChanged(SeekBar bar,int n,boolean user){
                if(!user)return;
                label.setText("玻璃透明度    "+n+"%");u.opacity=n;
                prefs.edit().putInt("glassOpacity",n).apply();
                u.styleTree(options);
                screen.view.removeCallbacks(refreshOpacity);
                screen.view.postDelayed(refreshOpacity,120);
            }
        });
        options.addView(slider,-1,u.dp(44));
        toggle(options,"背景光晕","glow",u.glow,u.glass);
        toggle(options,"动态效果","motion",u.motion,true);
        toggle(options,"减少动态效果","reduceMotion",u.reduce,u.motion);
        toggle(options,"跟随系统字体","systemFont",u.systemFont,true);
        u.note(body,"全屏与布局",DIM);
        LinearLayout display=u.column();display.setBackground(u.surface(CARD,20,0));
        display.setPadding(u.dp(16),0,u.dp(16),0);body.addView(display,-1,-2);
        boolean full=prefs.getBoolean("immersive",true);
        toggle(display,"沉浸式全屏","immersive",full,true);
        toggle(display,"隐藏系统状态栏","hideStatus",prefs.getBoolean("hideStatus",true),full);
        toggle(display,"隐藏系统导航栏","hideNavigation",prefs.getBoolean("hideNavigation",true),full);
        toggle(display,"使用摄像头区域","useCutout",prefs.getBoolean("useCutout",true),true);
        toggle(display,"紧凑卡片布局","compactCards",prefs.getBoolean("compactCards",true),true);
        toggle(display,"屏幕常亮","awake",prefs.getBoolean("awake",true),true);
        u.note(body,"从屏幕边缘滑动可临时显示系统栏。屏幕常亮与运动偏好共用设置。",DIM);
        u.note(body,"主题即时生效。减少动态效果会关闭心跳、光晕呼吸和位移动画。",DIM);
        u.key(u.row(body,50),"恢复默认外观",16,CARD,BLUE,()->{
            SharedPreferences.Editor e=prefs.edit();
            for(String k:ThemePrefs.KEYS)e.remove(k);
            e.remove("awake").apply();apply();
        });
    }
    private final Runnable refreshOpacity=this::updateSurfaces;
    private void updateSurfaces(){
        if(!a.isDestroyed())u.refresh();
    }
    void toggle(LinearLayout box,String name,String key,boolean checked,boolean enabled){
        Switch sw=new Switch(a);sw.setText(name);sw.setTextSize(15);sw.setTextColor(FG);
        sw.setChecked(checked);u.enable(sw,enabled);u.tintSwitch(sw);
        sw.setOnCheckedChangeListener((button,on)->{prefs.edit().putBoolean(key,on).apply();apply();});
        box.addView(sw,-1,u.dp(52));
    }
}
