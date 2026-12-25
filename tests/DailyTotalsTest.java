package local.xq.run;
import java.time.LocalDate;

final class DailyTotalsTest {
    public static void main(String[] args){
        DailyTotals d=new DailyTotals();
        LocalDate day=LocalDate.of(2026,12,24),next=day.plusDays(1);
        d.addRun(day,1234.5,60000,1,0);
        d.addRun(day,765.5,120000,2,0);
        d.addRun(day,500,30000,3,0);
        d.addRun(day,999,1000,1,1);
        d.addRun(day,777,1000,0,0);
        d.addRun(next,2500,180000,1,0);
        DailyTotals.Day a=d.get(day);
        assert Math.abs(a.meters-2000)<.001&&a.ms==180000;
        DailyTotals.Day b=d.get(next);
        assert Math.abs(b.meters-2500)<.001&&b.ms==180000;
        DailyTotals.Day empty=d.get(day.plusDays(2));
        assert empty.meters==0&&empty.ms==0;
        d.add(null,100,10);
        d.add(day,Double.NaN,1000);
        d.add(day,100,-5);
        a=d.get(day);
        assert Math.abs(a.meters-2000)<.001&&a.ms==180000;
        assert DailyTotals.counts(1,0)&&DailyTotals.counts(2,0);
        assert !DailyTotals.counts(0,0)&&!DailyTotals.counts(3,0)&&!DailyTotals.counts(1,1);
        System.out.println("PASS daily totals: merge, days, exclusions and invalid input");
    }
}
