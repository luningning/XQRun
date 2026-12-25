package local.xq.run;

final class HeartAutoTest {
    static void samples(HeartRate hr,long start,long end,int bpm){
        for(long t=start;t<=end;t+=1000)hr.sample(t,bpm,true);
    }
    public static void main(String[] args){
        assert HeartRate.parse(new byte[]{0,72})==72;
        assert HeartRate.parse(new byte[]{1,(byte)150,0})==150;
        assert HeartRate.parse(new byte[]{0,29})==-1&&HeartRate.parse(new byte[]{0,(byte)241})==-1;
        assert HeartRate.parse(new byte[]{0})==-1&&HeartRate.parse(new byte[]{1,10})==-1;
        assert HeartRate.parse(new byte[]{4,80})==-1&&HeartRate.parse(new byte[]{6,80})==80;
        assert HeartRate.parse(new byte[]{0x10,90})==90;
        HeartRate hr=new HeartRate();
        assert hr.value(1000)==-1&&!hr.fresh(0);
        for(int i=0;i<5;i++)assert hr.sample(1000+i*1000,100+i*5,true);
        assert hr.fresh(6000)&&hr.value(6000)==120&&hr.fresh(10000)&&!hr.fresh(10001)&&hr.value(10001)==-1;
        assert Math.abs(hr.average(6000,10000)-110)<.001;
        assert !hr.sample(6000,0,false)&&!hr.fresh(6000)&&hr.average(6000,10000)<0;
        HeartRate low=new HeartRate();
        HeartAuto auto=new HeartAuto();
        assert !auto.enabled()&&auto.evaluate(20000,low,50,80,100,140,5)==0;
        auto.start(10000);
        for(long t=11000;t<=15000;t+=1000)low.sample(t,95,true);
        assert auto.evaluate(15000,low,50,80,100,140,5)==0;
        for(long t=16000;t<=20000;t+=1000)low.sample(t,95,true);
        assert auto.evaluate(20000,low,50,80,100,140,5)==55;
        assert auto.evaluate(25000,low,55,80,100,140,5)==0;
        HeartRate high=new HeartRate();samples(high,40000,60000,150);
        assert auto.evaluate(60000,high,55,80,100,140,5)==50;
        HeartRate mid=new HeartRate();samples(mid,80000,95000,120);
        assert auto.evaluate(95000,mid,50,80,100,140,5)==0;
        HeartRate cap=new HeartRate();samples(cap,100000,115000,90);
        assert auto.evaluate(115000,cap,78,80,100,140,5)==80;
        HeartRate floor=new HeartRate();samples(floor,120000,135000,160);
        assert auto.evaluate(135000,floor,11,80,100,140,5)==10;
        assert auto.evaluate(155000,low,80,80,100,140,5)==0;
        assert auto.evaluate(155000,new HeartRate(),80,80,100,140,5)==0;
        auto.cancel();assert !auto.enabled()&&auto.evaluate(200000,low,50,80,100,140,5)==0;
        assert HeartAuto.validZone(100,140)&&!HeartAuto.validZone(140,140)&&!HeartAuto.validZone(0,140);
        HeartRate manualHr=new HeartRate();HeartAuto manual=new HeartAuto();
        manual.start(1000);
        for(long t=2000;t<=12000;t+=1000)manualHr.sample(t,95,true);
        assert manual.evaluate(12000,manualHr,50,80,100,140,5)==55;
        manual.rearm(20000);
        assert manual.enabled()&&manual.evaluate(25000,manualHr,55,80,100,140,5)==0;
        for(long t=21000;t<=25000;t+=1000)manualHr.sample(t,95,true);
        assert manual.evaluate(25000,manualHr,55,80,100,140,5)==0;
        for(long t=26000;t<=30000;t+=1000)manualHr.sample(t,95,true);
        assert manual.evaluate(30000,manualHr,55,80,100,140,3)==58;
        assert manual.evaluate(35000,manualHr,58,80,100,140,3)==0;
        System.out.println("PASS HRS parsing and heart-rate auto policy: zone, warmup, cooldown, caps, stale/contact");
    }
}
