package com.oceancat.dolluniverse;

final class FamilyRange {
    // Squared distances. Separate rejoin thresholds prevent rapid switching.
    static boolean returning(boolean wasReturning, boolean sitting, double momOwner, double babyOwner){
        int limit=sitting?8:12;
        if(wasReturning)limit-=2;
        return momOwner>limit*limit || babyOwner>(wasReturning?100:196);
    }
}
