package local.xq.run;

import java.time.*;

final class HeartZones {
    static final String[] names={"放松中","热身中","燃脂中","有氧训练","无氧训练","极高强度","心率过高"};
    static final int[] colors={0xffb0b3ba,0xff65afff,0xff54df96,0xffffdb58,0xffff9743,0xffff5967,0xffff5967};
    private int selected=-1,pending=-1,previousMax;
    private long since,last;
    static int estimate(String birth){
        if(birth.isEmpty())return 0;
        int age=Period.between(LocalDate.parse(birth),LocalDate.now()).getYears();
        return age>0&&age<=120?220-age:0;
    }
    static int zone(int bpm,int max){
        if(max<=0||bpm<0)return -1;
        return Math.max(0,Math.min(6,bpm*10/max-4));
    }
    int update(int bpm,int max,long now){
        int next=zone(bpm,max);
        if(next<0||selected<0||next==6||max!=previousMax||now-last>HeartRate.FRESH_MS||now<last){
            selected=next;pending=-1;
        }else if(next==selected)pending=-1;
        else if(next!=pending){pending=next;since=now;}
        else if(now-since>=3000){selected=next;pending=-1;}
        last=now;previousMax=max;
        return selected;
    }
}
