package com.oceancat.dolluniverse;

import java.util.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.pathfinder.Path;

final class FamilyPlay extends Goal {
    private final Tensura mom;
    private final List<BabyTensura> kids=new ArrayList<>();
    private final List<Vec3> points=new ArrayList<>();
    private boolean circle;
    private int next=500,age,show;
    private float yaw;
    private Path route;
    private Vec3 origin;
    FamilyPlay(Tensura m){
        mom=m;
        setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));
    }
    private boolean clear(Vec3 v){
        var w=mom.level();
        var p=BlockPos.containing(v);
        return w.getBlockState(p.below()).isFaceSturdy(w,p.below(),net.minecraft.core.Direction.UP)
            && w.getFluidState(p).isEmpty() && w.noCollision(new net.minecraft.world.phys.AABB(
                v.x-.22,v.y+.01,v.z-.22,v.x+.22,v.y+.8,v.z+.22));
    }
    private boolean plan(){
        origin=mom.position();
        for(int i=0;i<8;i++){
            yaw=mom.yBodyRot+45*i;
            Vec3 front=Vec3.directionFromRotation(0,yaw);
            points.clear();
            if(circle){
                Vec3 center=origin.add(front.scale(1.65));
                for(int k=0;k<kids.size();k++){
                    double a=2*Math.PI*k/kids.size();
                    Vec3 v=center.add(front.scale(kids.size()<3?0:.79*Math.cos(a)));

                    double side=kids.size()==2?(k==0?-.54:.54):.79*Math.sin(a);
                    v=v.add(front.z*side,0,-front.x*side);
                    if(!clear(v))break;
                    points.add(v);
                }
                if(points.size()==kids.size())return true;
            }else{
                Vec3 end=origin.add(front.scale(mom.getOwner()==null?8:7));
                if(mom.getOwner()!=null && mom.getOwner().distanceToSqr(end)>60)continue;
                route=mom.getNavigation().createPath(BlockPos.containing(end),0);
                if(route!=null && route.canReach() && route.getNodeCount()>=5){
                    points.add(origin);
                    return true;
                }
            }
        }
        return false;
    }
    public boolean canUse(){
        var tags=mom.getTags();
        boolean forced=tags.contains("tensura_circle") || tags.contains("tensura_train");
        if(!forced && mom.tickCount<next)return false;
        if(!mom.canPlayTag() || mom.playPose()!=0 || !mom.onGround())return false;
        next=mom.tickCount+300+mom.getRandom().nextInt(301);
        if(!forced && mom.getRandom().nextInt(3)!=0)return false;
        kids.clear();
        kids.addAll(mom.level().getEntitiesOfClass(BabyTensura.class,mom.getBoundingBox().inflate(10),
            b->b.availableFor(mom) && b.onGround() && b.hasLineOfSight(mom)));
        if(kids.isEmpty())return false;
        kids.sort(Comparator.comparingDouble(b->b.distanceToSqr(mom)));
        circle=!forced || tags.contains("tensura_circle");
        return plan();
    }

    public void start(){
        mom.removeTag(circle?"tensura_circle":"tensura_train");
        age=show=0;
        mom.familyBusy=true;
        mom.getNavigation().stop();
        if(!circle)mom.getNavigation().moveTo(route,.71);
        if(circle){
            mom.watchFamily(true);
            for(int i=0;i<kids.size();i++){
                var b=kids.get(i);
                b.outing=this;
                b.destination=points.get(i);
            }
        }
    }
    public boolean requiresUpdateEveryTick(){return true;}
    public boolean canContinueToUse(){
        if(!mom.familyReady() || mom.playPose()!=0 || age>=320)return false;
        if(!circle)return !mom.getNavigation().isDone();
        return show<130 && mom.distanceToSqr(origin)<2.25
            && kids.stream().anyMatch(b->b.outing==this && b.isAlive());
    }
    public void tick(){
        age++;
        if(!circle)return;
        mom.alignPlush(yaw);
        int active=0,near=0;
        for(var b:kids){
            if(b.outing!=this)continue;
            if(!b.availableFor(mom) || b.distanceToSqr(mom)>196){
                b.outing=null;b.destination=null;b.hop(false);
                continue;
            }
            active++;
            if(b.distanceToSqr(b.destination)<.36)near++;
        }
        // One late or blocked sibling cannot veto the entire dance.
        if(show==0 && (near==0 || near<active && age<42)){
            if(age>120)age=320;
            return;
        }
        show++;
        for(int i=0;i<kids.size();i++){
            var b=kids.get(i);
            if(b.outing==this && show>i*3 && b.distanceToSqr(b.destination)<.36)b.hop(true);
        }
        if(show%36==12)((ServerLevel)mom.level()).sendParticles(ParticleTypes.HEART,mom.getX(),mom.getY()+1.02,mom.getZ(),1,.06,.02,.06,0);
    }
    public void stop(){
        mom.familyBusy=false;
        mom.watchFamily(false);
        mom.getNavigation().stop();
        for(var b:kids)if(b.outing==this){
            b.outing=null;b.destination=null;b.hop(false);
        }
        kids.clear();points.clear();route=null;
        next=mom.tickCount+900+mom.getRandom().nextInt(601);
    }
}

