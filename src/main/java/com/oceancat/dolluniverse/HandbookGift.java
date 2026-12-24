package com.oceancat.dolluniverse;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = DollUniverse.MODID)
public final class HandbookGift {
    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event){
        if(event.getEntity() instanceof ServerPlayer player) giveOnce(player);
    }

    static void giveOnce(ServerPlayer player){
        var data=player.getPersistentData();
        var saved=data.getCompound(Player.PERSISTED_NBT_TAG);
        String flag="dolluniverse:received_handbook";
        if(saved.getBoolean(flag) || player.isSpectator())return;
        var book=DollUniverse.HANDBOOK.get().getDefaultInstance();
        if(!player.getInventory().contains(book) && !player.getInventory().add(book)){
            var drop=player.drop(book,false);
            if(drop==null)return;
            drop.setTarget(player.getUUID());
        }
        saved.putBoolean(flag,true);
        data.put(Player.PERSISTED_NBT_TAG,saved);
    }
}
