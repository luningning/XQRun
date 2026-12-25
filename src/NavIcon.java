package local.xq.run;
import android.graphics.*;
import android.graphics.drawable.Drawable;

final class NavIcon extends Drawable {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int id,size;
    NavIcon(int id,int color,int size){
        this.id=id;this.size=size;p.setColor(color);p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeWidth(1.8f);
    }
    public int getIntrinsicWidth(){return size;}
    public int getIntrinsicHeight(){return size;}
    public void draw(Canvas c){
        c.save();c.scale(size/26f,size/26f);
        switch(id){
            case 0:
                c.drawCircle(16,4,1.6f,p);
                c.drawLines(new float[]{5,10,9,7,9,7,14,8,14,8,10,14,10,14,16,17,16,17,16,22,
                    14,8,17,12,17,12,22,10,10,14,7,19,7,19,2,19},p);break;
            case 1:
                c.drawRoundRect(3,5,23,20,3,3,p);
                c.drawLines(new float[]{11,9,16,12.5f,16,12.5f,11,16,11,16,11,9},p);break;
            case 2:
                for(int i=0;i<4;i++)c.drawLine(5+5*i,20,5+5*i,14-i*3,p);break;
            default:c.drawCircle(13,7,4,p);c.drawArc(5,14,21,28,180,180,false,p);c.drawLine(5,21,21,21,p);
        }
        c.restore();
    }
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    public void setAlpha(int n){p.setAlpha(n);}
    public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
}
