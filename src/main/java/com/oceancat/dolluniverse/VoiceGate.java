package com.oceancat.dolluniverse;

final class VoiceGate {
    private final int cooldown;
    VoiceGate(){this(900);}
    VoiceGate(int cooldown){this.cooldown=cooldown;}
    private long idleAt=Long.MIN_VALUE, lastStart=Long.MIN_VALUE;
    // Retrigger the motion on every pat, but require silence between voice bursts.
    boolean firstPat(long now){
        boolean first=now>=idleAt;
        idleAt=now+cooldown;
        return first;
    }
    boolean allow(long now, boolean ambient, boolean busy){
        if(busy || now==lastStart || (ambient && now<idleAt))return false;
        lastStart=now;
        if(ambient)idleAt=now+cooldown;
        return true;
    }
}
