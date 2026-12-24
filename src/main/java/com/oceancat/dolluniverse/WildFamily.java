package com.oceancat.dolluniverse;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;

final class WildFamily {
    static void placements(RegisterSpawnPlacementsEvent event){
        event.register(DollUniverse.MAMA.get(), SpawnPlacementTypes.ON_GROUND,
            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            (type,world,reason,pos,rng)->world.getLevel().getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING) && world.canSeeSky(pos) &&
                Animal.checkAnimalSpawnRules(type,world,reason,pos,rng),
            RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(DollUniverse.TENSURA.get(), SpawnPlacementTypes.ON_GROUND,
            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            (type,world,reason,pos,rng)->world.getLevel().getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING) && world.canSeeSky(pos) &&
                Animal.checkAnimalSpawnRules(type,world,reason,pos,rng),
            RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
    static int count(int roll){
        return roll<70?0:roll<95?1:2;
    }
    static void arrive(ServerLevel world,MamaAnon mom,int count,boolean natural){
        if(!mom.isAlive() || mom.isTame() || mom.isPassenger() ||
           (natural && !world.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)))return;
        var rng=mom.getRandom();
        var type=DollUniverse.BABY.get();
        var origin=mom.blockPosition();
        int start=rng.nextInt(49);
        for(int i=0;i<49 && count>0;i++){
            int slot=(start+i*17)%49,dx=slot%7-3,dz=slot/7-3;
            if(dx*dx+dz*dz<2 || dx*dx+dz*dz>10)continue;
            for(int dy:new int[]{0,1,-1}){
                BlockPos pos=origin.offset(dx,dy,dz);
                if(!world.hasChunkAt(pos) || !world.getWorldBorder().isWithinBounds(pos)
                    || !world.canSeeSky(pos) || !world.getFluidState(pos).isEmpty()
                    || !Animal.checkAnimalSpawnRules(type,world,MobSpawnType.NATURAL,pos,rng))continue;
                Vec3 feet=Vec3.atBottomCenterOf(pos);
                var box=type.getDimensions().makeBoundingBox(feet);
                if(!world.noCollision(box) || !world.getEntities(mom,box.inflate(.18),Entity::isAlive).isEmpty())continue;
                BabyAnon baby=type.create(world);
                if(baby==null)return;
                baby.moveTo(feet.x,feet.y,feet.z,rng.nextFloat()*360,0);
                if(!mom.hasLineOfSight(baby) || !baby.checkSpawnObstruction(world))continue;
                baby.bornWith(mom);
                if(world.addFreshEntity(baby))count--;
                break;
            }
        }
    }
}
