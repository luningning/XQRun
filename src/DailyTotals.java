package local.xq.run;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

/** Pure aggregation of saved, non-test runs by local start date. Units: metres, active ms. */
final class DailyTotals {
    static final class Day {
        double meters;
        long ms;
        void add(double distance,long duration){
            meters+=distance;ms+=duration;
        }
    }
    final Map<LocalDate,Day> days=new TreeMap<>();
    static boolean counts(int status,int test){return test==0&&status!=0&&status!=3;}
    void add(LocalDate date,double meters,long ms){
        if(date==null||!Double.isFinite(meters)||meters<0||ms<0)return;
        days.computeIfAbsent(date,k->new Day()).add(meters,ms);
    }
    void addRun(LocalDate date,double meters,long ms,int status,int test){
        if(counts(status,test))add(date,meters,ms);
    }
    Day get(LocalDate date){
        Day day=days.get(date);
        return day==null?new Day():day;
    }
}
