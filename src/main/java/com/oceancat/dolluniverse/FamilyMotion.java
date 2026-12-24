package com.oceancat.dolluniverse;

final class FamilyMotion {
    static final int CAPACITY=3, SPIN_END=67, REST_END=112, STRETCH_END=64;
    static double smooth(double value){
        double t=Math.clamp(value,0,1);
        return t*t*(3-2*t);
    }
    static double turns(double age){
        double t=Math.clamp((age-7)/60,0,1);
        return 3*(t-Math.sin(2*Math.PI*t)*.55/(2*Math.PI));
    }
    static double chase(double age){
        return smooth(age/10)*smooth((SPIN_END-age)/10);
    }
    static double pant(double age){
        return smooth((age-SPIN_END)/5)*smooth((REST_END-age)/12);
    }
    // Measure travel on the server, including player movement received via packets.
    static final class SafeStop {
        private int still;
        private double mx,my,mz,px,py,pz;
        void reset(){still=0;}
        boolean ready(int quiet,double x,double y,double z,double u,double v,double w){
            if(quiet<=1 || square(x-mx)+square(y-my)+square(z-mz)>.000225
                    || square(u-px)+square(v-py)+square(w-pz)>.000225){
                still=0;
                mx=x;my=y;mz=z;px=u;py=v;pz=w;
            }else if(still<30)still++;
            return quiet>=200 && still>=30;
        }
        private static double square(double x){return x*x;}
    }
    static boolean release(boolean armed,boolean danger,boolean returning,boolean arrived,int quiet){
        return armed || !danger && quiet>=30 && (!returning || arrived || quiet>=160);
    }
}