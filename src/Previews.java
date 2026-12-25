package local.xq.run;

import android.widget.*;
import android.view.*;
import static local.xq.run.Ui.*;

/** No connection or control references on preview screens. */
final class Previews {
    static View make(Main a,int page){
        Ui u=a.ui;
        ScrollView scroll=new ScrollView(a);LinearLayout body=u.column();
        body.setPadding(u.dp(18),u.dp(16),u.dp(18),u.dp(10));scroll.addView(body);
        String title=new String[]{"","训练课程","运动记录","我的"}[page];
        TextView h=u.label(title,27,FG,true);h.setGravity(Gravity.START);body.addView(h);
        u.note(body,"界面预览   /   示例数据",LIME);
        {
            u.card(body,"卢小沐","乔跑     XQ RUN");
            u.card(body,"小乔 Smart Run","蓝牙跑步机   ·   示例设备");
            u.card(body,"偏好设置","身体数据     ·     运动目标     ·     数据卡片");
            u.card(body,"设备与数据","语音播报     ·     设备管理     ·     数据备份");
            u.note(body,"乔跑   v"+BuildInfo.VERSION,DIM);
        }
        return scroll;
    }
    private static void chart(Ui u,LinearLayout box,int[] heights,int height){
        LinearLayout row=u.row(box,height);row.setGravity(Gravity.BOTTOM);
        for(int n:heights){
            View bar=new View(u.a);bar.setBackground(u.surface(LIME,3,0));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,u.dp(height*n/10),1);
            lp.setMargins(u.dp(2),0,u.dp(2),0);row.addView(bar,lp);
        }
    }
}
