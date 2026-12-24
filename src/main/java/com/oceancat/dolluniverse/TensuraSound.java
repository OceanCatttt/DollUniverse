package com.oceancat.dolluniverse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

final class TensuraSound extends AbstractTickableSoundInstance {
    private final Tensura doll;
    private final boolean death;
    private TensuraSound(Tensura t,ResourceLocation key){
        super(SoundEvent.createVariableRangeEvent(key),SoundSource.NEUTRAL,RandomSource.create());
        death=key.getPath().equals("tensura_death");doll=t;volume=.496f;position();
    }
    private void position(){x=doll.getX();y=doll.getY()+.36;z=doll.getZ();}
    @Override public void tick(){
        if(death)return;
        if(doll.isRemoved() || !doll.isAlive() || doll.isSilent())stop();
        else position();
    }
    static void replace(Tensura t,String cue){
        if(t.isSilent() || cue.isEmpty())return;
        var manager=Minecraft.getInstance().getSoundManager();
        boolean replacing=t.voiceBusy.getAsBoolean();
        if(replacing && !TensuraPriority.interrupt(t.activeVoice,cue))return;
        var key=ResourceLocation.fromNamespaceAndPath(DollUniverse.MODID,"tensura_"+cue);
        var event=manager.getSoundEvent(key);
        if(event==null || event.getWeight()==0)return;
        var clip=new TensuraSound(t,key);
        t.stopVoice.run();
        if(!SharedVoices.play(t,clip,cue.equals("idle"),replacing || cue.equals("wild_cry")))return;
        t.wildCryPending=cue.equals("wild_hit");
        if(t.wildCryPending)t.wildReaction=true;
        t.activeVoice=cue;
        int started=t.tickCount;
        t.voiceBusy=()->!clip.isStopped() && (t.tickCount-started<3 || manager.isActive(clip));
        t.stopVoice=()->{clip.stop();manager.stop(clip);};
    }
}
