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
            case 4:
                c.drawLine(6,19,19,4,p);c.drawLine(10,21,22,7,p);c.drawLine(19,4,22,7,p);
                c.drawArc(3,16,11,24,-40,250,false,p);break;
            case 5:
                c.drawCircle(12,14,9,p);c.drawCircle(12,14,4,p);c.drawLine(12,14,23,3,p);break;
            case 6:
                for(int i=0;i<3;i++){float y=6+i*7,x=i==1?16:9;
                    c.drawLine(3,y,x-2,y,p);c.drawCircle(x,y,2,p);c.drawLine(x+2,y,23,y,p);}
                break;
            case 7:
                c.drawRoundRect(5,5,21,21,4,4,p);c.drawLine(9,2,17,2,p);c.drawLine(9,24,17,24,p);
                c.drawLines(new float[]{7,14,10,14,10,14,12,10,12,10,14,16,14,16,16,13,16,13,19,13},p);break;
            case 8:
                for(int y:new int[]{4,14}){c.drawRoundRect(3,y,23,y+8,2,2,p);c.drawPoint(7,y+4,p);}break;
            case 10:
                c.drawRoundRect(2,4,24,18,2.5f,2.5f,p);
                c.drawLine(13,18,13,22,p);c.drawLine(8,22,18,22,p);break;
            case 9:
                c.drawRoundRect(2,18,23,22,2,2,p);
                c.drawLines(new float[]{20,18,16,5,16,5,9,5,9,5,11,9,11,9,18,9,17,8,21,8},p);break;
            default:c.drawCircle(13,7,4,p);c.drawArc(5,14,21,28,180,180,false,p);c.drawLine(5,21,21,21,p);
        }
        c.restore();
    }
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    public void setAlpha(int n){p.setAlpha(n);}
    public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
}
