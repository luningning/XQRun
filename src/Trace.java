package local.xq.run;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import static local.xq.run.Ui.*;

final class Trace extends View {
    final Records r;final TextView hint;
    int cursor=-1;
    Trace(Records r,TextView hint){super(r.a);this.r=r;this.hint=hint;}
    static float value(JSONArray p,int kind){
        int v=p.optInt(5);
        return kind==0?v/10f:kind==1?v>0?600f/v:-1:p.optInt(6);
    }
    protected void onDraw(Canvas c){
        drawPlot(c,r,getWidth(),getHeight(),cursor);
    }
    static void drawPlot(Canvas c,Records r,int width,int height,int cursor){
        Paint pen=new Paint(1);pen.setStrokeWidth(4);pen.setColor(LINE);
        for(int i=1;i<=4;i++)c.drawLine(0,height*i/4f,width,height*i/4f,pen);
        float max=12;
        JSONArray ps=r.points;
        for(int i=0;i<ps.length();i++)max=Math.max(max,value(ps.optJSONArray(i),r.chart));
        float lastX=0,lastY=-1,goal=-1;int prev=-1;
        long end=Math.max(1,r.run.optLong(4)),last=0;
        for(int i=0;i<ps.length();i++){
            JSONArray p=ps.optJSONArray(i);
            float x=width*(float)p.optLong(1)/end,v=value(p,r.chart);
            float y=height*(1-v/max*.94f),g=height*(1-p.optInt(7)/10f/max*.94f);
            if(prev==4){pen.setColor(LINE);c.drawRect(lastX,0,x,height,pen);}
            if(p.optLong(1)-last<=2500){
                if(r.chart==0&&goal>=0&&goal<=height){pen.setColor(DIM);c.drawLine(lastX,goal,x,goal,pen);}
                if(prev==3&&lastY>=0&&lastY<=height&&v>=0){pen.setColor(LIME);c.drawLine(lastX,lastY,x,y,pen);}
            }
            if(cursor==i){pen.setColor(FG);c.drawLine(x,0,x,height,pen);}
            last=p.optLong(1);lastX=x;lastY=y;goal=g;prev=p.optInt(4);
        }
    }
    public boolean onTouchEvent(MotionEvent e){
        getParent().requestDisallowInterceptTouchEvent(e.getAction()!=1&&e.getAction()!=3);
        long target=(long)(e.getX()/getWidth()*r.run.optLong(4)),min=Long.MAX_VALUE;
        for(int i=0;i<r.points.length();i++){
            long d=Math.abs(target-r.points.optJSONArray(i).optLong(1));
            if(d<min){min=d;cursor=i;}
        }
        if(cursor>=0){
            JSONArray p=r.points.optJSONArray(cursor);
            hint.setText(Records.time(p.optLong(1))+"   "+Workout.km(p.optInt(5))+" km/h    "+Workout.pace(p.optInt(5)/10.)+"    "+Records.power(p.optInt(6)));
        }
        invalidate();return true;
    }
}
