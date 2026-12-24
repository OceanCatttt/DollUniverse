package com.oceancat.dolluniverse;
import java.util.EnumSet;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.*;
import net.minecraft.server.level.ServerLevel;

final class GoHome extends Goal {
    final TamableAnimal pet;
    int next;
    final Route route=new Route();
    GoHome(TamableAnimal p){pet=p;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
    static boolean night(TamableAnimal p){
        var l=p.level();long t=l.getDayTime()%24000;
        return l.dimensionType().hasSkyLight()&&!l.dimensionType().hasFixedTime()&&t>=13000&&t<23000;
    }
    static boolean atBed(TamableAnimal p){
        Homes.Nest n=Homes.get(p);
        return Homes.local(p)&&n.here(p)&&night(p)&&!p.isPassenger()&&!p.isVehicle()&&p.distanceToSqr(n.spot(p.getUUID()))<.085;
    }
    static boolean unsafe(TamableAnimal p,Vec3 v){
        return !p.level().getEntitiesOfClass(Mob.class,AABB.ofSize(v,12,8,12),
            m->m.isAlive() && (m instanceof Enemy || m.getTarget()==p) && !m.isInvisible()).isEmpty();
    }
    static boolean yieldToFood(TamableAnimal pet){
        return Homes.sheltered(pet) && !night(pet) && Homes.inside(pet,pet.position())
            && ((pet instanceof MamaAnon m && m.begging()) || (pet instanceof BabyAnon b && b.wantsMilk()));
    }
    boolean available(){
        if(pet instanceof Tensura t && !t.canReturnHome() || pet instanceof BabyTensura b && !b.canReturnHome())return false;
        if(yieldToFood(pet))return false;
        return !(pet instanceof MamaAnon mother && (mother.mood()!=0 || mother.assisting())) && !(pet instanceof BabyAnon baby && baby.mood()!=0) && Homes.local(pet)&&Homes.get(pet).here(pet)&&!pet.isPassenger()&&!pet.isLeashed()&&!pet.isOrderedToSit()
            && !(pet instanceof MamaAnon m && (m.eatingDoll()||m.mischief()))
            && !(pet instanceof BabyAnon b && b.holding());
    }
    public boolean canUse(){return available() && (Homes.recalling(pet)||night(pet)||!Homes.inside(pet,pet.position()));}
    public boolean canContinueToUse(){return available() && (Homes.recalling(pet)||night(pet)||pet.distanceToSqr(Homes.get(pet).spot(pet.getUUID()))>144);}
    public boolean requiresUpdateEveryTick(){return true;}
    public void stop(){pet.getNavigation().stop();route.reset();next=0;}
    public void tick(){
        Homes.Nest n=Homes.get(pet);
        if(n==null)return;
        Vec3 v=n.spot(pet.getUUID());
        if(atBed(pet) || Homes.recalling(pet) && pet.distanceToSqr(v)<.15){
            pet.getNavigation().stop();route.reset();
            float yaw=n.front.toYRot();pet.setYRot(yaw);pet.setYHeadRot(yaw);pet.setYBodyRot(yaw);return;
        }
        if(pet.tickCount<next)return;
        next=pet.tickCount+(pet.distanceToSqr(v)<2.56?3:15);
        if(!pet.level().hasChunkAt(n.pos)){
            // Walk toward the loaded edge without requesting a chunk ticket.
            Vec3 step=pet.position().add(v.subtract(pet.position()).normalize().scale(5));
            if(pet.level().hasChunkAt(net.minecraft.core.BlockPos.containing(step)))
                pet.getNavigation().moveTo(step.x,step.y,step.z,1.1);
            return;
        }
        if(unsafe(pet,v)){
            pet.getNavigation().stop();route.reset();return;
        }
        route.walk(pet,v,Homes.recalling(pet)?1.35:1.1);
    }
    static final class Route {
        final ReturnProgress progress=new ReturnProgress();
        Vec3 destination;
        int lastPlan;
        net.minecraft.world.level.pathfinder.Path planned;
        void reset(){progress.reset();destination=null;planned=null;lastPlan=-1000;}
        void walk(TamableAnimal p,Vec3 v,double speed){
            var l=(ServerLevel)p.level();
            var pad=net.minecraft.core.BlockPos.containing(v);
            if(!l.hasChunkAt(pad) || !(l.getBlockState(pad).getBlock() instanceof CottonNest))return;
            var nav=p.getNavigation();
            if(!v.equals(destination)){reset();destination=v;nav.stop();}
            double distance=Math.sqrt(p.distanceToSqr(v));
            var path=nav.getPath();
            boolean active=path!=null && path==planned && !nav.isDone();
            int index=active?path.getNextNodeIndex():0;
            boolean fallback=progress.check(p.tickCount,distance,index,active);
            if(fallback && (!p.isVehicle() || p instanceof MamaAnon m && m.carryingBaby()) && !p.isPassenger() && !p.isLeashed() && !unsafe(p,v)){
                reset();rescue(p,v);return;
            }
            // Final steps on the cushion use the move controller, never a distance snap.
            if(distance<1.6 && l.getBlockState(p.blockPosition()).getBlock() instanceof CottonNest
                && l.noCollision(p,p.getBoundingBox().expandTowards(v.subtract(p.position())))){
                nav.stop();p.getMoveControl().setWantedPosition(v.x,v.y,v.z,p instanceof Tensura && distance>.55?1.0:.55);
                if(p.tickCount-lastPlan>=50){progress.failed++;lastPlan=p.tickCount;}
                return;
            }
            if(active && progress.stalled<50)return;
            if(p.tickCount-lastPlan<30)return;
            if(planned!=null || progress.stalled>0)progress.failed++;
            lastPlan=p.tickCount;
            nav.stop();
            // Search all the way to the sleeping square before accepting a partial path.
            // The node above a shallow cushion is the walking surface for ground navigation.
            nav.setMaxVisitedNodesMultiplier(6f);
            try{
                var best=nav.createPath(pad.above(),0,48);
                if(best==null || !best.canReach()){
                    var flat=nav.createPath(pad,0,48);
                    if(flat!=null && (flat.canReach() || best==null || flat.getDistToTarget()<best.getDistToTarget()))best=flat;
                }
                if(best==null || !best.canReach()){
                    var n=Homes.get(p);
                    if(n!=null){
                        var entrance=n.pos.relative(n.front,2);
                        if(l.hasChunkAt(entrance) && !p.blockPosition().equals(entrance)){
                            var via=nav.createPath(entrance,0,48);
                            if(via!=null && via.canReach())best=via;
                        }
                    }
                }
                planned=best;
                if(best!=null && nav.moveTo(best,speed))planned=nav.getPath();
            }finally{nav.resetMaxVisitedNodesMultiplier();}
        }
    }
    private static void rescue(TamableAnimal p,Vec3 v){
        var l=(ServerLevel)p.level();
        {
            var box=p.getBoundingBox().move(v.subtract(p.position()));
            if(l.getWorldBorder().isWithinBounds(box)&&l.noCollision(p,box)&&!l.containsAnyLiquid(box)
                && l.getBlockState(net.minecraft.core.BlockPos.containing(v)).getBlock() instanceof CottonNest
                && l.getEntities(p,box,Entity::isAlive).stream().noneMatch(e->e instanceof LivingEntity)){
                p.getNavigation().stop();p.teleportTo(v.x,v.y,v.z);p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;return;
            }
        }
        if(p.distanceToSqr(v)>9){
            for(var q:net.minecraft.core.BlockPos.spiralAround(net.minecraft.core.BlockPos.containing(v),3,net.minecraft.core.Direction.NORTH,net.minecraft.core.Direction.EAST)){
                if(!l.hasChunkAt(q) || !l.getWorldBorder().isWithinBounds(q))continue;
                Vec3 safe=net.minecraft.world.entity.vehicle.DismountHelper.findSafeDismountLocation(p.getType(),l,q,true);
                if(safe==null || l.containsAnyLiquid(p.getBoundingBox().move(safe.subtract(p.position()))) || unsafe(p,safe))continue;
                if(!l.getEntities(p,p.getBoundingBox().move(safe.subtract(p.position())),e->e instanceof LivingEntity).isEmpty())continue;
                p.getNavigation().stop();p.teleportTo(safe.x,safe.y,safe.z);p.fallDistance=0;return;
            }
        }

    }
}