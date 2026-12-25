package local.xq.run;

/** UI only. No radio, control or session transitions. */
final class PanelState {
    boolean locked,waitForPortrait,manual;
    int rotation(int degrees){
        if(locked||degrees<0)return 0;
        if(degrees<=25||degrees>=335){
            waitForPortrait=false;
            return manual?0:2;
        }
        if(waitForPortrait)return 0;
        if(Math.abs(90-degrees)<=25)return -1;
        if(Math.abs(270-degrees)<=25)return 1;
        return 0;
    }
    void exit(){locked=false;manual=false;waitForPortrait=true;}
    boolean canUnlock(long ms){return locked&&ms>=2000;}
    boolean primaryAllowed(boolean running,boolean paused){return !locked||running&&!paused;}
    static int mode(Lesson l){return l==null?0:l.run==null?1:l.run.distance?3:2;}
}
