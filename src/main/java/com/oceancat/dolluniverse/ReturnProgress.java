package com.oceancat.dolluniverse;

// Count only consecutive stalled travel time. A detour can increase straight-line distance.
final class ReturnProgress {
    static final int STALL=20*16;
    int last=-1,stalled,failed,furthest;
    double best=Double.POSITIVE_INFINITY;
    void reset(){last=-1;stalled=failed=furthest=0;best=Double.POSITIVE_INFINITY;}
    boolean check(int tick,double distance,int index,boolean advancing){
        int delta=tick-last;
        if(last<0 || delta>35 || delta<0){reset();delta=0;}
        last=tick;
        if(distance<best-.25 || advancing && index>furthest){
            best=Math.min(best,distance);stalled=failed=0;
        }else stalled+=delta;
        furthest=Math.max(furthest,index);
        return stalled>=STALL && failed>=3;
    }
}
