package com.oceancat.dolluniverse;

import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

final class Pack extends SimpleContainer {
    final ItemStack shell;
    final MamaAnon pet;
    final Ground ground;
    Pack(ItemStack item,MamaAnon pet,Ground ground){
        super(18);
        this.pet=pet;
        this.ground=ground;
        shell=item.copyWithCount(1);
        shell.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY).copyInto(getItems());
    }
    ItemStack packed(){
        ItemStack copy=shell.copy();
        copy.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(getItems()));
        return copy;
    }
    static Pack read(CompoundTag tag,HolderLookup.Provider lookup,MamaAnon pet,Ground ground){
        ItemStack s=ItemStack.parseOptional(lookup,tag.getCompound("DollPack"));
        return s.is(DollUniverse.PACK.get())?new Pack(s,pet,ground):null;
    }
    void savePack(CompoundTag tag,HolderLookup.Provider lookup){
        tag.put("DollPack",packed().save(lookup));
    }
    public void setChanged(){
        super.setChanged();
        if(ground!=null)ground.setChanged();
    }
    public boolean stillValid(Player p){
        if(p.isSpectator() || !p.isAlive())return false;
        if(pet!=null)return pet.isAlive() && !pet.isRemoved() && pet.level()==p.level()
            && pet.isOwnedBy(p) && p.distanceToSqr(pet)<36 && current(pet)==this;
        return ground!=null && ground.pack==this && !ground.isRemoved()
            && p.level()==ground.getLevel() && Container.stillValidBlockEntity(ground,p);
    }
    static Pack current(MamaAnon t){return t.pack;}
    static void attach(MamaAnon t,Pack pack){t.setPack(pack);}
    static void drop(MamaAnon t){
        Pack bag=current(t);
        if(bag==null || t.level().isClientSide)return;
        if(t.spawnAtLocation(bag.packed())!=null)attach(t,null);
    }
    void open(Player p){
        if(stillValid(p))p.openMenu(new SimpleMenuProvider((id,inv,user)->new Menu(id,inv,this),shell.getHoverName()));
    }
    static InteractionResult interact(MamaAnon t,boolean worn,Player p,InteractionHand hand,Vec3 hit){
        if(!t.isOwnedBy(p)||p.isSpectator()||!t.isAlive()||p.isShiftKeyDown())return null;
        ItemStack item=p.getItemInHand(hand);
        if(!worn && item.is(DollUniverse.PACK.get())){
            if(!t.level().isClientSide){
                attach(t,new Pack(item,t,null));
                item.shrink(1);
            }
        }else if(worn && hand==InteractionHand.MAIN_HAND && hit!=null && onBack(t,hit)){
            if(!t.level().isClientSide)current(t).open(p);
        }else return null;
        return InteractionResult.sidedSuccess(t.level().isClientSide);
    }
    static boolean onBack(MamaAnon t,Vec3 hit){
        Vec3 back=Vec3.directionFromRotation(0,t.yBodyRot).reverse();
        double rear=hit.dot(back);
        double y=t.sleepingDoll()?.32:t.seated()?.28:.48;
        return rear>=.12 && rear<.82 && Math.abs(hit.y-y)<.17
            && Math.abs(hit.x*back.z-hit.z*back.x)<.25;
    }

    static final class Ground extends BlockEntity {
        Pack pack;
        Ground(BlockPos pos,BlockState state){super(DollUniverse.PACK_BE.get(),pos,state);}
        protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup){
            super.saveAdditional(tag,lookup);
            if(pack!=null)pack.savePack(tag,lookup);
        }
        protected void loadAdditional(CompoundTag tag,HolderLookup.Provider lookup){
            super.loadAdditional(tag,lookup);
            pack=read(tag,lookup,null,this);
        }
    }
    static final class Stand extends Block implements EntityBlock {
        Stand(){super(Properties.of().strength(.45f).sound(SoundType.WOOL).noOcclusion().pushReaction(PushReaction.BLOCK));}
        public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Ground(pos,state);}
        protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos pos,CollisionContext ctx){
            return box(1,0,3,15,14,13);
        }
        public void setPlacedBy(Level l,BlockPos pos,BlockState state,LivingEntity placer,ItemStack stack){
            if(l.getBlockEntity(pos) instanceof Ground g){
                g.pack=new Pack(stack,null,g);
                g.setChanged();
            }
        }
        protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){
            if(!l.isClientSide && l.getBlockEntity(pos) instanceof Ground g){
                if(g.pack==null)g.pack=new Pack(DollUniverse.PACK.get().getDefaultInstance(),null,g);
                g.pack.open(p);
            }
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        protected java.util.List<ItemStack> getDrops(BlockState state,LootParams.Builder params){
            return new java.util.ArrayList<>(java.util.List.of(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof Ground g
                && g.pack!=null?g.pack.packed():DollUniverse.PACK.get().getDefaultInstance()));
        }
        public BlockState playerWillDestroy(Level l,BlockPos pos,BlockState s,Player p){
            if(!l.isClientSide && p.isCreative() && l.getBlockEntity(pos) instanceof Ground g && g.pack!=null)
                popResource(l,pos,g.pack.packed());
            return super.playerWillDestroy(l,pos,s,p);
        }
    }

    static final class Menu extends AbstractContainerMenu {
        final Pack bag;
        final DataSlot worn=DataSlot.standalone();
        Menu(int id,Inventory inv){this(id,inv,null);}
        Menu(int id,Inventory inv,Pack bag){
            super(DollUniverse.PACK_MENU.get(),id);
            this.bag=bag;
            addDataSlot(worn);
            worn.set(bag!=null && bag.pet!=null?1:0);
            Container c=bag==null?new SimpleContainer(18):bag;
            for(int i=0;i<18;i++)addSlot(new Slot(c,i,8+i%9*18,18+i/9*18){
                public boolean mayPlace(ItemStack s){return s.getItem().canFitInsideContainerItems();}
            });
            for(int i=0;i<27;i++)addSlot(new Slot(inv,i+9,8+i%9*18,67+i/9*18));
            for(int i=0;i<9;i++)addSlot(new Slot(inv,i,8+i*18,125));
        }
        public boolean stillValid(Player p){return bag==null || bag.stillValid(p);}
        public boolean clickMenuButton(Player p,int id){
            if(id!=0 || bag==null || bag.pet==null || !bag.stillValid(p))return false;
            drop(bag.pet);
            p.closeContainer();
            return true;
        }
        public ItemStack quickMoveStack(Player p,int index){
            if(index<0 || index>=slots.size() || !stillValid(p))return ItemStack.EMPTY;
            Slot slot=getSlot(index);
            ItemStack s=slot.getItem(),before=s.copy();
            if(s.isEmpty() || !(index<18?moveItemStackTo(s,18,54,true):moveItemStackTo(s,0,18,false)))return ItemStack.EMPTY;
            if(s.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();
            slot.onTake(p,s);
            return before;
        }
    }
}