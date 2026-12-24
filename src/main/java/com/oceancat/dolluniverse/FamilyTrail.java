package com.oceancat.dolluniverse;

import java.util.*;
import net.minecraft.world.phys.Vec3;

// A short arc-length history of actual movement, independent of the mother's AI goal.
final class FamilyTrail {
    private final Deque<Vec3> path=new ArrayDeque<>();
    private final List<BabyTensura> line=new ArrayList<>();
    private int lastStep,scan;
    private boolean moving;
    void update(Tensura mom,boolean allowed){
        Vec3 here=mom.position();
        if(!allowed || (!path.isEmpty() && here.distanceToSqr(path.peekFirst())>9)){
            path.clear();line.clear();moving=false;
        }
        if(!allowed)return;
        if(path.isEmpty()){path.add(here);lastStep=mom.tickCount;return;}
        if(here.distanceToSqr(path.peekFirst())>.0144){
            path.addFirst(here);
            if(path.size()>48)path.removeLast();
            lastStep=mom.tickCount;
            if(!moving && here.subtract(path.peekLast()).horizontalDistanceSqr()>.16){
                moving=true;scan=0;
            }
        }
        if(mom.tickCount-lastStep>22){
            path.clear();line.clear();moving=false;
            return;
        }
        if(!moving)return;
        if(mom.tickCount>=scan){
            scan=mom.tickCount+10;
            line.removeIf(b->!b.canQueue(mom) || b.distanceToSqr(mom)>576);
            var nearby=mom.level().getEntitiesOfClass(BabyTensura.class,mom.getBoundingBox().inflate(24),
                b->b.canQueue(mom) && !line.contains(b));
            nearby.sort(Comparator.comparingDouble(b->b.distanceToSqr(mom)));
            line.addAll(nearby);
        }
    }
    boolean active(){return moving;}
    Vec3 slot(Tensura mom,BabyTensura b){
        int index=line.indexOf(b);
        if(index<0)return null;
        double gap=.95+.82*index;
        Vec3 from=mom.position();
        for(Vec3 to:path){
            double len=from.distanceTo(to);
            if(len>=gap)return from.lerp(to,gap/len);
            gap-=len;from=to;
        }
        // Rest nearby while the preceding babies set off. Distant arrivals catch up.
        return b.distanceToSqr(from)>25?from:b.position();
    }
}

