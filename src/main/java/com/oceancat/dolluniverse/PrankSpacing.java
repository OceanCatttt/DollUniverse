package com.oceancat.dolluniverse;

final class PrankSpacing {
    static boolean moved(double x,double z,double nx,double nz){
        return (nx-x)*(nx-x)+(nz-z)*(nz-z)>=4;
    }
    static boolean fresh(int x,int z,int nx,int nz){
        return (nx-x)*(nx-x)+(nz-z)*(nz-z)>=9;
    }
}
