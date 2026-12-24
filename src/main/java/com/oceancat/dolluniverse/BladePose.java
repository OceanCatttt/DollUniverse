package com.oceancat.dolluniverse;

// All angles in radians. The hand and weapon use the same client clock.
final class BladePose {
    private static float ease(float t){
        float x=Math.clamp(t,0f,1f);
        return x*x*(3-2*x);
    }
    static float raise(float t){return ease(t/3f)-ease((t-3)/3f);}
    static float cut(float t){return ease((t-3)/3f)-ease((t-7)/5f);}
    static float arm(float t){return .66f+1.30f*raise(t)+.07f*cut(t);}
    static float wrist(float t){return .09f-.23f*raise(t)-1.15f*cut(t);}
    static float across(float t){return -.04f-.22f*raise(t)+.53f*cut(t);}
}
