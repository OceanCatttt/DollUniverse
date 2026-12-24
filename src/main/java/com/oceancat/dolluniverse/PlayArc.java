package com.oceancat.dolluniverse;

// Ten ticks to mount, twelve elastic hops and ten ticks to dismount.
final class PlayArc {
    static final int OFF=154, END=174;
    // Contacts at 24,34,...,144. Squash at impact, overshoot on release.
    static float compression(double age){
        if(age<22 || age>=152)return 0;
        double t=(age-22)%10;
        if(t<2)return (float)(.08*(1-Math.cos(Math.PI*t/2)));
        if(t<5)return (float)(.08*(1+Math.cos(Math.PI*(t-2)/3)));
        double rebound=Math.sin(Math.PI*(t-5)/5);
        return (float)(-.045*rebound*rebound);
    }
    static double blend(double age){
        return Math.max(0,Math.min(1,Math.min(age-14,OFF-age)/10));
    }
    static double lift(double age){
        if(age<=14 || age>=OFF)return 0;
        double phase=(age-14)%10/10;
        return (age<24 || age>=OFF-10?.37:.48)*4*phase*(1-phase);
    }
}
