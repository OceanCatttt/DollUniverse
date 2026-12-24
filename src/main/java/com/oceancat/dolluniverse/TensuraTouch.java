package com.oceancat.dolluniverse;

final class TensuraTouch {
    enum Part {HEAD, BELLY, SIT, SIDE}
    static Part part(double x,double y,double z,float yaw,boolean seated){
        return part(x,y,z,yaw,seated,false);
    }
    static Part part(double x,double y,double z,float yaw,boolean seated,boolean repeat){
        double r=Math.toRadians(yaw);
        double forward=z*Math.cos(r)-x*Math.sin(r);
        if(y<(seated?.10:.16) || forward<-.08)return Part.SIT;
        // The ray hits the front of the bounding box above the visible belly.
        double chin=seated?.395:.49;
        if(repeat && forward>.08)chin+=.05;
        if(y>=chin)return Part.HEAD;
        return forward>.08?Part.BELLY:Part.SIDE;
    }
    private int touches,first,last=-10;
    int touch(int now){
        if(now-last<5)return 0;
        if(touches==0 || now-first>120){first=now;touches=0;}
        last=now;
        if(++touches<3)return 1;
        touches=0;return 2;
    }
    boolean repeating(int now){return touches>0 && now-first<=120;}
    static float pulse(float age){
        if(age<0 || age>=10)return 0;
        return (float)(.088*Math.sin(Math.PI*age/5)*Math.exp(-.14*age));
    }
    void reset(){touches=0;last=-10;}
}
