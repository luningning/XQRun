package local.xq.run;
import java.util.Locale;

/** Human-readable duration in Chinese units. Whole seconds are floored, never rounded up. */
final class DurationText {
    static String format(long ms){
        long seconds=Math.max(0,ms)/1000;
        long h=seconds/3600,min=seconds%3600/60,sec=seconds%60;
        if(h>0)return h+"小时"+min+"分"+String.format(Locale.ROOT,"%02d秒",sec);
        if(min>0)return min+"分"+String.format(Locale.ROOT,"%02d秒",sec);
        return sec+"秒";
    }
}
