package com.oceancat.dolluniverse;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

final class Homes extends SavedData {
    final Map<Integer,Nest> beds=new LinkedHashMap<>();
    final Map<UUID,Nest> index=new HashMap<>();
    final Set<UUID> pendingSit=new HashSet<>();
    int next=1;
    static Homes of(ServerLevel l){
        return l.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(Homes::new,Homes::load,null),"dolluniverse_homes");
    }
    static Nest get(TamableAnimal p){
        return p.level() instanceof ServerLevel l && p.isTame()?of(l).index.get(p.getUUID()):null;
    }
    // A temporary family recall never edits the player's follow list.
    static void alarm(TamableAnimal source){
        Nest n=get(source);
        if(n==null || !n.here(source))return;
        long now=source.level().getGameTime();
        boolean fresh=now>=n.returnUntil;
        n.returnUntil=now+800;
        n.reached.clear();
        if(fresh)n.notified.clear();
        if(source instanceof BabyAnon){
            n.worryUntil=now+400;
            if(n.ids[0]!=null && n.notified.contains(n.ids[0]) &&
                ((ServerLevel)source.level()).getEntity(n.ids[0]) instanceof MamaAnon m)m.familyWorry();
        }
    }
    static boolean recalling(TamableAnimal p){
        Nest n=get(p);
        return n!=null && !(p instanceof MamaAnon m && m.armed()) && p.level().getGameTime()<n.returnUntil && n.here(p);
    }
    // Remember reaching shelter during this alarm even after walking toward food.
    static boolean sheltered(TamableAnimal p){
        Nest n=get(p);
        return n!=null && recalling(p) && n.reached.contains(p.getUUID());
    }
    static boolean arrived(TamableAnimal p){
        Nest n=get(p);
        return n!=null && n.here(p) && p.distanceToSqr(n.spot(p.getUUID()))<=2.25;
    }
    static boolean local(TamableAnimal p){
        Nest n=get(p);return n!=null && (!n.follow.contains(p.getUUID()) || recalling(p));
    }
    static boolean inside(TamableAnimal p,Vec3 v){
        Nest n=get(p);return !local(p) || n.here(p) && n.pos.distToCenterSqr(v)<=576;
    }
    static void sit(TamableAnimal p,boolean sit){
        if(!sit){
            if(p instanceof MamaAnon m)m.cancelSitRestore();
            if(p instanceof BabyAnon b)b.cancelSitRestore();
        }
        p.getNavigation().stop();
        if(p instanceof MamaAnon m)m.sit(sit);
        else {p.setOrderedToSit(sit);p.setInSittingPose(sit);}
    }
    static boolean adult(TamableAnimal p){return p instanceof MamaAnon || p instanceof Tensura;}
    static boolean yellow(TamableAnimal p){return p instanceof Tensura || p instanceof BabyTensura;}
    static int traits(TamableAnimal p){
        return p instanceof BabyAnon b?b.rosterTraits():p instanceof BabyTensura t?t.rosterTraits():0;
    }
    static void check(TamableAnimal p){
        if(!(p.level() instanceof ServerLevel l) || !p.isTame())return;
        Homes h=of(l);
        if(!p.isPassenger() && h.pendingSit.remove(p.getUUID())){sit(p,true);h.setDirty();}
        Nest n=h.index.get(p.getUUID());
        if(n!=null && !adult(p) && n.traits.getOrDefault(p.getUUID(),0)!=traits(p)){
            n.traits.put(p.getUUID(),traits(p));h.setDirty();
        }
        if(n!=null && (!n.owner.equals(p.getOwnerUUID()) || n.tide!=yellow(p) || adult(p)!=p.getUUID().equals(n.ids[0])))h.remove(p.getUUID());
    }
    static void respond(TamableAnimal p){
        if(!recalling(p) || p.isPassenger() || !p.isAlive())return;
        Nest n=get(p);
        if(arrived(p))n.reached.add(p.getUUID());
        if(!n.notified.add(p.getUUID()))return;
        if(p instanceof MamaAnon m)m.gatherFamily(n.worryUntil>p.level().getGameTime());
        if(p instanceof BabyAnon b)b.gatherFamily();
    }
    static void release(TamableAnimal p){
        if(p.level() instanceof ServerLevel l)of(l).remove(p.getUUID());
    }
    void remove(UUID id){
        Nest old=index.remove(id);
        if(old!=null){old.notified.remove(id);old.reached.remove(id);old.ids[old.slot(id)]=null;old.follow.remove(id);old.names.remove(id);old.traits.remove(id);setDirty();}
        if(pendingSit.remove(id))setDirty();
    }
    boolean bind(Nest n,TamableAnimal p){
        if(n.tide!=yellow(p) || !(p.level() instanceof ServerLevel w))return false;
        int slot=adult(p)?0:1;
        while(slot<n.size() && n.taken(slot) && slot>0)slot++;
        if(slot>=n.size() || n.taken(slot) || !n.owner.equals(p.getOwnerUUID()))return false;
        UUID id=p.getUUID();
        if(n.tide && !TensuraFamilies.of(w).prepareBind(n,p))return false;
        remove(id);index.put(id,n);n.ids[slot]=id;
        if(!adult(p))n.traits.put(id,traits(p));
        n.names.put(id,p.getName().getString());sit(p,false);setDirty();return true;
    }
    Nest at(ServerLevel l,BlockPos pos){
        for(Nest n:beds.values())if(n.pos.equals(pos)&&n.dim.equals(l.dimension().location().toString()))return n;
        return null;
    }
    void destroy(Nest n){
        beds.remove(n.num);
        for(UUID id:n.ids.clone())if(id!=null){remove(id);pendingSit.add(id);}
        setDirty();
    }
    static class Nest {
        long returnUntil,worryUntil;
        final Set<UUID> reached=new HashSet<>();
        final Set<UUID> notified=new HashSet<>();
        final int[] eggs=new int[6],remaining=new int[6];
        boolean tide;
        int size(){return tide?6:4;}
        CottonNest block(){return tide?DollUniverse.TIDE.get():DollUniverse.NEST.get();}
        net.minecraft.world.item.Item ball(){return tide?DollUniverse.YELLOW_BALL.get():DollUniverse.BALL.get();}
        int part(int slot){return slot<=3?slot+2:slot==4?0:2;}
        boolean taken(int i){return ids[i]!=null || eggs[i]!=0;}
        int vacancy(){for(int i=1;i<size();i++)if(!taken(i))return i;return -1;}
        BlockPos pad(int i){return CottonNest.shift(pos,front,part(i),1);}
        final UUID[] ids=new UUID[6];
        final Map<UUID,Integer> traits=new HashMap<>();
        final Map<UUID,String> names=new HashMap<>();
        final Set<UUID> follow=new HashSet<>();
        int num;String dim,label="";BlockPos pos;UUID owner;Direction front;
        int slot(UUID id){return Arrays.asList(ids).indexOf(id);}
        boolean here(Entity e){return dim.equals(e.level().dimension().location().toString());}
        String title(){return (label.isBlank()?(tide?"天素罗潮汐小窝":"\u68c9\u82b1\u5a03\u5a03\u5c0f\u7a9d"):label)+" #"+num;}
        Vec3 spot(UUID id){
            int i=slot(id);
            if(tide && i>0)return Vec3.atBottomCenterOf(pad(i)).add(0,.25,0);
            return Vec3.atBottomCenterOf(pos).add(0,.25,0).relative(front,i==0?.05:.96)
                .relative(front.getClockWise(),i==0?0:(i-2)*.86);
        }
    }
    public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries){
        tag.putInt("next",next);ListTag list=new ListTag();
        for(Nest n:beds.values()){
            CompoundTag t=new CompoundTag();t.putBoolean("tide",n.tide);t.putInt("id",n.num);t.putString("dim",n.dim);
            t.putLong("pos",n.pos.asLong());t.putUUID("owner",n.owner);t.putString("label",n.label);
            t.putIntArray("eggs",n.eggs);t.putIntArray("remaining",n.remaining);
            t.putInt("front",n.front.get3DDataValue());
            for(int i=0;i<n.size();i++){
                UUID id=n.ids[i];if(id==null)continue;
                t.putInt("traits"+i,n.traits.getOrDefault(id,0));
                t.putUUID("member"+i,id);t.putBoolean("follow"+i,n.follow.contains(id));t.putString("name"+i,n.names.getOrDefault(id,""));
            }
            list.add(t);
        }
        tag.put("beds",list);ListTag waiting=new ListTag();
        for(UUID id:pendingSit)waiting.add(NbtUtils.createUUID(id));
        tag.put("waiting",waiting);return tag;
    }
    static Homes load(CompoundTag tag,HolderLookup.Provider r){
        Homes h=new Homes();h.next=Math.max(1,tag.getInt("next"));
        for(Tag raw:tag.getList("beds",10)){
            CompoundTag t=(CompoundTag)raw;Nest n=new Nest();n.tide=t.getBoolean("tide");
            n.num=t.getInt("id");n.dim=t.getString("dim");n.pos=BlockPos.of(t.getLong("pos"));
            n.owner=t.getUUID("owner");n.label=t.getString("label");n.front=Direction.from3DDataValue(t.getInt("front"));
            int[] eggs=t.getIntArray("eggs"),times=t.getIntArray("remaining");
            for(int i=1;i<n.size();i++)if(i<eggs.length && i<times.length && !t.hasUUID("member"+i)){
                n.eggs[i]=Math.clamp(eggs[i],0,3);n.remaining[i]=times[i];
            }
            for(int i=0;i<n.size();i++)if(t.hasUUID("member"+i)){
                UUID id=n.ids[i]=t.getUUID("member"+i);h.index.put(id,n);
                if(i>0)n.traits.put(id,t.getInt("traits"+i));
                if(t.getBoolean("follow"+i))n.follow.add(id);n.names.put(id,t.getString("name"+i));
            }
            h.beds.put(n.num,n);
        }
        for(Tag v:tag.getList("waiting",11))h.pendingSit.add(NbtUtils.loadUUID(v));
        return h;
    }
}