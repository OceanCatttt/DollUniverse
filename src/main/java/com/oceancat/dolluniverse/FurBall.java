package com.oceancat.dolluniverse;

import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;

class FurBall extends Block {
    static final IntegerProperty STAGE=IntegerProperty.create("stage",0,2);
    private final Supplier<? extends EntityType<? extends Mob>> newborn;
    FurBall(Supplier<? extends EntityType<? extends Mob>> newborn) {
        this(newborn,net.minecraft.world.level.material.MapColor.COLOR_PINK);
    }
    FurBall(Supplier<? extends EntityType<? extends Mob>> newborn,net.minecraft.world.level.material.MapColor color){
        super(Properties.of().strength(.35f).sound(SoundType.WOOL).noOcclusion()
            .pushReaction(PushReaction.BLOCK).mapColor(color));
        this.newborn=newborn;
        registerDefaultState(stateDefinition.any().setValue(STAGE,0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(STAGE);}
    @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
        return box(3,0,3,13,9,13);
    }
    @Override protected boolean canSurvive(BlockState s,LevelReader w,BlockPos p){
        return w.getBlockState(p.below()).isFaceSturdy(w,p.below(),Direction.UP,SupportType.CENTER);
    }
    @Override protected BlockState updateShape(BlockState s,Direction dir,BlockState other,LevelAccessor w,BlockPos p,BlockPos op){
        if(dir==Direction.DOWN && !s.canSurvive(w,p))return Blocks.AIR.defaultBlockState();
        return super.updateShape(s,dir,other,w,p,op);
    }
    // Three saved scheduled ticks, each 4000-8000 ticks. No dependency on randomTickSpeed.
    protected void schedule(Level w,BlockPos p){
        w.scheduleTick(p,this,4000+w.random.nextInt(4001));
    }
    @Override protected void onPlace(BlockState s,Level w,BlockPos p,BlockState old,boolean moving){
        if(!w.isClientSide && !old.is(this))schedule(w,p);
    }
    @Override protected void tick(BlockState s,ServerLevel w,BlockPos p,RandomSource r){
        int stage=s.getValue(STAGE);
        double x=p.getX()+.5,y=p.getY(),z=p.getZ()+.5;
        if(stage<2){
            w.setBlock(p,s.setValue(STAGE,stage+1),3);
            schedule(w,p);
            w.sendParticles(ParticleTypes.HEART,x,y+.82,z,2,.13,.05,.13,.01);
            return;
        }
        Mob baby=newborn.get().create(w);
        if(baby!=null){
            baby.moveTo(x,y+.01,z,r.nextFloat()*360,0);
            baby.setPersistenceRequired();
            if(w.addFreshEntity(baby)){
                w.removeBlock(p,false);
                w.sendParticles(ParticleTypes.HEART,x,y+.72,z,7,.2,.13,.2,.02);
                return;
            }
        }
        w.scheduleTick(p,this,200);
    }
}
