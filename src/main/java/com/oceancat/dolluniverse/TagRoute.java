package com.oceancat.dolluniverse;

// Score a horizontal step against every pursuer, not just their average direction.
final class TagRoute {
    static double clearance(double x,double z,double[] pups){
        double min=Double.POSITIVE_INFINITY;
        for(int i=0;i<pups.length;i+=2){
            double dx=x-pups[i],dz=z-pups[i+1];
            min=Math.min(min,dx*dx+dz*dz);
        }
        return Math.sqrt(min);
    }

    static double score(double x,double z,double dx,double dz,double[] pups,double cx,double cz){
        double len=Math.hypot(dx,dz);
        if(len<.3)return Double.NEGATIVE_INFINITY;
        double now=clearance(x,z,pups);
        double next=clearance(x+dx/len*.65,z+dz/len*.65,pups);
        double end=clearance(x+dx,z+dz,pups);
        // A short sideways step can be the only exit when the pups surround us.
        double approach=Math.max(0,now-next);
        double loss=Math.max(0,now-end);
        double radius=Math.hypot(x+dx-cx,z+dz-cz);
        // Turn gradually toward a tangent before reaching the edge of the play area.
        return 3*(next-now)+Math.min(3,end-now)-1.6*Math.max(0,radius-4.5)
                -12*approach-3*loss;
    }
}
