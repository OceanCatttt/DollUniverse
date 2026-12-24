package com.oceancat.dolluniverse;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;

final class NestMenu extends AbstractContainerMenu {
    static Entity highlight;
    final Player viewer;
    final Homes.Nest nest;
    final SimpleContainer rows=new SimpleContainer(11);
    final UUID[] keys=new UUID[10];
    int page;
    NestMenu(int id,Inventory inv){this(id,inv,null);}
    NestMenu(int id,Inventory inv,Homes.Nest n){
        super(DollUniverse.MENU.get(),id);nest=n;viewer=inv.player;
        for(int i=0;i<11;i++)addSlot(new Slot(rows,i,-1000,-1000){
            public boolean mayPickup(Player p){return false;}
            public boolean mayPlace(ItemStack s){return false;}
        });
        if(n!=null)refresh(inv.player);
    }
    public ItemStack quickMoveStack(Player p,int i){return ItemStack.EMPTY;}
    public void clicked(int s,int b,ClickType c,Player p){}
    public boolean stillValid(Player p){
        return nest==null || p.level() instanceof ServerLevel w && nest.here(p) && nest.owner.equals(p.getUUID())
            && nest.pos.distToCenterSqr(p.position())<=64 && Homes.of(w).beds.get(nest.num)==nest;
    }
    boolean eligible(TamableAnimal a,Player p){
        return (nest.tide?Homes.yellow(a):a instanceof MamaAnon || a instanceof BabyAnon) && a.isAlive() && a.isOwnedBy(p)
            && nest.pos.distToCenterSqr(a.position())<=1024;
    }
    void refresh(Player p){
        ServerLevel w=(ServerLevel)p.level();Homes h=Homes.of(w);
        List<TamableAnimal> list=w.getEntitiesOfClass(TamableAnimal.class,new net.minecraft.world.phys.AABB(nest.pos).inflate(32),
            a->eligible(a,p)&&h.index.get(a.getUUID())!=nest);
        list.sort(Comparator.comparing(Entity::getUUID));
        int count=nest.tide?3:4;
        int last=Math.max(0,(list.size()-1)/count);page=Math.clamp(page,0,last);
        ItemStack info=new ItemStack(nest.tide?DollUniverse.TIDE_ITEM.get():Items.PAPER);
        info.set(DataComponents.CUSTOM_NAME,Component.literal((page+1)+" / "+(last+1)));rows.setItem(10,info);
        for(int i=0;i<10;i++){
            if(i>=nest.size() && i<6 || i>=6+count){keys[i]=null;rows.setItem(i,ItemStack.EMPTY);continue;}
            int k=page*count+i-6;
            UUID id=keys[i]=i<6?nest.ids[i]:k<list.size()?list.get(k).getUUID():null;
            if(i<6 && nest.eggs[i]>0){
                ItemStack ball=new ItemStack(nest.ball());
                CompoundTag meta=new CompoundTag();meta.putInt("entity",-1);meta.putBoolean("egg",true);
                meta.putString("status",nest.tide?"孵化中":switch(nest.eggs[i]){
                    case 1->"\u5b75\u5316\u4e2d";case 2->"\u957f\u51fa\u8033\u6735";default->"\u957f\u51fa\u5c3e\u5df4";
                });
                ball.set(DataComponents.CUSTOM_DATA,CustomData.of(meta));rows.setItem(i,ball);continue;
            }
            if(id==null){rows.setItem(i,ItemStack.EMPTY);continue;}
            Homes.Nest home=h.index.get(id);
            TamableAnimal a=w.getEntity(id) instanceof TamableAnimal pet?pet:null;
            boolean adult=i<6?i==0:Homes.adult(a);
            ItemStack icon=new ItemStack(nest.tide?(adult?DollUniverse.TENSURA_EGG.get():DollUniverse.LITTLE_EGG.get()):adult?DollUniverse.MAMA_EGG.get():DollUniverse.BABY_EGG.get());
            CompoundTag t=new CompoundTag();
            t.putInt("entity",a==null?-1:a.getId());t.putBoolean("bound",home!=null);
            t.putBoolean("follow",home!=null && home.follow.contains(id));
            t.putBoolean("full",adult?nest.ids[0]!=null:
                nest.vacancy()<0);
            if(!adult)t.putInt("traits",a!=null?Homes.traits(a):nest.traits.getOrDefault(id,0));
            String name=a==null?nest.names.getOrDefault(id,"\u2026"):a.getName().getString();
            if(i<6 && !name.equals(nest.names.get(id))){nest.names.put(id,name);h.setDirty();}
            String status=i>=6?(home==null?"\u672a\u7ed1\u5b9a":home.title())+" \u00b7 "+(int)Math.sqrt(nest.pos.distToCenterSqr(a.position()))+"\u683c":
                (t.getBoolean("follow")?"\u8ddf\u968f":"\u5c45\u5bb6")+(a==null?" \u00b7 \u672a\u52a0\u8f7d":a.isOrderedToSit()?" \u00b7 \u5750\u4e0b":"");
            t.putString("status",status);
            icon.set(DataComponents.CUSTOM_NAME,Component.literal(name));
            icon.set(DataComponents.CUSTOM_DATA,CustomData.of(t));rows.setItem(i,icon);
        }
    }
    private boolean changedTraits(){
        if(!(viewer.level() instanceof ServerLevel w) || viewer.tickCount%10!=0)return false;
        for(int i=0;i<10;i++)if(keys[i]!=null && w.getEntity(keys[i]) instanceof TamableAnimal baby
            && Homes.traits(baby)!=rows.getItem(i).getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getInt("traits"))return true;
        return false;
    }
    private int eggSnapshot=-1,memberSnapshot;
    @Override public void broadcastChanges(){
        if(nest!=null && (eggSnapshot!=Arrays.hashCode(nest.eggs) || memberSnapshot!=Arrays.hashCode(nest.ids) || changedTraits())){
            eggSnapshot=Arrays.hashCode(nest.eggs);memberSnapshot=Arrays.hashCode(nest.ids);
            refresh(viewer);
        }
        super.broadcastChanges();
    }
    public boolean clickMenuButton(Player p,int b){
        if(nest==null || !stillValid(p) || b<0 || b>19)return false;
        ServerLevel w=(ServerLevel)p.level();Homes h=Homes.of(w);
        if(b>=18)page+=b==18?-1:1;
        else if(b>=16){
            for(UUID id:nest.ids)if(id!=null)mode(w,id,b==17);
        }else if(b>=12){
            if(keys[b-6]==null || !(w.getEntity(keys[b-6]) instanceof TamableAnimal a) || !eligible(a,p) || Homes.get(a)==nest)return false;
            if(!h.bind(nest,a)){
                p.displayClientMessage(Component.literal("家庭名额不足，请检查已绑定的宝宝和孵化中的毛球"),true);
                return false;
            }
        }else{
            UUID id=keys[b%6];if(id==null || !id.equals(nest.ids[b%6]))return false;
            if(b<6)mode(w,id,!nest.follow.contains(id));else h.remove(id);
        }
        h.setDirty();refresh(p);broadcastChanges();return true;
    }
    void mode(ServerLevel w,UUID id,boolean follow){
        if(follow)nest.follow.add(id);else nest.follow.remove(id);
        if(w.getEntity(id) instanceof TamableAnimal a)Homes.sit(a,false);
    }
}