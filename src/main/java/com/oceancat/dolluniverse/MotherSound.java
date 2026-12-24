package com.oceancat.dolluniverse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

final class MotherSound extends AbstractTickableSoundInstance {
    private final boolean crying;
    private final boolean thunder;
    boolean thunderCry(){return thunder;}
    private final MamaAnon pet;
    private MotherSound(MamaAnon pet,int id,boolean thunder){
        super(DollUniverse.MAMA_CLIPS.get(id).get(),SoundSource.NEUTRAL,RandomSource.create());
        this.pet=pet;this.thunder=thunder;crying=id==MamaVoice.CRY;
        volume=crying ? .48f : (id<=4 ? .52f : .68f);
        if(id==MamaVoice.GIGGLE || id==MamaVoice.PLAY)volume*=.8f;
        if(id==MamaVoice.BARK)pitch=.98f+random.nextFloat()*.04f;
        position();
    }
    boolean ready(){
        if(pet.isRemoved() || !pet.isAlive() || pet.isSilent())return false;
        position();
        return true;
    }
    private void position(){x=pet.getX();y=pet.getY()+.78;z=pet.getZ();}
    @Override public void tick(){
        if(pet.isRemoved()||!pet.isAlive()||(!crying && pet.sleepingDoll())||pet.isSilent()) stop();
        else position();
    }
    static Runnable replace(MamaAnon pet,int id){
        var manager=Minecraft.getInstance().getSoundManager();
        pet.stopVoice.run();
        if(id==MamaVoice.STOP || pet.isSilent())return ()->{};
        MotherSound sound=new MotherSound(pet,id==MamaVoice.THUNDER_CRY?MamaVoice.CRY:id,id==MamaVoice.THUNDER_CRY);
        if(!SharedVoices.play(pet,sound,id>=0 && id<=4))return ()->{};
        return ()->{sound.stop();manager.stop(sound);};
    }
}
