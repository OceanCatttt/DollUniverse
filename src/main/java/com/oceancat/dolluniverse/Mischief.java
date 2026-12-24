package com.oceancat.dolluniverse;

import java.util.Set;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.EventHooks;

final class Mischief {
    static GameRules.Key<GameRules.BooleanValue> building;
    static void register(){
        building=GameRules.register("dollBreakBuildingBlocks",GameRules.Category.MOBS,GameRules.BooleanValue.create(false));
    }
    static final String NEW="DollThrownToy",USED="DollToyPlayed";
    static final Set<Block> SMALL=Set.of(Blocks.SHORT_GRASS,Blocks.FERN,Blocks.DANDELION,Blocks.POPPY,
        Blocks.BLUE_ORCHID,Blocks.ALLIUM,Blocks.AZURE_BLUET,Blocks.RED_TULIP,Blocks.ORANGE_TULIP,
        Blocks.WHITE_TULIP,Blocks.PINK_TULIP,Blocks.OXEYE_DAISY,Blocks.CORNFLOWER,Blocks.LILY_OF_THE_VALLEY,
        Blocks.RED_MUSHROOM,Blocks.BROWN_MUSHROOM,Blocks.SNOW);
    static final Set<Block> MATERIAL=Set.of(Blocks.OAK_PLANKS,Blocks.SPRUCE_PLANKS,Blocks.BIRCH_PLANKS,
        Blocks.JUNGLE_PLANKS,Blocks.ACACIA_PLANKS,Blocks.DARK_OAK_PLANKS,Blocks.CHERRY_PLANKS,
        Blocks.MANGROVE_PLANKS,Blocks.BAMBOO_PLANKS,Blocks.WARPED_PLANKS,Blocks.CRIMSON_PLANKS,
        Blocks.COBBLESTONE,Blocks.MOSSY_COBBLESTONE,Blocks.BRICKS,Blocks.STONE_BRICKS,
        Blocks.CRACKED_STONE_BRICKS,Blocks.MOSSY_STONE_BRICKS,Blocks.CHISELED_STONE_BRICKS,
        Blocks.SMOOTH_STONE,Blocks.DEEPSLATE_BRICKS,Blocks.DEEPSLATE_TILES,Blocks.POLISHED_DEEPSLATE,
        Blocks.NETHER_BRICKS,Blocks.RED_NETHER_BRICKS,Blocks.QUARTZ_BLOCK,Blocks.GLASS,
        Blocks.WHITE_WOOL,Blocks.PINK_WOOL,Blocks.WHITE_CONCRETE,Blocks.PINK_CONCRETE);
    static boolean enabled(MamaAnon m){
        return m.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) && EventHooks.canEntityGrief(m.level(),m);
    }
    static boolean allowed(MamaAnon m,BlockPos p,BlockState s){
        if(s.getBlock() instanceof CottonNest)return false;
        Level w=m.level();
        if(s.hasBlockEntity() || !s.getFluidState().isEmpty() || s.getBlock().asItem()==Items.AIR)return false;
        boolean material=MATERIAL.contains(s.getBlock());
        if(material){
            if(!w.getGameRules().getBoolean(building) || p.getY()<m.getBlockY())return false;
        }else if(!SMALL.contains(s.getBlock()) || s.is(Blocks.SNOW) && s.getValue(SnowLayerBlock.LAYERS)!=1)return false;
        if(!w.getWorldBorder().isWithinBounds(p) || !s.canEntityDestroy(w,p,m))return false;
        for(Direction dir:Direction.values()){
            var q=p.relative(dir);
            if(!w.hasChunkAt(q))return false;
            var n=w.getBlockState(q);
            if(n.isAir())continue;
            if(!n.getFluidState().isEmpty() || n.hasBlockEntity() || n.isSignalSource())return false;
            if(material && (n.getBlock() instanceof FallingBlock || !n.isCollisionShapeFullBlock(w,q)))return false;
            if(dir==Direction.UP && !material)return false;
        }
        return true;
    }
    static boolean visible(MamaAnon m,BlockPos p){
        return visibleFrom(m,p,m.getEyePosition());
    }
    static boolean visibleFrom(MamaAnon m,BlockPos p,Vec3 eye){
        var hit=m.level().clip(new ClipContext(eye,Vec3.atCenterOf(p),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,m));
        return hit.getType()==HitResult.Type.MISS || hit.getBlockPos().equals(p);
    }
}
