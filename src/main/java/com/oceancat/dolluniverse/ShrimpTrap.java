package com.oceancat.dolluniverse;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.network.chat.Component;

final class ShrimpTrap extends Block implements SimpleWaterloggedBlock {
    static final BooleanProperty WET=BlockStateProperties.WATERLOGGED, FULL=BooleanProperty.create("full");
    ShrimpTrap(){
        super(Properties.of().strength(.7f).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK));
        registerDefaultState(stateDefinition.any().setValue(WET,false).setValue(FULL,false));
    }
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){builder.add(WET,FULL);}
    public BlockState getStateForPlacement(BlockPlaceContext ctx){
        return ctx.getLevel().getFluidState(ctx.getClickedPos()).isSourceOfType(Fluids.WATER)?defaultBlockState().setValue(WET,true):null;
    }
    protected FluidState getFluidState(BlockState s){return s.getValue(WET)?Fluids.WATER.getSource(false):super.getFluidState(s);}
    protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){return box(1,0,1,15,11,15);}
    protected BlockState updateShape(BlockState s,Direction side,BlockState other,LevelAccessor w,BlockPos p,BlockPos q){
        if(s.getValue(WET))w.scheduleTick(p,Fluids.WATER,Fluids.WATER.getTickDelay(w));
        return super.updateShape(s,side,other,w,p,q);
    }
    private void schedule(Level w,BlockPos pos){w.scheduleTick(pos,this,2400+w.random.nextInt(2401));}
    protected void onPlace(BlockState s,Level w,BlockPos p,BlockState old,boolean moving){
        if(!w.isClientSide && !old.is(this))schedule(w,p);
    }
    protected void tick(BlockState s,ServerLevel w,BlockPos p,RandomSource r){
        if(s.getValue(FULL))return;
        if(s.getValue(WET))w.setBlock(p,s.setValue(FULL,true),3);
        else schedule(w,p);
    }
    protected InteractionResult useWithoutItem(BlockState s,Level w,BlockPos p,Player player,BlockHitResult hit){
        if(!w.isClientSide){
            if(s.getValue(FULL)){
                if(w.setBlock(p,s.setValue(FULL,false),3)){
                    var catchStack=new ItemStack(DollUniverse.SHRIMP.get(),1+w.random.nextInt(3));
                    if(!player.addItem(catchStack))player.drop(catchStack,false);
                    schedule(w,p);
                }
            }else player.displayClientMessage(Component.translatable(s.getValue(WET)?"trap.dolluniverse.wait":"trap.dolluniverse.dry"),true);
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
}
