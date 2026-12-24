package com.oceancat.dolluniverse;

// Both games use the same world-time deadlines, even across chunk reloads.
final class PlayCooldown {
    static final int RANGE_BLOCKS=16, RANGE_SQ=RANGE_BLOCKS*RANGE_BLOCKS, APPROACH=220;
    static final int MIN=180*20, RANGE=120*20, NEARBY=90*20;
    private long until, quietUntil;
    void rest(long now,int extra){
        until=now+MIN+extra;
        quietUntil=now+NEARBY;
    }
    void pauseNearby(long now){until=Math.max(until,now+NEARBY);}
    boolean ready(long now){return now>=until;}
    boolean recent(long now){return now<quietUntil;}
    void save(net.minecraft.nbt.CompoundTag tag){
        tag.putLong("PlushPlayUntil",until);
        tag.putLong("PlushQuietUntil",quietUntil);
    }
    void load(net.minecraft.nbt.CompoundTag tag){
        until=tag.getLong("PlushPlayUntil");
        quietUntil=tag.getLong("PlushQuietUntil");
    }
}
