package com.oceancat.dolluniverse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

final class PetVoice extends AbstractTickableSoundInstance {
    private final boolean crying;
    private final BabyAnon pet;
    private PetVoice(BabyAnon pet,int id){
        super(DollUniverse.CLIPS.get(id).get(),SoundSource.NEUTRAL,RandomSource.create());
        this.pet=pet;crying=id==VoiceBrain.CRY;
        volume=switch(id){case VoiceBrain.ASK -> .44f;case VoiceBrain.CRY -> .78f;case VoiceBrain.PLAY -> .55f;default -> .68f;};
        if(id==VoiceBrain.CRY) pitch=VoiceBrain.pitch(pet.cryTone);
        if(id==VoiceBrain.ASK) pitch=.97f+random.nextFloat()*.06f;
        position();
    }
    private void position(){x=pet.getX();y=pet.getY()+.32;z=pet.getZ();}
    @Override public void tick(){
        if(pet.isRemoved()||!pet.isAlive()||(!crying && pet.napping())||pet.isSilent()) stop();
        else position();
    }
    static Runnable replace(BabyAnon pet,int id){
        var manager=Minecraft.getInstance().getSoundManager();
        pet.stopVoice.run();
        if(id==VoiceBrain.STOP || pet.isSilent())return ()->{};
        PetVoice sound=new PetVoice(pet,id);
        if(!SharedVoices.play(pet,sound,id<=2 || id==VoiceBrain.SAD))return ()->{};
        return ()->{sound.stop();manager.stop(sound);};
    }
}
