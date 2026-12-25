package local.xq.run;
public class PanelTest{
 public static void main(String[] args){
    PanelState p=new PanelState();
    assert p.rotation(270)==1;
    assert p.rotation(90)==-1;
    assert p.rotation(135)==0&&p.rotation(-1)==0;
    p.exit();
    assert p.rotation(90)==0;
    assert p.rotation(358)==2&&p.rotation(90)==-1;
    p.locked=true;
    assert p.rotation(0)==0&&!p.canUnlock(1999)&&p.canUnlock(2000);
    assert !p.primaryAllowed(false,false)&&!p.primaryAllowed(true,true)&&p.primaryAllowed(true,false);
    assert p.rotation(270)==0;
    assert PanelState.mode(null)==0;
    p.locked=false;p.manual=true;
    assert p.rotation(0)==0&&p.rotation(270)==1;
    assert p.primaryAllowed(false,true);
    for(int i=0;i<360;i++){
        int turn=p.rotation(i);
        assert turn==0||turn==1&&Math.abs(i-270)<=25||turn==-1&&Math.abs(i-90)<=25;
    }
    Lesson l=new Lesson(Course.library().get(0),1,true,0);
    assert PanelState.mode(l)==1;
    l.run=new GoalRun(false,30,60);assert PanelState.mode(l)==2;
    l.run=new GoalRun(true,50,60);assert PanelState.mode(l)==3;
    System.out.println("PASS landscape: orientation, lock, four modes");
 }
}
