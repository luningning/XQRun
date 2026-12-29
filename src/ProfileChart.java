package local.xq.run;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Duration-scaled course profile. */
final class ProfileChart extends View {
    private final Course course;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final boolean small;
    ProfileChart(Context context,Course c,boolean compact){
        super(context);course=c;small=compact;setContentDescription("分段速度曲线");
    }
    protected void onDraw(Canvas canvas){
        float w=getWidth(),h=getHeight(),d=getResources().getDisplayMetrics().density;
        float total=course.seconds(),peak=Math.max(10,course.peak());
        if(total==0)return;
        p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d);
        if(!small){
            p.setColor(0xff363b40);
            for(int i=1;i<=3;i++)canvas.drawLine(0,h*i/4,w,h*i/4,p);
        }
        if(((Main)getContext()).ui.glass){
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0,0,0,h,Ui.MINT,0xff057560,Shader.TileMode.CLAMP));
            float x=0;
            for(Course.Part step:course.parts){
                float width=w*step.sec/total,gap=Math.min(width*.08f,d*2);
                canvas.drawRoundRect(x+gap,h-(h-4*d)*step.speed/peak,x+width-gap,h,3*d,3*d,p);
                x+=width;
            }
            return;
        }
        path.reset();float x=0;
        for(Course.Part step:course.parts){
            float y=h-(h-4*d)*step.speed/peak;
            if(x==0)path.moveTo(0,y);else path.lineTo(x,y);
            x+=w*step.sec/total;path.lineTo(x,y);
        }
        p.setStrokeWidth(d*(small?2:3));p.setColor(Ui.LIME);
        canvas.drawPath(path,p);
        path.lineTo(w,h);path.lineTo(0,h);path.close();
        p.setStyle(Paint.Style.FILL);p.setShader(new LinearGradient(0,0,0,h,0x88c2fa32,0x08c2fa32,Shader.TileMode.CLAMP));
        canvas.drawPath(path,p);
    }
}
