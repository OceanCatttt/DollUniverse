package com.oceancat.dolluniverse;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.world.level.pathfinder.PathComputationType;

final class CottonNest extends Block {
    static final DirectionProperty FRONT=BlockStateProperties.HORIZONTAL_FACING;
    static final IntegerProperty EGG=IntegerProperty.create("egg",0,3);
    static final IntegerProperty PART=IntegerProperty.create("part",0,5);
    static final EnumProperty<DyeColor> COLOR=EnumProperty.create("color",DyeColor.class);
    static final VoxelShape PAD=box(0,0,0,16,4,16);
    final boolean tide;
    CottonNest(){this(false);}
    CottonNest(boolean tide){
        super(Properties.of().strength(.8f).sound(SoundType.WOOL).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).noLootTable());
        this.tide=tide;
        registerDefaultState(defaultBlockState().setValue(EGG,0).setValue(COLOR,tide?DyeColor.YELLOW:DyeColor.PINK));
    }
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FRONT,PART,COLOR,EGG);}
    protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){
        return s.getValue(EGG)==0?PAD:Shapes.or(PAD,tide?box(5,4,5,11,9.4,11):box(3,4,3,13,13,13));
    }
    protected VoxelShape getCollisionShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return PAD;}
    int slot(BlockState s){
        int k=s.getValue(PART);
        return tide && k==0?4:tide && k==2?5:k-2;
    }
    static int duration(ServerLevel w){return 4000+w.random.nextInt(4001);}
    static boolean placeBall(ServerLevel w,Homes.Nest n,int i){
        if(i<1 || i>=n.size() || n.taken(i) || n.tide && TensuraFamilies.of(w).room(n)==0)return false;
        BlockPos p=n.pad(i);if(!w.hasChunkAt(p))return false;
        BlockState s=w.getBlockState(p);
        if(!s.is(n.block()) || s.getValue(EGG)!=0 || s.getValue(PART)!=n.part(i)
            || !n.block().root(s,p).equals(n.pos))return false;
        if(!w.setBlock(p,s.setValue(EGG,1),3))return false;
        n.eggs[i]=1;n.remaining[i]=duration(w);Homes.of(w).setDirty();
        w.scheduleTick(p,n.block(),20);
        return true;
    }
    static void hearts(ServerLevel w,BlockPos p,int count){
        w.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART,p.getX()+.5,p.getY()+1,p.getZ()+.5,count,.13,.05,.13,.01);
    }
    protected void tick(BlockState s,ServerLevel w,BlockPos p,net.minecraft.util.RandomSource rng){
        int stage=s.getValue(EGG),i=slot(s);
        if(stage==0 || i<1)return;
        Homes h=Homes.of(w);Homes.Nest n=h.at(w,root(s,p));
        if(n==null || n.eggs[i]!=stage || !n.pad(i).equals(p))return;
        h.setDirty();
        if((n.remaining[i]-=20)<=0){
            if(stage<3){
                n.eggs[i]++;n.remaining[i]=duration(w);
                w.setBlock(p,s.setValue(EGG,stage+1),3);hearts(w,p,2);
            }else{
                TamableAnimal b=tide?DollUniverse.BABY_TENSURA.get().create(w):DollUniverse.BABY.get().create(w);
                if(b!=null && n.ids[i]==null){
                    b.moveTo(p.getX()+.5,p.getY()+.26,p.getZ()+.5,n.front.toYRot(),0);
                    b.setOwnerUUID(n.owner);b.setTame(true,true);b.setPersistenceRequired();
                    if(b instanceof BabyAnon anon)anon.inheritMother(n.ids[0]);
                    if(w.noCollision(b,b.getBoundingBox()) && !w.containsAnyLiquid(b.getBoundingBox()) && w.addFreshEntity(b)){
                        n.eggs[i]=n.remaining[i]=0;
                        if(tide && n.ids[0]!=null)TensuraFamilies.of(w).join(b.getUUID(),n.ids[0]);
                        n.traits.put(b.getUUID(),Homes.traits(b));n.ids[i]=b.getUUID();h.index.put(b.getUUID(),n);n.names.put(b.getUUID(),b.getName().getString());
                        w.setBlock(p,s.setValue(EGG,0),3);hearts(w,p,7);return;
                    }
                }
                n.remaining[i]=100;
            }
        }
        w.scheduleTick(p,this,20);
    }
    @Override public boolean onDestroyedByPlayer(BlockState s,Level l,BlockPos p,Player pl,boolean harvest,net.minecraft.world.level.material.FluidState fluid){
        if(s.getValue(EGG)==0)return super.onDestroyedByPlayer(s,l,p,pl,harvest,fluid);
        if(l instanceof ServerLevel w){
            Homes h=Homes.of(w);Homes.Nest n=h.at(w,root(s,p));int i=slot(s);
            if(n!=null && i>0 && n.eggs[i]!=0 && n.pad(i).equals(p)){
                n.eggs[i]=n.remaining[i]=0;h.setDirty();
                w.setBlock(p,s.setValue(EGG,0),3);
                popResource(w,p,new ItemStack(n.ball()));
            }
        }
        return false;
    }
    protected boolean isPathfindable(BlockState s,PathComputationType t){return t==PathComputationType.LAND;}
    static BlockPos shift(BlockPos root,Direction f,int i,int sign){
        return root.relative(f,i/3*sign).relative(f.getClockWise(),(i%3-1)*sign);
    }
    BlockPos root(BlockState s,BlockPos p){return shift(p,s.getValue(FRONT),s.getValue(PART),-1);}
    public BlockState getStateForPlacement(BlockPlaceContext c){
        Direction f=c.getHorizontalDirection().getOpposite();Level l=c.getLevel();
        for(int i=0;i<6;i++){
            BlockPos q=shift(c.getClickedPos(),f,i,1);
            if(!l.getWorldBorder().isWithinBounds(q)||!l.getBlockState(q).canBeReplaced(c)
                || !l.getFluidState(q).isEmpty() || !l.getBlockState(q.below()).isFaceSturdy(l,q.below(),Direction.UP)
                || !l.isUnobstructed(defaultBlockState(),q,CollisionContext.empty()))return null;
        }
        return defaultBlockState().setValue(FRONT,f).setValue(PART,1);
    }
    public void setPlacedBy(Level l,BlockPos p,BlockState s,LivingEntity e,ItemStack item){
        if(!(l instanceof ServerLevel w))return;
        Direction f=s.getValue(FRONT);
        for(int i=0;i<6;i++)if(i!=1)w.setBlock(shift(p,f,i,1),s.setValue(PART,i),3);
        Homes h=Homes.of(w);Homes.Nest n=new Homes.Nest();
        n.tide=tide;n.pos=p.immutable();n.front=f;n.dim=w.dimension().location().toString();n.num=h.next++;
        n.owner=e==null?new java.util.UUID(0,0):e.getUUID();
        h.beds.put(n.num,n);h.setDirty();
    }
    protected void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moved){
        super.onRemove(s,l,p,next,moved);
        if(next.is(this)||!(l instanceof ServerLevel w))return;
        BlockPos r=root(s,p);Homes h=Homes.of(w);Homes.Nest n=h.at(w,r);
        if(n==null)return;
        for(int i=1;i<n.size();i++)if(n.eggs[i]!=0)popResource(w,n.pad(i),new ItemStack(n.ball()));
        h.destroy(n);
        for(int i=0;i<6;i++){
            BlockPos q=shift(r,n.front,i,1);BlockState part=w.getBlockState(q);
            if(part.is(this)&&root(part,q).equals(r))w.removeBlock(q,false);
        }
    }
    public void playerDestroy(Level l,Player pl,BlockPos p,BlockState s,net.minecraft.world.level.block.entity.BlockEntity be,ItemStack tool){
        super.playerDestroy(l,pl,p,s,be,tool);
        if(!l.isClientSide && !pl.isCreative())popResource(l,p,new ItemStack(this));
    }
    protected ItemInteractionResult useItemOn(ItemStack stack,BlockState s,Level l,BlockPos p,Player pl,InteractionHand hand,BlockHitResult hit){
        if(stack.isEmpty())return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(l instanceof ServerLevel w){
            Homes h=Homes.of(w);Homes.Nest n=h.at(w,root(s,p));
            if(n!=null && n.owner.equals(pl.getUUID())){
                if(tide && stack.is(n.ball())){
                    if(placeBall(w,n,slot(s)))stack.consume(1,pl);
                    else pl.displayClientMessage(Component.literal("请对准空的宝宝窝位，并确认家庭未满"),true);
                }else if(stack.getItem() instanceof DyeItem dye && dye.getDyeColor()!=s.getValue(COLOR)){
                    for(int i=0;i<6;i++){
                        BlockPos q=shift(n.pos,n.front,i,1);BlockState part=w.getBlockState(q);
                        if(part.is(this))w.setBlock(q,part.setValue(COLOR,dye.getDyeColor()),3);
                    }
                    stack.consume(1,pl);
                }else if(stack.is(Items.NAME_TAG)&&stack.has(DataComponents.CUSTOM_NAME)){
                    n.label=stack.getHoverName().getString();h.setDirty();stack.consume(1,pl);
                    pl.displayClientMessage(Component.literal(n.title()),true);
                }else return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
        }else if(!(tide && stack.is(DollUniverse.YELLOW_BALL.get())) && !(stack.getItem() instanceof DyeItem)&&!stack.is(Items.NAME_TAG))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return ItemInteractionResult.SUCCESS;
    }
    protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos p,Player pl,BlockHitResult hit){
        if(l instanceof ServerLevel w){
            Homes.Nest n=Homes.of(w).at(w,root(s,p));
            if(n!=null && n.owner.equals(pl.getUUID()))
                pl.openMenu(new SimpleMenuProvider((id,inv,user)->new NestMenu(id,inv,n),Component.literal(n.title())));
            else pl.displayClientMessage(Component.literal("\u53ea\u6709\u5c0f\u7a9d\u7684\u4e3b\u4eba\u53ef\u4ee5\u7ba1\u7406"),true);
        }
        return InteractionResult.SUCCESS;
    }
}