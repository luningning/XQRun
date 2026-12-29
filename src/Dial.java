package local.xq.run;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Draw in a fixed design space, then fit to the available width and height. */
final class Dial extends View {
    private int value=-1;
    private float arc=-1;
    private android.animation.ValueAnimator motion;
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF ring=new RectF(-123,-123,123,123);
    private final Typeface number=Typeface.create("sans-serif-black",Typeface.NORMAL);
    Dial(Context context){super(context);}
    void update(int v){
        if(v<0||v>120)v=-1;
        if(value==v)return;
        if(motion!=null)motion.cancel();
        if(value>=0&&v>=0&&isShown()&&((Main)getContext()).ui.motionAllowed()){
            motion=android.animation.ValueAnimator.ofFloat(arc,v);
            motion.setDuration(320);
            motion.addUpdateListener(anim->{arc=(float)anim.getAnimatedValue();invalidate();});
            motion.start();
        }else arc=v;
        value=v;
        setContentDescription("实时速度 "+Workout.km(v)+" 千米每小时");
        invalidate();
    }
    @Override protected void onDraw(Canvas c){
        float s=Math.min(getWidth()/292f,getHeight()/176f);
        c.save();c.translate(getWidth()/2f,getHeight()/2f+49*s);c.scale(s,s);
        pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(14);
        for(int i=0;i<60;i++){
            pen.setColor(2*i<arc?0xffc2fa32:0xff323439);
            c.drawArc(ring,165+i*3.5f,2.56f,false,pen);
        }
        pen.setStyle(Paint.Style.FILL);pen.setTextAlign(Paint.Align.CENTER);
        pen.setTypeface(Typeface.DEFAULT_BOLD);pen.setTextSize(16);
        float center=-(pen.ascent()+pen.descent())/2;
        for(int i=0;i<=6;i++){
            double angle=Math.toRadians(165+i*35);
            float x=(float)Math.cos(angle),y=(float)Math.sin(angle);
            boolean selected=i==Workout.dialMark(value);
            pen.setColor(selected?0xffc2fa32:Color.WHITE);
            pen.setStrokeWidth(selected?2.5f:1.7f);
            c.drawLine(113*x,113*y,105*x,105*y,pen);
            c.drawText(Integer.toString(2*i),91*x,91*y+center,pen);
        }
        pen.setColor(Color.WHITE);pen.setTypeface(number);pen.setTextSize(65);
        String speed=Workout.km(value);
        float width=pen.measureText(speed);
        if(width>122)pen.setTextSize(65*122/width);
        c.drawText(speed,0,1,pen);
        pen.setTypeface(Typeface.DEFAULT);pen.setTextSize(17);
        c.drawText("km/h",0,27,pen);c.restore();
    }
}
