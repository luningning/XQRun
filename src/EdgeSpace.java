package local.xq.run;

/** Pixel insets overlap. Never add a cutout twice when a bar already covers it. */
final class EdgeSpace {
    final int left,top,right,bottom,localLeft,localRight;
    EdgeSpace(int l,int t,int r,int b,int cl,int ct,int cr,int cb,int keyboard,boolean extend){
        left=extend?l:Math.max(l,cl);
        right=extend?r:Math.max(r,cr);
        top=Math.max(t,ct);
        bottom=Math.max(Math.max(b,cb),keyboard);
        localLeft=Math.max(0,cl-left);
        localRight=Math.max(0,cr-right);
    }
}
