package local.xq.run;

import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

final class Ui {
    static final int BG=0xff101114, CARD=0xff212327, FG=0xfffafafa,
        DIM=0xffb0b3ba, LIME=0xffc2fa32, RED=0xffff7077, LINE=0xff383b41;
    final Activity a;
    Ui(Activity activity){a=activity;}
    int dp(int x){return Math.round(x*a.getResources().getDisplayMetrics().density);}
    GradientDrawable surface(int color,int r,int edge){
        GradientDrawable d=new GradientDrawable();
        d.setColor(color);d.setCornerRadius(dp(r));
        if(edge!=0)d.setStroke(dp(1),edge);
        return d;
    }
    LinearLayout column(){
        LinearLayout l=new LinearLayout(a);l.setOrientation(LinearLayout.VERTICAL);return l;
    }
    LinearLayout row(LinearLayout parent,int h){
        LinearLayout l=new LinearLayout(a);l.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(l,-1,dp(h));return l;
    }
    TextView label(String s,int size,int color,boolean bold){
        TextView v=new TextView(a);v.setText(s);v.setTextSize(size);v.setTextColor(color);
        v.setGravity(Gravity.CENTER);v.setIncludeFontPadding(false);
        if(bold)v.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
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
