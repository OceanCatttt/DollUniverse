package com.oceancat.dolluniverse;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;

final class DollFood {
    static boolean safe(ItemStack stack,LivingEntity pet){
        if(stack.isEmpty())return false;
        if(stack.is(DollUniverse.CHIPS.get()))return true;
        if(stack.is(Items.ROTTEN_FLESH) || stack.is(Items.POISONOUS_POTATO) || stack.is(Items.SPIDER_EYE)
            || stack.is(Items.PUFFERFISH) || stack.is(Items.CHICKEN) || stack.is(Items.SUSPICIOUS_STEW)
            || stack.is(Items.CHORUS_FRUIT))return false;
        var food=stack.getFoodProperties(pet);
        return food!=null && food.nutrition()>0 && food.effects().stream()
            .noneMatch(effect->!effect.effect().getEffect().value().isBeneficial());
    }
}
