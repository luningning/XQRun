package local.xq.run;

/** Latest standard BLE Heart Rate Measurement value plus a short smoothing history. */
final class HeartRate {
    static final int MIN_BPM=30,MAX_BPM=240;
    static final long FRESH_MS=5000,WINDOW_MS=10000;
    private static final int HISTORY=64;
    private final long[] times=new long[HISTORY];
    private final int[] values=new int[HISTORY];
    private int count,next;
    private int bpm=-1;
    private long at=-1;
    static int parse(byte[] data){
        if(data==null||data.length<2)return -1;
        int flags=data[0]&0xff;
        if((flags&0x04)!=0&&(flags&0x02)==0)return -1;
        int value;
        if((flags&1)==0)value=data[1]&0xff;
        else{
            if(data.length<3)return -1;
            value=(data[1]&0xff)|((data[2]&0xff)<<8);
        }
        return value>=MIN_BPM&&value<=MAX_BPM?value:-1;
    }
    boolean sample(long now,int value,boolean contact){
        if(!contact||value<MIN_BPM||value>MAX_BPM){clear();return false;}
        bpm=value;at=now;
        times[next]=now;values[next]=value;next=(next+1)%HISTORY;if(count<HISTORY)count++;
        return true;
    }
    void clear(){bpm=-1;at=-1;count=0;next=0;}
    boolean fresh(long now){return at>=0&&now>=at&&now-at<=FRESH_MS;}
    int value(long now){return fresh(now)?bpm:-1;}
    double average(long now,long window){
        if(window<=0||!fresh(now))return -1;
        int n=0,sum=0;
        for(int i=0;i<count;i++)if(times[i]<=now&&now-times[i]<=window){n++;sum+=values[i];}
        return n>=3?(double)sum/n:-1;
    }
}
