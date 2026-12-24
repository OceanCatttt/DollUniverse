package com.oceancat.dolluniverse;

import java.util.WeakHashMap;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.world.entity.Entity;

@net.neoforged.fml.common.EventBusSubscriber(modid=DollUniverse.MODID,value=net.neoforged.api.distmarker.Dist.CLIENT)
public final class SharedVoices {
    private static final WeakHashMap<AbstractTickableSoundInstance,Integer> live=new WeakHashMap<>();
    private static WeakReference<Object> world=new WeakReference<>(null);
    private static VoiceGate mothers=new VoiceGate(), babies=new VoiceGate(), tensuras=new VoiceGate(300);

    private static final ThunderQueue<MotherSound> cries=new ThunderQueue<>();

    @net.neoforged.bus.api.SubscribeEvent
    public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        if(world.get()!=mc.level){cries.clear();return;}
        if(mc.level==null || mc.isPaused())return;
        var sound=cries.poll(mc.level.getGameTime(),s->!s.isStopped() && s.ready());
        if(sound!=null){
            mc.getSoundManager().play(sound);
            live.put(sound,1);
        }
    }
    static void reset(){
        var manager=Minecraft.getInstance().getSoundManager();
        live.keySet().forEach(manager::stop);
        live.clear();
        cries.clear();
        mothers=new VoiceGate();
        babies=new VoiceGate();tensuras=new VoiceGate(300);
    }

    static boolean play(Entity pet, AbstractTickableSoundInstance sound, boolean ambient){
        return play(pet,sound,ambient,false);
    }
    static boolean play(Entity pet, AbstractTickableSoundInstance sound, boolean ambient,boolean replacing){
        var mc=Minecraft.getInstance();
        var manager=mc.getSoundManager();
        if(world.get()!=pet.level()){
            reset();
            world=new WeakReference<>(pet.level());
        }
        int kind=pet instanceof MamaAnon?1:pet instanceof Tensura?2:0;
        live.keySet().removeIf(s->s.isStopped() || !manager.isActive(s));
        if(VoiceConfig.enabled() && sound instanceof MotherSound mom && mom.thunderCry()){
            var camera=mc.getCameraEntity();
            if(camera!=null && pet.distanceToSqr(camera)>256)return false;
            cries.add(mom);
            return true;
        }
        if(VoiceConfig.enabled()){
            var camera=mc.getCameraEntity();
            if(camera!=null && pet.distanceToSqr(camera)>256)return false;
            var gate=kind==1?mothers:kind==2?tensuras:babies;
            if(!replacing && !gate.allow(pet.level().getGameTime(),ambient,live.containsValue(kind)))return false;
        }
        manager.play(sound);
        live.put(sound,kind);
        return true;
    }
}
