package com.oceancat.dolluniverse;

import java.util.*;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;

// Reserve all participants on the server. Only the visual pose leaves the ground.
final class LittlePlay extends Goal {
    static final int HUG=132, CASCADE=MamaVoice.LENGTH[MamaVoice.PLAY]+3;
    final TamableAnimal dog;
    final boolean juggle;
    final List<BabyTensura> balls=new ArrayList<>();
    private final String tag;
    private int scan,deadline;
    private float yaw;
    boolean performing;
    LittlePlay(TamableAnimal d){
        dog=d;juggle=d instanceof MamaAnon;
        tag=juggle?"mama_juggle":"baby_hug";
        scan=300+d.getRandom().nextInt(301);
        setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));
    }
    private boolean safe(){
        return dog instanceof MamaAnon m?m.littleReady(performing):((BabyAnon)dog).littleReady();
    }
    private PlayCooldown cooldown(){
        return dog instanceof MamaAnon m?m.plushRest:((BabyAnon)dog).playCooldown;
    }
    private boolean reachable(BabyTensura b){
        if(dog.hasLineOfSight(b))return true;
        var path=dog.getNavigation().createPath(b,0);
        return path!=null && path.canReach();
    }
    public boolean canUse(){
        boolean forced=dog.getTags().contains(tag);
        if(!forced && dog.tickCount<scan)return false;
        scan=dog.tickCount+300+dog.getRandom().nextInt(301);
        long now=dog.level().getGameTime();
        if(!safe() || !dog.onGround() || !forced && (!cooldown().ready(now) || dog.getRandom().nextInt(5)!=0))return false;
        var box=dog.getBoundingBox().inflate(16,4,16);
        if(!forced && (!dog.level().getEntitiesOfClass(Tensura.class,box,
                t->t.playPose()!=0 || t.mama()!=null || t.playCooldown.recent(now)).isEmpty()
            || !dog.level().getEntitiesOfClass(BabyTensura.class,box,
                b->b.game!=null || b.playRest.recent(now)).isEmpty()))return false;
        var near=dog.level().getEntitiesOfClass(BabyTensura.class,box,
            b->b.game==null && b.playable() && b.onGround() && (forced || b.playRest.ready(now))
                && dog.distanceToSqr(b)<=256 && Homes.inside(dog,b.position()) && reachable(b));
        near.sort(Comparator.comparingDouble(b->dog.distanceToSqr(b)));
        balls.clear();
        for(var b:near){

            balls.add(b);
            if(balls.size()==(juggle?3:1))return true;
        }
        balls.clear();return false;
    }
    public boolean requiresUpdateEveryTick(){return true;}
    public void start(){
        dog.removeTag(tag);performing=false;deadline=dog.tickCount+220;
        for(var b:balls)b.game=this;
    }
    public boolean canContinueToUse(){
        return dog.tickCount<deadline && safe() && !balls.isEmpty()
            && balls.stream().allMatch(b->b.game==this && b.playable() && dog.distanceToSqr(b)<(performing?6.25:1225));
    }
    public void tick(){
        if(!performing){
            var first=balls.get(0);
            dog.getLookControl().setLookAt(first,35,30);
            if(dog.distanceToSqr(first)>1.44 || !dog.hasLineOfSight(first)){
                if(dog.tickCount%6==0 || dog.getNavigation().isDone())dog.getNavigation().moveTo(first,1);
                return;
            }
            dog.getNavigation().stop();
            if(!dog.onGround() || balls.stream().anyMatch(b->!b.onGround() || dog.distanceToSqr(b)>2.89 || !dog.hasLineOfSight(b)))return;
            yaw=(float)Math.toDegrees(Math.atan2(dog.getX()-first.getX(),first.getZ()-dog.getZ()));
            Vec3 front=Vec3.directionFromRotation(0,yaw);
            var clear=dog.getBoundingBox().move(front.scale(juggle?.53:.32)).inflate(.05,0,.05).expandTowards(0,juggle?.72:.05,0);
            if(!dog.level().noCollision(clear)){deadline=0;return;}
            performing=true;
            deadline=dog.tickCount+(juggle?CASCADE:HUG);
            if(dog instanceof MamaAnon m)m.juggle(true);else ((BabyAnon)dog).embrace(true);
            for(int i=0;i<balls.size();i++)balls.get(i).liftLittle(dog,i);
        }
        dog.setYRot(yaw);dog.setYBodyRot(yaw);dog.setYHeadRot(yaw);
        if(!juggle && dog.tickCount%32==0)((ServerLevel)dog.level()).sendParticles(
            ParticleTypes.HEART,dog.getX(),dog.getY()+.69,dog.getZ(),1,.07,.04,.07,0);
    }
    public void stop(){
        dog.getNavigation().stop();
        if(performing){
            if(dog instanceof MamaAnon m)m.juggle(false);else ((BabyAnon)dog).embrace(false);
            long now=dog.level().getGameTime();
            cooldown().rest(now,dog.getRandom().nextInt(PlayCooldown.RANGE+1));
            for(var t:dog.level().getEntitiesOfClass(Tensura.class,dog.getBoundingBox().inflate(16)))t.playCooldown.pauseNearby(now);
        }
        for(var b:balls)if(b.game==this)b.dropLittle();
        balls.clear();performing=false;
    }
}
