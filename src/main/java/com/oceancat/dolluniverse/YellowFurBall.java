package com.oceancat.dolluniverse;

import net.minecraft.core.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.shapes.*;

final class YellowFurBall extends FurBall {
    private static final VoxelShape SHAPE=box(5,0,5,11,5.4,11);
    YellowFurBall(){
        super(DollUniverse.BABY_TENSURA,net.minecraft.world.level.material.MapColor.COLOR_YELLOW);
    }
    // Pre-upgrade decorative balls have no saved scheduled tick.
    @Override protected boolean isRandomlyTicking(BlockState state){return true;}
    @Override protected void randomTick(BlockState s,net.minecraft.server.level.ServerLevel w,BlockPos pos,net.minecraft.util.RandomSource random){
        if(!w.getBlockTicks().hasScheduledTick(pos,this))schedule(w,pos);
    }
    @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){return SHAPE;}
}
