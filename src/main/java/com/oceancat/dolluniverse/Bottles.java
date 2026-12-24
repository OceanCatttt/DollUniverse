package com.oceancat.dolluniverse;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.EffectCures;

final class Bottles {
    static final int CAPACITY=3;
    static final class Empty extends Item {
        Empty(){super(new Properties().stacksTo(16));}
        @Override public InteractionResult interactLivingEntity(ItemStack stack,Player player,LivingEntity target,InteractionHand hand){
            if(!(target instanceof Cow cow) || cow.isBaby() || !cow.isAlive())return InteractionResult.PASS;
            if(!cow.level().isClientSide){
                cow.playSound(SoundEvents.COW_MILK,1f,1f);
                player.setItemInHand(hand,ItemUtils.createFilledResult(stack,player,new ItemStack(DollUniverse.MILK.get())));
            }
            return InteractionResult.sidedSuccess(cow.level().isClientSide);
        }
    }
    static final class Full extends MilkBucketItem {
        Full(){super(new Properties().stacksTo(16));}
        @Override public ItemStack finishUsingItem(ItemStack stack,Level world,LivingEntity user){
            if(user instanceof ServerPlayer player){
                CriteriaTriggers.CONSUME_ITEM.trigger(player,stack);
                player.awardStat(Stats.ITEM_USED.get(this));
            }
            if(!world.isClientSide)user.removeEffectsCuredBy(EffectCures.MILK);
            if(user instanceof Player player){
                if(player.getAbilities().instabuild)return stack;
                return ItemUtils.createFilledResult(stack,player,new ItemStack(DollUniverse.EMPTY.get()),false);
            }
            stack.consume(1,user);
            return stack;
        }
    }
}
