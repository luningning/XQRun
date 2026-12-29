package local.xq.run;

import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

final class Ui {
    static final int BG=0xff101114, CARD=0xff212327, FG=0xfffafafa,
        DIM=0xffb0b3ba, LIME=0xffc2fa32, RED=0xffff7077, LINE=0xff383b41;
    static final int MINT=0xff63e6d2, GOLD=0xffffd60a, PINK=0xffff4469, PURPLE=0xffbf9af2,
        ORANGE=0xffff9f46, BLUE=0xff49adff;
    final Main a;
    boolean glass,glow,motion,reduce,systemFont;
    int opacity;
    Ui(Main activity){a=activity;load();}
    void load(){
        glass=a.prefs.getBoolean("glass",false);
        glow=a.prefs.getBoolean("glow",true);
        motion=a.prefs.getBoolean("motion",true);
        reduce=a.prefs.getBoolean("reduceMotion",false);
        systemFont=a.prefs.getBoolean("systemFont",true);
        opacity=a.prefs.getInt("glassOpacity",60);
    }
    boolean fadeAllowed(){return motion&&android.animation.ValueAnimator.areAnimatorsEnabled();}
    boolean motionAllowed(){return fadeAllowed()&&!reduce;}
    int dp(int x){return Math.round(x*a.getResources().getDisplayMetrics().density);}
    int color(int classic,int vivid){return glass?vivid:classic;}
    int metric(int id){
        switch(id){
            case 0:case 9:return GOLD;
            case 1:case 8:case 12:return MINT;
            case 2:case 13:return ORANGE;
            case 4:case 6:return PURPLE;
            case 15:return PINK;
            default:return LIME;
        }
    }
    final class Surface extends GradientDrawable {
        final int base,radius,edge;
        Surface(int c,int r,int e){base=c;radius=r;edge=e;style();}
        void style(){
            boolean pane=glass&&(base==CARD||base==BG||base==LINE||base==0xff191b1f);
            setCornerRadius(dp(glass&&radius>=10?radius+5:radius));
            if(pane){
                int alpha=246-opacity;
                setOrientation(Orientation.TL_BR);
                setColors(new int[]{((alpha+9)<<24)|0x353b40,(alpha<<24)|0x1c2025,(alpha<<24)|0x111419});
                setStroke(Math.max(1,dp(1)),edge==0||edge==LINE?0x409caeb8:edge);
            }else{
                setColor(base);setStroke(edge==0?0:dp(1),edge);
            }
        }
    }
    GradientDrawable surface(int color,int r,int edge){return new Surface(color,r,edge);}
    private final class Ambient extends android.graphics.drawable.Drawable {
        final Paint paint=new Paint();
        protected void onBoundsChange(Rect b){
            paint.setShader(new RadialGradient(b.width()*.09f,0,Math.max(1,b.width()*.72f),
                new int[]{0xff03453a,0xff01221f,0xff000000},null,Shader.TileMode.CLAMP));
        }
        public void draw(Canvas c){c.drawRect(getBounds(),paint);}
        public int getOpacity(){return PixelFormat.OPAQUE;}
        public void setAlpha(int alpha){paint.setAlpha(alpha);}
        public void setColorFilter(ColorFilter f){paint.setColorFilter(f);}
    }
    void backdrop(View v){
        if(glass&&glow)v.setBackground(new Ambient());else v.setBackgroundColor(glass?Color.BLACK:BG);
    }
    void refresh(){
        load();
        backdrop(a.wide.portrait);backdrop(a.wide.panel);
        a.nav.setBackground(surface(0xff191b1f,glass?26:0,0));
        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)a.nav.getLayoutParams();
        int gap=glass?dp(a.prefs.getBoolean("compactCards",true)?4:8):0;lp.setMargins(gap,gap,gap,gap);a.nav.setLayoutParams(lp);
        styleTree(a.wide.portrait);styleTree(a.wide.panel);styleTree(a.home.details);
        for(TextView b:a.home.quick)b.setBackground(surface(b.isSelected()?LIME:CARD,glass?26:14,0));
        a.layout.apply();
    }
    void tintSwitch(Switch sw){
        if(sw.getTag()==null)sw.setTag(sw.getTrackTintList());
        if(glass)sw.setTrackTintList(new android.content.res.ColorStateList(
                new int[][]{{android.R.attr.state_checked},{}},new int[]{0xff30b956,0xff50535a}));
        else if(sw.getTag() instanceof android.content.res.ColorStateList)
            sw.setTrackTintList((android.content.res.ColorStateList)sw.getTag());
    }
    void styleTree(View v){
        if(v.getBackground() instanceof Surface)((Surface)v.getBackground()).style();
        if(v instanceof Label)((Label)v).font();
        if(v instanceof Switch)tintSwitch((Switch)v);
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++)styleTree(group.getChildAt(i));
        }
        v.invalidate();
    }
    final class Label extends TextView{
        final boolean bold;
        Label(boolean heavy){super(Ui.this.a);bold=heavy;}
        void font(){
            setTypeface(Typeface.create(systemFont?(bold?"sans-serif-medium":"sans-serif"):"sans-serif-condensed",bold?Typeface.BOLD:Typeface.NORMAL));
            setFontFeatureSettings(glass?"tnum":null);
            if(getStateListAnimator()!=null&& !motionAllowed()){
                setStateListAnimator(null);setScaleX(1);setScaleY(1);
            }else if(motionAllowed()&&press!=null&&getStateListAnimator()==null)setStateListAnimator(press);
        }
        android.animation.StateListAnimator press;
    }
    LinearLayout column(){
        LinearLayout l=new LinearLayout(a);l.setOrientation(LinearLayout.VERTICAL);return l;
    }
    LinearLayout row(LinearLayout parent,int h){
        LinearLayout l=new LinearLayout(a);l.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(l,-1,dp(h));return l;
    }
    TextView label(String s,int size,int color,boolean bold){
        Label v=new Label(bold);v.setText(s);v.setTextSize(size);v.setTextColor(color);
        v.setGravity(Gravity.CENTER);v.setIncludeFontPadding(false);
        v.font();
        return v;
    }
    void flex(LinearLayout p,View v,int margin){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
        lp.setMargins(dp(margin),0,dp(margin),0);p.addView(v,lp);
    }
    TextView key(LinearLayout p,String title,int size,int bg,int fg,Runnable tap){
        TextView v=label(title,size,fg,true);
        v.setBackground(surface(bg,14,bg==CARD?LINE:0));
        v.setOnClickListener(x->tap.run());v.setFocusable(true);
        android.util.TypedValue attr=new android.util.TypedValue();
        a.getTheme().resolveAttribute(android.R.attr.selectableItemBackground,attr,true);
        v.setForeground(a.getDrawable(attr.resourceId));
        android.animation.StateListAnimator press=new android.animation.StateListAnimator();
        for(boolean down:new boolean[]{true,false}){
            float scale=down?.96f:1f;
            press.addState(down?new int[]{android.R.attr.state_pressed}:new int[]{},
                android.animation.ObjectAnimator.ofPropertyValuesHolder(v,
                    android.animation.PropertyValuesHolder.ofFloat("scaleX",scale),
                    android.animation.PropertyValuesHolder.ofFloat("scaleY",scale)).setDuration(100));
        }
        ((Label)v).press=press;if(motionAllowed())v.setStateListAnimator(press);
        flex(p,v,4);return v;
    }
    void arrow(LinearLayout parent,Runnable back){
        TextView v=label("←",19,FG,false);
        v.setContentDescription("返回");v.setOnClickListener(x->back.run());
        parent.addView(v,dp(48),dp(48));
    }
    void space(LinearLayout p,int n){p.addView(new View(a),-1,dp(n));}
    void enable(TextView v,boolean enabled){v.setEnabled(enabled);v.setAlpha(enabled?1f:.42f);}
    void note(LinearLayout p,String text,int color){
        TextView v=label(text,14,color,false);v.setGravity(Gravity.START);
        v.setPadding(dp(12),dp(10),dp(12),dp(10));p.addView(v,-1,-2);
    }
    void card(LinearLayout p,String title,String sub){
        LinearLayout l=column();l.setBackground(surface(CARD,16,0));
        l.setPadding(dp(16),dp(17),dp(16),dp(17));
        TextView t=label(title,20,FG,true);t.setGravity(Gravity.START);l.addView(t);
        space(l,9);TextView desc=label(sub,14,DIM,false);desc.setGravity(Gravity.START);l.addView(desc);
        p.addView(l,-1,-2);space(p,12);
    }
}
