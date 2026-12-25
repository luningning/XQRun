package local.xq.run;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Local track illustration, deterministic for each course. */
final class CourseCover extends View {
    final int seed;
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    CourseCover(Context c,Course plan){super(c);seed=plan.id.hashCode()&1023;}
    protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight();int[] colors={0xff536372,0xff467163,0xff515879,0xff79654a};
        paint.setShader(new LinearGradient(0,0,w,h,0xff171a20,colors[seed%4],Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,paint);paint.setShader(null);
        c.save();c.rotate(-25-seed%24,w*.8f,h*.5f);
        paint.setStyle(Paint.Style.STROKE);
        for(int i=0;i<19;i++){
            float r=h*(.14f+i*.063f);
            paint.setStrokeWidth(i==6?h*.042f:h*.007f);
            paint.setColor(i==6?0xb0c2fa32:0x59ffffff);
            c.drawRoundRect(w*.84f-r,h*.52f-r,w*1.5f+r,h*.52f+r,r,r,paint);
        }
        c.restore();paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0,0,w,0,0xff15181c,0x0815181c,Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,paint);
    }
}
