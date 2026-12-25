package local.xq.run;

final class DurationTextTest {
    public static void main(String[] args){
        assert DurationText.format(-1).equals("0秒");
        assert DurationText.format(0).equals("0秒");
        assert DurationText.format(999).equals("0秒");
        assert DurationText.format(1000).equals("1秒");
        assert DurationText.format(59999).equals("59秒");
        assert DurationText.format(60000).equals("1分00秒");
        assert DurationText.format(65000).equals("1分05秒");
        assert DurationText.format(3599000).equals("59分59秒");
        assert DurationText.format(3600000).equals("1小时0分00秒");
        assert DurationText.format(3665000).equals("1小时1分05秒");
        assert DurationText.format(360000000L).equals("100小时0分00秒");
        System.out.println("PASS human duration: seconds, minutes, hours, floor and clamp");
    }
}
