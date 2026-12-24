package com.oceancat.dolluniverse;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

// Keep slots occupied even while family members are unloaded.
final class TensuraFamilies extends SavedData {
    private final Map<UUID,UUID> mothers=new HashMap<>();
    private final Map<UUID,UUID> owners=new HashMap<>();
    static TensuraFamilies of(ServerLevel level){
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(TensuraFamilies::new,TensuraFamilies::load,null),"dolluniverse_tensura_families");
    }
    UUID mother(UUID baby){return mothers.get(baby);}
    UUID owner(UUID mother){return owners.get(mother);}
    int room(Homes.Nest n){
        int left=5;
        if(n.ids[0]!=null)left-=Collections.frequency(mothers.values(),n.ids[0]);
        for(int i=1;i<n.size();i++){
            if(n.eggs[i]!=0 || n.ids[i]!=null && (n.ids[0]==null || !n.ids[0].equals(mothers.get(n.ids[i]))))left--;
        }
        return Math.max(0,left);
    }
    boolean prepareBind(Homes.Nest n,net.minecraft.world.entity.TamableAnimal p){
        UUID id=p.getUUID();
        if(p instanceof Tensura){
            int count=Collections.frequency(mothers.values(),id);
            for(int i=1;i<n.size();i++)if(n.eggs[i]!=0 || n.ids[i]!=null && !id.equals(mothers.get(n.ids[i])))count++;
            if(count>5)return false;
            for(int i=1;i<n.size();i++)if(n.ids[i]!=null)mothers.put(n.ids[i],id);
            owners.put(id,n.owner);
        }else if(!Objects.equals(n.ids[0],mothers.get(id))){
            if(n.ids[0]!=null && room(n)==0)return false;
            mothers.remove(id);
            if(n.ids[0]!=null)mothers.put(id,n.ids[0]);
        }
        setDirty();return true;
    }
    boolean available(UUID mom){return Collections.frequency(mothers.values(),mom)<5;}
    boolean join(UUID baby,UUID mom){
        if(mothers.containsKey(baby))return mom.equals(mothers.get(baby));
        if(!available(mom))return false;
        mothers.put(baby,mom);setDirty();return true;
    }
    void leave(UUID baby){if(mothers.remove(baby)!=null)setDirty();}
    void disband(UUID mom){
        mothers.values().removeIf(mom::equals);owners.remove(mom);setDirty();
    }
    void adopt(ServerLevel world,Tensura mom){
        UUID id=mom.getUUID();
        owners.put(id,mom.getOwnerUUID());setDirty();
        for(var entry:new ArrayList<>(mothers.entrySet())){
            if(id.equals(entry.getValue()) && world.getEntity(entry.getKey()) instanceof BabyTensura b)
                b.inherit(this,id);
        }
    }
    public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries){
        tag.put("Families",write(mothers));tag.put("Owners",write(owners));return tag;
    }
    private static ListTag write(Map<UUID,UUID> map){
        ListTag list=new ListTag();
        map.forEach((k,v)->{CompoundTag t=new CompoundTag();t.putUUID("Id",k);t.putUUID("Target",v);list.add(t);});
        return list;
    }
    static TensuraFamilies load(CompoundTag tag,HolderLookup.Provider ignored){
        var f=new TensuraFamilies();
        for(Tag e:tag.getList("Families",Tag.TAG_COMPOUND)){
            CompoundTag t=(CompoundTag)e;f.join(t.getUUID("Id"),t.getUUID("Target"));
        }
        for(Tag e:tag.getList("Owners",Tag.TAG_COMPOUND)){
            CompoundTag t=(CompoundTag)e;f.owners.put(t.getUUID("Id"),t.getUUID("Target"));
        }
        return f;
    }
}
