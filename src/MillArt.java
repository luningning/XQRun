package local.xq.run;
import android.view.View;
import android.graphics.*;

final class MillArt extends View {
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    MillArt(Main a){super(a);setContentDescription("跑步机示意图");}
    void line(Canvas c,int color,float width,float x,float y,float xx,float yy){
        p.setColor(color);p.setStrokeWidth(width);c.drawLine(x,y,xx,yy,p);
    }
    protected void onDraw(Canvas c){
        float scale=Math.min(getWidth()/220f,getHeight()/136f);
        c.translate((getWidth()-220*scale)/2,(getHeight()-136*scale)/2);c.scale(scale,scale);
        p.setStrokeCap(Paint.Cap.ROUND);p.setColor(0xff121316);c.drawOval(9,100,212,132,p);
        Path path=new Path();path.moveTo(16,111);path.lineTo(76,85);path.lineTo(206,92);path.lineTo(151,121);path.close();
        p.setColor(0xff4d515a);c.drawPath(path,p);
        line(c,0xff17191d,7,75,89,62,27);line(c,0xff9399a1,2,72,86,59,27);
        line(c,0xff272a30,14,76,93,181,99);line(c,0xff272a30,14,47,103,159,109);
        line(c,0xff888e94,3,18,109,151,118);line(c,0xff111318,9,19,114,150,123);
        line(c,Ui.LIME,2,91,118,141,122);line(c,0xff17191d,10,35,111,22,44);
        line(c,0xff9ca3aa,2,31,107,18,44);line(c,0xff111216,11,22,43,61,23);
        line(c,0xff84898f,3,21,39,61,19);line(c,0xff0d0e10,6,22,44,53,47);
        line(c,0xff121315,12,28,34,53,22);line(c,Ui.LIME,2,34,31,43,27);
    }
}
