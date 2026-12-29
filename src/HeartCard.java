package local.xq.run;

import android.graphics.*;
import android.view.View;
import android.widget.*;
import android.util.TypedValue;
import static local.xq.run.Ui.*;

/** Presentation only. Both orientations use the active training session's zone. */
final class HeartCard extends LinearLayout {
    final Training owner;
    final Ui u;
    final TextView value,badge,note;
    final Switch auto;
    final Scale scale;
    int lastZone=-2;
    boolean outlined;

    final boolean readOnly;
    final TextView heart;
    final HeartZones freeZones=new HeartZones();
    HeartCard(Training training){this(training,false);}
    HeartCard(Training training,boolean readOnly){
        super(training.a);
        this.readOnly=readOnly;owner=training;u=owner.u;
        setOrientation(VERTICAL);
        setPadding(u.dp(8),0,u.dp(8),u.dp(5));
        setBackground(u.surface(CARD,16,LINE));
        LinearLayout row=u.row(this,38);
        heart=fit(24);heart.setText("♥");row.addView(heart,u.dp(28),-1);
        value=fit(32);u.flex(row,value,0);
        badge=fit(13);badge.setPadding(u.dp(3),0,u.dp(3),0);
        row.addView(badge,u.dp(62),u.dp(25));
        auto=owner.heartSwitch();
        auto.setContentDescription("心率自动调速");

        scale=new Scale();addView(scale,-1,u.dp(29));
        note=fit(13);addView(note,-1,u.dp(19));
        if(!readOnly){
            auto.setGravity(android.view.Gravity.CENTER_VERTICAL);
            auto.setPadding(u.dp(4),0,u.dp(4),0);
            addView(auto,-1,u.dp(48));
        }
    }
    @Override protected void onMeasure(int width,int height){
        // Reserve room for the two device tiles even in a short landscape window.
        int available=MeasureSpec.getSize(height);
        boolean compact=!readOnly&&MeasureSpec.getMode(height)!=MeasureSpec.UNSPECIFIED&&available<u.dp(200);
        getChildAt(0).getLayoutParams().height=u.dp(compact?30:38);
        auto.setTextSize(TypedValue.COMPLEX_UNIT_DIP,compact?11:13);
        super.onMeasure(width,height);
    }
    TextView fit(int size){
        TextView t=u.label("",size,FG,true);
        t.setSingleLine(true);t.setHorizontallyScrolling(false);
        t.setAutoSizeTextTypeUniformWithConfiguration(9,size,1,TypedValue.COMPLEX_UNIT_SP);
        return t;
    }
    void render(long now,boolean blocked){
        Main a=owner.a;
        if(!readOnly)owner.syncHeartSwitch(auto,now,blocked);
        boolean on=auto.isChecked()&&owner.heartAuto.enabled();
        if(on!=outlined){outlined=on;setBackground(u.surface(CARD,16,on?LIME:LINE));}
        int bpm=a.heart.value(now);
        int max=a.prefs.getInt("hrMax",HeartZones.estimate(a.prefs.getString("birth","")));
        int zone=(readOnly?freeZones:owner.zones).update(bpm,max,now);
        beat(bpm);
        heart.setTextColor(bpm<0?DIM:0xffff637c);
        value.setText((bpm<0?"—":String.valueOf(bpm))+" bpm");
        value.setTextColor(bpm<0?DIM:u.color(FG,PINK));
        badge.setVisibility(zone==6||a.prefs.getBoolean("hrBadge",true)?VISIBLE:GONE);
        if(zone!=lastZone){
            if(lastZone>=0&&zone>=0&&zone<6&&isShown()&&u.fadeAllowed()){
                badge.setAlpha(.6f);badge.animate().alpha(1).setDuration(240).start();
            }else{badge.animate().cancel();badge.setAlpha(1);}
            lastZone=zone;
            int color=zone<0?DIM:HeartZones.colors[zone];
            badge.setTextColor(color);
            badge.setBackground(u.surface((color&0xffffff)|0x25000000,14,0));
        }
        badge.setText(zone<0?(bpm<0?"等待心率":"未设分区"):HeartZones.names[zone]);
        scale.setVisibility(max>0&&a.prefs.getBoolean("hrBar",true)?VISIBLE:GONE);
        note.setVisibility(readOnly&&zone>=0&&zone!=6?GONE:VISIBLE);
        scale.max=max;scale.move(bpm);scale.zone=zone;scale.invalidate();
        int lo=a.prefs.getInt("hrLow",HeartAuto.DEFAULT_LOW),hi=a.prefs.getInt("hrHigh",HeartAuto.DEFAULT_HIGH);
        String target="目标 "+lo+"–"+hi+" bpm";
        String status=bpm<lo?"低于目标":bpm>hi?"高于目标":"区间内";
        if(bpm<0)note.setText(a.heartSensor.connected?"等待心率数据":"未连接心率设备");
        else if(zone==6)note.setText("心率过高 · 请降低强度");
        else if(on){
            Workout w=a.w;
            if(w.fresh(now)&&w.phase==1&&w.target!=w.speed)
                status=w.target>w.speed?"加速中":"减速中";
            else if(owner.heartAuto.warming(now))status="采集中";
            note.setText(target+" · "+status);
        }
        else if(max==0)note.setText("请设置出生日期或最大心率");
        else note.setText(target+" · 最大心率的 "+Math.round(100f*bpm/max)+"%");
        note.setTextColor(zone==6?RED:on?LIME:DIM);
    }
    private int pulseRate=-1;
    private android.animation.ObjectAnimator pulse;
    private void beat(int bpm){
        if(!isShown()||!u.motionAllowed())bpm=-1;
        if(pulseRate==bpm)return;
        pulseRate=bpm;
        if(pulse!=null)pulse.cancel();
        heart.setScaleX(1);heart.setScaleY(1);
        if(bpm<=0||!android.animation.ValueAnimator.areAnimatorsEnabled())return;
        pulse=android.animation.ObjectAnimator.ofPropertyValuesHolder(heart,
            android.animation.PropertyValuesHolder.ofFloat("scaleX",1,1.14f,1,1,1),
            android.animation.PropertyValuesHolder.ofFloat("scaleY",1,1.14f,1,1,1));
        pulse.setDuration(60000/bpm);pulse.setRepeatCount(-1);pulse.start();
    }
    @Override public void onVisibilityAggregated(boolean shown){
        super.onVisibilityAggregated(shown);if(!shown&&heart!=null)beat(-1);
    }
    final class Scale extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path pointer=new Path();
        int bpm=-1,max,zone;
        float pointerBpm;
        android.animation.ValueAnimator slide;
        void move(int next){
            if(next==bpm)return;
            if(slide!=null)slide.cancel();
            if(next>=0&&bpm>=0&&isShown()&&u.motionAllowed()){
                slide=android.animation.ValueAnimator.ofFloat(pointerBpm,next);
                slide.setDuration(350);
                slide.addUpdateListener(v->{pointerBpm=(float)v.getAnimatedValue();invalidate();});
                slide.start();
            }else pointerBpm=next;
            bpm=next;
        }
        Scale(){super(owner.a);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(u.dp(10));}
        protected void onDraw(Canvas c){
            if(max<=0)return;
            float pad=u.dp(11),width=getWidth()-2*pad,step=width/5;
            for(int i=0;i<=5;i++){
                float x=pad+i*step;
                if(i<5){
                    paint.setColor(HeartZones.colors[i+1]);
                    paint.setAlpha(zone==i+1||zone==6&&i==4?255:130);
                    c.drawRoundRect(x,u.dp(7),x+step-u.dp(1),u.dp(13),u.dp(2),u.dp(2),paint);
                }
                paint.setColor(DIM);
                c.drawText(String.valueOf((max*(5+i)+9)/10),x,u.dp(26),paint);
            }
            if(bpm<0)return;
            float x=pad+width*Math.max(0f,Math.min(1f,2f*pointerBpm/max-1));
            paint.setColor(FG);pointer.reset();
            pointer.moveTo(x-u.dp(5),0);pointer.lineTo(x+u.dp(5),0);
            pointer.lineTo(x,u.dp(8));pointer.close();c.drawPath(pointer,paint);
        }
    }
}
