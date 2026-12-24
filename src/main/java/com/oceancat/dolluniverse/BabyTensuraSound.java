package com.oceancat.dolluniverse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

// Keep personal cooldowns when sharing is disabled.
final class BabyTensuraSound extends AbstractTickableSoundInstance {
    private static final String[] NAMES={"idle","eat","cry"};
    private static java.lang.ref.WeakReference<Object> world=new java.lang.ref.WeakReference<>(null);
    private static final class Channel {
        java.lang.ref.WeakReference<BabyTensuraSound> current=new java.lang.ref.WeakReference<>(null);
        long nextIdle,nextEat,nextCry;
        void clear(){
            var clip=current.get();
            if(clip!=null)clip.stop();
            current.clear();
            nextIdle=nextEat=nextCry=0;
        }
    }
    private static final Channel group=new Channel();
    private static final java.util.WeakHashMap<BabyTensura,Channel> individual=new java.util.WeakHashMap<>();
    static void reset(){
        group.clear();
        individual.values().forEach(Channel::clear);
        individual.clear();
    }
    private final BabyTensura baby;
    private final int priority;
    private final long start;
    private BabyTensuraSound(BabyTensura b,int code,ResourceLocation key,long now){
        super(SoundEvent.createVariableRangeEvent(key),SoundSource.NEUTRAL,RandomSource.create());
        baby=b;priority=code;start=now;volume=.44f;position();
    }
    private void position(){x=baby.getX();y=baby.getY()+.14;z=baby.getZ();}
    @Override public void tick(){
        if(!baby.isAlive() || baby.isSilent() || baby.isRemoved())stop();
        else position();
    }
    static void cue(BabyTensura b,int code){
        var mc=Minecraft.getInstance();
        var camera=mc.getCameraEntity();
        if(camera==null || b.isSilent() || b.distanceToSqr(camera)>256)return;
        if(world.get()!=b.level()){
            world=new java.lang.ref.WeakReference<>(b.level());
            reset();
        }
        Channel channel=VoiceConfig.enabled()?group:individual.computeIfAbsent(b,key->new Channel());
        long now=b.level().getGameTime();
        if(now<(code==72?channel.nextIdle:code==73?channel.nextEat:channel.nextCry))return;
        var manager=mc.getSoundManager();
        var old=channel.current.get();
        boolean busy=old!=null && !old.isStopped() && (now-old.start<3 || manager.isActive(old));
        if(busy && (code!=74 || old.priority==74))return;
        var key=ResourceLocation.fromNamespaceAndPath(DollUniverse.MODID,"baby_tensura_"+NAMES[code-72]);
        var event=manager.getSoundEvent(key);
        if(event==null || event.getWeight()==0)return;
        if(busy){old.stop();manager.stop(old);}
        var clip=new BabyTensuraSound(b,code,key,now);
        channel.current=new java.lang.ref.WeakReference<>(clip);
        manager.play(clip);
        channel.nextIdle=Math.max(channel.nextIdle,now+(code==72?600:200));
        if(code==73)channel.nextEat=now+40;
        if(code==74)channel.nextCry=now+160;
    }
}
