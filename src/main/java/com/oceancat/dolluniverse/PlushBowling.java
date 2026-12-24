package com.oceancat.dolluniverse;

import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

@EventBusSubscriber(modid = DollUniverse.MODID)
public final class PlushBowling {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void attack(AttackEntityEvent event) {
        var player = event.getEntity();
        if (!(event.getTarget() instanceof Tensura doll) || !player.isShiftKeyDown() || player.isSpectator()) return;
        // A blocked launch must never fall through to sword damage or sweeping.
        event.setCanceled(true);
        if (!player.level().isClientSide && (!doll.isTame() || doll.isOwnedBy(player))) {
            doll.launch(player);
        }
    }
}
