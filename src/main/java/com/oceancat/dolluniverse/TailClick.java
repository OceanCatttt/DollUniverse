package com.oceancat.dolluniverse;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

@EventBusSubscriber(modid=DollUniverse.MODID,value=Dist.CLIENT)
public final class TailClick {
    private static boolean held;
    @SubscribeEvent public static void release(ClientTickEvent.Post event){
        if(!Minecraft.getInstance().options.keyUse.isDown())held=false;
    }
    @SubscribeEvent public static void click(InputEvent.InteractionKeyMappingTriggered event){
        if(!event.isUseItem() || event.getHand()!=InteractionHand.MAIN_HAND)return;
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(p==null || mc.gameMode==null)return;
        if(held){event.setCanceled(true);event.setSwingHand(false);return;}
        Vec3 eye=p.getEyePosition();
        double limit=p.entityInteractionRange();
        if(mc.hitResult!=null && mc.hitResult.getType()!=HitResult.Type.MISS)
            limit=Math.min(limit,eye.distanceTo(mc.hitResult.getLocation())+.001);
        Vec3 end=eye.add(p.getLookAngle().scale(limit));
        EntityHitResult best=null;
        if(!p.isShiftKeyDown()){
            for(var t:p.level().getEntitiesOfClass(MamaAnon.class,new AABB(eye,end).inflate(.8),
                    t->t.isOwnedBy(p) && t.hasPack())){
                var back=Vec3.directionFromRotation(0,t.yBodyRot).reverse();
                double rear=.255;
                double y=t.sleepingDoll()?.32:t.seated()?.28:.48;
                Vec3 center=t.position().add(back.scale(rear)).add(0,y,0);
                double width=.35;
                var hit=AABB.ofSize(center,width,.255,width).clip(eye,end).orElse(null);
                if(hit==null || eye.distanceTo(hit)>=limit || !Pack.onBack(t,hit.subtract(t.position())))continue;
                limit=eye.distanceTo(hit);
                best=new EntityHitResult(t,hit);
            }
        }
        for(var m:p.level().getEntitiesOfClass(MamaAnon.class,new AABB(eye,end).inflate(.8),m->m.tailInput(p,event.getHand()))){
            var back=Vec3.directionFromRotation(0,m.yBodyRot).reverse();
            for(int i=0;i<3;i++){
                var center=m.position().add(back.scale(.23+i*.14)).add(0,.28-i*.061,0);
                var hit=AABB.ofSize(center,.25+i*.045,.24,.25+i*.045).clip(eye,end).orElse(null);
                if(hit==null || hit.subtract(m.position()).dot(back)<=.13 || eye.distanceTo(hit)>=limit)continue;
                limit=eye.distanceTo(hit);
                best=new EntityHitResult(m,hit);
            }
        }
        if(best!=null && mc.gameMode.interactAt(p,best.getEntity(),best,event.getHand()).consumesAction()){
            held=true;event.setCanceled(true);event.setSwingHand(true);
        }
    }
}
