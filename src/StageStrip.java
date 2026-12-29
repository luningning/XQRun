package local.xq.run;

import android.graphics.*;
import android.view.View;

/** Stage width follows duration and height follows the planned speed. */
final class StageStrip extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Lesson session;
    StageStrip(Main a){super(a);}
    void bind(Lesson s){
        session=s;
        setContentDescription("课程速度曲线，第 "+(s.index+1)+" 段");
        invalidate();
    }
    static String next(Lesson s){
        if(s.index+1>=s.course.parts.size())return "最后一段";
        Course.Part p=s.course.parts.get(s.index+1);
        return "下一段  "+p.name+"  "+Workout.km(p.speed)+" km/h · "+Workout.clock(p.sec);
    }
    protected void onDraw(Canvas canvas){
        if(session==null)return;
        Course course=session.course;
        float x=0,scale=getWidth()/(float)course.seconds(),peak=course.peak();
        float density=getResources().getDisplayMetrics().density;
        boolean label=course.parts.size()<=12&&getHeight()>density*30;
        float bottom=getHeight()-(label?density*14:0);
        for(int i=0;i<course.parts.size();i++){
            Course.Part p=course.parts.get(i);
            float width=scale*p.sec,gap=Math.min(width*.1f,density*2);
            boolean current=i==session.index;
            paint.setColor(current?Ui.LIME:i<session.index?0xff488546:0xff50535b);
            if(current&&!session.paused&&isShown()&&((Main)getContext()).ui.motionAllowed()){
                paint.setAlpha(225+(int)(30*Math.sin(android.os.SystemClock.uptimeMillis()*.004)));
                postInvalidateDelayed(65);
            }
            canvas.drawRoundRect(x+gap,bottom*(1-p.speed/peak),x+width-gap,bottom,gap,gap,paint);
            if(label&&width>density*17){
                paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(10*density);
                paint.setColor(current?Ui.LIME:Ui.DIM);
                canvas.drawText(""+(i+1),x+width/2,getHeight()-density,paint);
            }
            x+=width;
        }
    }
}
