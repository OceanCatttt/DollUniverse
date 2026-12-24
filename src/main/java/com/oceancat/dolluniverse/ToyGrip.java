package com.oceancat.dolluniverse;

import net.minecraft.client.renderer.texture.SpriteContents;
import java.util.Map;
import java.util.WeakHashMap;

// Coordinates are normalized around the icon center, positive Y up.
record ToyGrip(boolean longShape, float angle, float x, float y) {
    static final ToyGrip CENTER = new ToyGrip(false,0,0,0);
    private static final Map<SpriteContents,ToyGrip> cache = new WeakHashMap<>();
    static ToyGrip forSprite(SpriteContents sprite) {
        return cache.computeIfAbsent(sprite, s -> {
            int w=s.width(),h=s.height();
            int step=Math.max(1,Math.max(w,h)/96);
            double[] xs=new double[((w+step-1)/step)*((h+step-1)/step)],ys=new double[xs.length];
            int count=0;
            for(int j=0;j<h;j+=step) for(int i=0;i<w;i+=step) {
                if(s.isTransparent(0,i,j)) continue;
                xs[count]=(i+.5)/w-.5;
                ys[count++]=.5-(j+.5)/h;
            }
            return measure(xs,ys,count);
        });
    }
    static ToyGrip measure(double[] xs,double[] ys,int n) {
        if(n<4) return CENTER;
        double x=0,y=0,xx=0,xy=0,yy=0;
        for(int i=0;i<n;i++){x+=xs[i];y+=ys[i];}
        x/=n;y/=n;
        for(int i=0;i<n;i++){
            double a=xs[i]-x,b=ys[i]-y;
            xx+=a*a;xy+=a*b;yy+=b*b;
        }
        double spread=Math.hypot(xx-yy,2*xy);
        if(spread<.48*(xx+yy)) return CENTER;
        double angle=.5*Math.atan2(2*xy,xx-yy);
        double u=Math.cos(angle),v=Math.sin(angle),low=2,high=-2;
        for(int i=0;i<n;i++){
            double t=xs[i]*u+ys[i]*v;
            low=Math.min(low,t); high=Math.max(high,t);
        }
        double len=high-low;
        if(len<.43) return CENTER;
        int left=0,right=0;
        for(int i=0;i<n;i++){
            double t=xs[i]*u+ys[i]*v;
            if(t<low+.24*len)left++;
            if(t>high-.24*len)right++;
        }
        // Prefer a handle at the bottom for symmetric sticks and pointed blades.
        boolean flip=Math.abs(v)>.28 ? v<0 : false;
        if(left>right*2.2) flip=true;
        if(right>left*2.2) flip=false;
        double anchor=flip ? high-len*.22 : low+len*.22;
        double ax=0,ay=0;int count=0;
        for(int i=0;i<n;i++){
            if(Math.abs(xs[i]*u+ys[i]*v-anchor)<.085*len){
                ax+=xs[i];ay+=ys[i];count++;
            }
        }
        if(count==0)return CENTER;
        return new ToyGrip(true,(float)(angle+(flip?Math.PI:0)),(float)(ax/count),(float)(ay/count));
    }
}
