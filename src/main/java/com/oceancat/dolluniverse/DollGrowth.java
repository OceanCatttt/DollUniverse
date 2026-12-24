package com.oceancat.dolluniverse;

final class DollGrowth {
    static final int DURATION=2*60*60*20, FEED=10*60*20;
    int remaining=DURATION;
    boolean stopped, drinkingInhibitor;
    boolean tick(){
        if(stopped)return false;
        if(remaining>0)remaining--;
        return remaining==0 && !drinkingInhibitor;
    }
    boolean finishBottle(){
        if(drinkingInhibitor){
            drinkingInhibitor=false;
            stopped=true;
            return true;
        }
        if(!stopped)remaining=Math.max(0,remaining-FEED);
        return false;
    }
}
