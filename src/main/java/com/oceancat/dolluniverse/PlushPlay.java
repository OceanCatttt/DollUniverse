package com.oceancat.dolluniverse;

import java.util.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;

final class PlushPlay extends Goal {
    private final Tensura doll;
    private final List<BabyAnon> pups = new ArrayList<>(3);
    private boolean bounce, finished, chasing;
    private int consecutiveChases;
    private int scan, route, deadline;
    private long landing = -1;
    private Vec3 center;

    PlushPlay(Tensura doll) {
        this.doll = doll;
        scan=nextScan();
        setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK,Flag.JUMP));
    }
    private int nextScan(){return doll.tickCount+300+doll.getRandom().nextInt(301);}
    @Override public boolean requiresUpdateEveryTick(){return true;}
    @Override public boolean canUse(){
        int now=doll.tickCount;
        boolean forceJump=doll.getTags().contains("tensura_bounce");
        boolean forced=forceJump || doll.getTags().contains("tensura_chase");
        if(!forced && (now<scan || !doll.playCooldown.ready(doll.level().getGameTime())))return false;
        scan=nextScan();
        if(!doll.canPlayTag() || !doll.onGround())return false;
        if(!forced && (!doll.areaOpen() || doll.getRandom().nextInt(5)!=0))return false;
        int r=PlayCooldown.RANGE_BLOCKS;
        var nearby=doll.level().getEntitiesOfClass(BabyAnon.class,doll.getBoundingBox().inflate(r,3,r),
            b->b.availableForTag(forced) && doll.distanceToSqr(b)<=PlayCooldown.RANGE_SQ && b.canVisit(doll));
        // Choose a family before choosing individuals, so a litter cannot outvote one mother.
        if(!forced && doll.inviteMama(!nearby.isEmpty()))return false;
        if(nearby.isEmpty())return false;
        for(int i=nearby.size()-1;i>0;i--)Collections.swap(nearby,i,doll.getRandom().nextInt(i+1));
        bounce=forced?forceJump:(consecutiveChases>=2 || doll.getRandom().nextBoolean());
        if(bounce && !room()){
            if(forced)return false;
            bounce=false;
        }
        pups.clear();
        pups.addAll(nearby.subList(0,Math.min(bounce?1:3,nearby.size())));
        return true;
    }
    private boolean room(){
        return doll.level().noCollision(doll,doll.getBoundingBox().inflate(.1,0,.1).expandTowards(0,1,0));
    }
    @Override public void start(){
        doll.removeTag(bounce?"tensura_bounce":"tensura_chase");
        center=doll.position();
        landing=-1;
        finished=chasing=false;
        deadline=doll.tickCount+PlayCooldown.APPROACH;
        route=0;
        doll.getNavigation().stop();
        doll.playPose(1);
        for(BabyAnon b:pups)b.joinTag(doll,-1);
    }
    @Override public boolean canContinueToUse(){
        if(!doll.canPlayTag())return false;
        if(doll.tickCount>=deadline && landing<0)return false;
        if(bounce && (!room() || !doll.onGround()))return false;
        for(var it=pups.iterator();it.hasNext();){
            BabyAnon b=it.next();
            if(!b.inTag(doll) || (landing>=0 && (b.distanceToSqr(doll)>1.65*1.65 || !b.onGround()))){
                b.leaveTag(doll);
                it.remove();
            }
        }
        if(pups.isEmpty())return false;
        finished=(chasing || (landing>=0 && doll.tickCount>=deadline))
                && pups.stream().allMatch(BabyAnon::laughFinished);
        return !finished;
    }
    @Override public void tick(){
        if(bounce){
            BabyAnon b=pups.get(0);
            if(landing<0 && b.distanceToSqr(doll)<=1.4*1.4 && Math.abs(b.getY()-doll.getY())<.2
                    && b.onGround() && doll.hasLineOfSight(b) && b.clearForLift()){
                landing=doll.level().getGameTime();
                consecutiveChases=0;
                doll.playPose(3);
                b.bounceOn(landing);
                deadline=doll.tickCount+PlayArc.END;
            }
            return;
        }
        if(!chasing){
            if(pups.stream().noneMatch(b->doll.distanceToSqr(b)<=6.25 && doll.hasLineOfSight(b)))return;
            chasing=true;
            consecutiveChases=Math.min(2,consecutiveChases+1);
            center=doll.position();
            deadline=doll.tickCount+240;
            doll.playPose(2);
            for(int i=0;i<pups.size();i++)pups.get(i).startChaseLaugh(i*7);
        }
        if(doll.tickCount<route)return;
        route=doll.tickCount+6;
        double x=doll.getX(),z=doll.getZ();
        double[] positions=new double[pups.size()*2];
        for(int i=0;i<pups.size();i++){
            positions[2*i]=pups.get(i).getX();
            positions[2*i+1]=pups.get(i).getZ();
        }
        Vec3 focus=doll.getOwner()==null?center:doll.getOwner().position();
        record Choice(BlockPos pos,double score){}
        var choices=new ArrayList<Choice>();
        double before=TagRoute.clearance(x,z,positions);
        double limit=doll.getOwner()==null?Double.POSITIVE_INFINITY:Math.max(61,doll.position().distanceToSqr(focus));
        double best=Double.NEGATIVE_INFINITY;
        net.minecraft.world.level.pathfinder.Path selected=null;
        var nav=doll.getNavigation();
        // Try long runs first, then short exits for walls and tight corners.
        for(double radius:new double[]{3.6,1.8}){
            choices.clear();
            var seen=new HashSet<BlockPos>();
            for(int i=0;i<16;i++){
                double a=i*Math.PI/8;
                BlockPos pos=BlockPos.containing(doll.position().add(radius*Math.cos(a),0,radius*Math.sin(a)));
                if(!seen.add(pos))continue;
                double dx=pos.getX()+.5-x,dz=pos.getZ()+.5-z;
                if(doll.position().add(dx,0,dz).distanceToSqr(focus)>limit)continue;
                double score=TagRoute.score(x,z,dx,dz,positions,focus.x,focus.z);
                if(Double.isFinite(score))choices.add(new Choice(pos,score));
            }
            choices.sort(Comparator.comparingDouble(Choice::score).reversed());
            int attempts=0;
            for(var choice:choices){
                if(++attempts>6)break;
                var path=nav.createPath(choice.pos(),0);
                if(path==null || !path.canReach())continue;
                double gap=before,px=x,pz=z;
                boolean moved=false,inside=true;
                for(int k=path.getNextNodeIndex();k<path.getNodeCount();k++){
                    Vec3 step=path.getEntityPosAtNode(doll,k);
                    if(!moved && Math.floor(step.x)==Math.floor(x) && Math.floor(step.z)==Math.floor(z))continue;
                    if(step.distanceToSqr(focus)>limit){
                        inside=false;break;
                    }
                    gap=Math.min(gap,TagRoute.clearance((px+step.x)*.5,(pz+step.z)*.5,positions));
                    gap=Math.min(gap,TagRoute.clearance(step.x,step.z,positions));
                    px=step.x;pz=step.z;moved=true;
                }
                if(!inside || !moved)continue;
                double score=choice.score()-10*(before-gap);
                if(score>best){best=score;selected=path;}
                if(gap>=before-.08 && TagRoute.clearance(px,pz,positions)>before+.1)break;
            }
            if(selected!=null && best>0)break;
        }
        if(selected!=null && nav.moveTo(selected,1.24))return;
        // Keep any unfinished path alive and retry promptly.
        route=doll.tickCount+2;
    }
    @Override public void stop(){
        for(BabyAnon b:pups)b.leaveTag(doll);
        pups.clear();
        doll.playPose(0);
        if(finished)doll.cryAfterPlay();
        doll.getNavigation().stop();
        if(chasing || landing>=0)doll.restAfterGame();
    }
}
