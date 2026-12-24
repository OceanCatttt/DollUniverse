package com.oceancat.dolluniverse;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.TamableAnimal;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid=DollUniverse.MODID)
public final class Thunder {
    static final int RANGE=128;
    @SubscribeEvent public static void tick(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof LightningBolt bolt) || bolt.tickCount!=1
            || !(bolt.level() instanceof ServerLevel world))return;
        var pets=world.getEntitiesOfClass(TamableAnimal.class,bolt.getBoundingBox().inflate(RANGE),
            pet->(pet instanceof MamaAnon || pet instanceof BabyAnon) && pet.isAlive() && !pet.isNoAi()
                && pet.distanceToSqr(bolt)<=RANGE*RANGE);
        for(var pet:pets)if(pet instanceof MamaAnon mama)mama.thunder();
        for(var pet:pets)if(pet instanceof BabyAnon baby)baby.thunder();
    }
}
