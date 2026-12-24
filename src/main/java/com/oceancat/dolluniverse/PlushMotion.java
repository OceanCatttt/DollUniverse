package com.oceancat.dolluniverse;

final class PlushMotion {
    // Horizontal center spacing in blocks, measured along Mama's facing.
    static final double HUG_GAP=.63, PRESS_GAP=.68, PILLOW_GAP=.68;
    static float pillowYaw(float motherYaw){return motherYaw-90f;}
    static final int HUG=100, INTRO=32;
    static float smooth(float v){
        v=Math.max(0,Math.min(1,v));
        return v*v*(3-2*v);
    }
    static float lift(float age){return smooth(Math.min(age,HUG-age)/18);}
    // First a tentative press, then eight quicker repeats during the play clip.
    static float phase(float age){return age<INTRO?age/INTRO:(age-INTRO)/20%1;}
    static float press(float age){
        float p=phase(age);
        return smooth(p/.33f)*smooth((.47f-p)/.14f);
    }
    static float jump(float age){
        float p=(phase(age)-.42f)/.54f;
        return p<=0 || p>=1?0:4*p*(1-p);
    }
}
