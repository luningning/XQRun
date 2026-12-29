package local.xq.run;

import android.graphics.Color;
import android.graphics.Insets;
import android.os.Build;
import android.view.*;

/** One window owner for all pages. Only foreground UI and layout state live here. */
final class WindowLayout {
    private final Main a;
    private final View frame;
    private boolean compact,extend,hideTop,hideBottom;
    WindowLayout(Main activity,View root){
        a=activity;frame=root;
        frame.setOnApplyWindowInsetsListener((v,insets)->{
            place(insets);
            return insets;
        });
    }
    private boolean on(String name){return a.prefs.getBoolean(name,true);}
    void apply(){
        Window w=a.getWindow();
        View decor=w.getDecorView();
        compact=on("compactCards");extend=on("useCutout");
        hideTop=on("immersive")&&on("hideStatus");
        hideBottom=on("immersive")&&on("hideNavigation");
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        if(Build.VERSION.SDK_INT>=28){
            WindowManager.LayoutParams p=w.getAttributes();
            int mode=!extend?WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER:
                Build.VERSION.SDK_INT>=30?WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS:
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            if(p.layoutInDisplayCutoutMode!=mode){p.layoutInDisplayCutoutMode=mode;w.setAttributes(p);}
        }
        if(Build.VERSION.SDK_INT>=30){
            w.setDecorFitsSystemWindows(false);
            WindowInsetsController c=w.getInsetsController();
            if(c!=null){
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                if(hideTop)c.hide(WindowInsets.Type.statusBars());else c.show(WindowInsets.Type.statusBars());
                if(hideBottom)c.hide(WindowInsets.Type.navigationBars());else c.show(WindowInsets.Type.navigationBars());
            }
        }else{
            int flags=View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            if(hideTop||hideBottom)flags|=View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
            if(hideTop)flags|=View.SYSTEM_UI_FLAG_FULLSCREEN;
            if(hideBottom)flags|=View.SYSTEM_UI_FLAG_HIDE_NAVIGATION;
            decor.setSystemUiVisibility(flags);
        }
        place(frame.getRootWindowInsets());
        frame.requestApplyInsets();
    }
    private EdgeSpace edges(WindowInsets i){
        if(i==null)return new EdgeSpace(0,0,0,0,0,0,0,0,0,extend);
        if(Build.VERSION.SDK_INT>=30){
            Insets bars=i.getInsets(WindowInsets.Type.systemBars());
            Insets cut=i.getInsets(WindowInsets.Type.displayCutout());
            Insets gestures=i.getInsets(WindowInsets.Type.mandatorySystemGestures());
            return new EdgeSpace(bars.left,bars.top,bars.right,Math.max(bars.bottom,gestures.bottom),
                cut.left,cut.top,cut.right,cut.bottom,i.getInsets(WindowInsets.Type.ime()).bottom,extend);
        }
        int l=i.getSystemWindowInsetLeft(),r=i.getSystemWindowInsetRight(),t=i.getSystemWindowInsetTop();
        int b=i.getSystemWindowInsetBottom(),cl=0,ct=0,cr=0,cb=0;
        if(Build.VERSION.SDK_INT>=28&&i.getDisplayCutout()!=null){
            DisplayCutout cut=i.getDisplayCutout();
            cl=cut.getSafeInsetLeft();ct=cut.getSafeInsetTop();cr=cut.getSafeInsetRight();cb=cut.getSafeInsetBottom();
        }
        if(Build.VERSION.SDK_INT>=29)b=Math.max(b,i.getMandatorySystemGestureInsets().bottom);
        return new EdgeSpace(l,t,r,b,cl,ct,cr,cb,0,extend);
    }
    private void place(WindowInsets insets){
        EdgeSpace e=edges(insets);
        Ui u=a.ui;WidePanel w=a.wide;
        int side=u.dp(compact?6:14),list=u.dp(compact?6:16);
        // Background covers the entire window. Portrait scroll content stays clear of the camera.
        w.portrait.setPadding(e.left+e.localLeft,0,e.right+e.localRight,e.bottom);
        int slot=0;
        if(extend&&Build.VERSION.SDK_INT>=28&&insets!=null&&insets.getDisplayCutout()!=null&&
            hideTop&&e.top>0&&e.top<=u.dp(54)&&e.left+e.right+e.localLeft+e.localRight==0){
            int width=a.getResources().getDisplayMetrics().widthPixels;
            for(android.graphics.Rect rect:insets.getDisplayCutout().getBoundingRects()){
                if(rect.top>=e.top)continue;
                slot=Math.max(slot,2*Math.max(width/2-rect.left,rect.right-width/2)+u.dp(8));
            }
            if(width-slot-2*side<u.dp(282))slot=0;
            if(Build.VERSION.SDK_INT>=30&&insets.isVisible(WindowInsets.Type.statusBars()))slot=0;
        }
        ViewGroup.LayoutParams gapParams=a.home.cameraGap.getLayoutParams();
        if(gapParams.width!=slot){gapParams.width=slot;a.home.cameraGap.setLayoutParams(gapParams);}
        a.home.page.setPadding(side,slot>0?0:e.top,side,0);
        for(int i=1;i<a.pages.length;i++)a.pages[i].setPadding(0,e.top,0,0);
        int commands=u.dp(compact?2:10);
        a.home.commands.setPadding(commands,0,commands,0);
        a.courses.body.setPadding(side,u.dp(6),side,u.dp(18));
        a.profile.body.setPadding(list,u.dp(compact?4:16),list,u.dp(16));
        a.records.body.setPadding(list,u.dp(compact?4:16),list,u.dp(16));
        // Each outer column already has a 2dp margin. Extend the card, inset its text.
        int gap=u.dp(compact?2:6),pad=u.dp(4);
        w.panel.setPadding(e.left+gap,e.top,e.right+gap,Math.max(e.bottom,u.dp(compact?4:6)));
        w.head.setPadding(e.localLeft,0,e.localRight,0);
        w.goalBottom.setPadding(e.localLeft,0,e.localRight,0);
        w.speedCol.setPadding(Math.max(pad,e.localLeft-gap),pad,pad,pad);
        for(HeartCard card:new HeartCard[]{w.goalHeart,w.monitor})
            card.setPadding(u.dp(8),0,Math.max(u.dp(8),e.localRight-gap),u.dp(5));
        w.hardware.setPadding(0,0,e.localRight,0);
        w.grid.setPadding(0,0,w.grid.getParent()==w.deviceCol?e.localRight:0,0);
    }
}
