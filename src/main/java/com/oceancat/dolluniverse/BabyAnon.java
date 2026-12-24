package com.oceancat.dolluniverse;

import net.minecraft.world.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.network.syncher.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import java.util.EnumSet;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public class BabyAnon extends TamableAnimal implements GeoEntity {
    final PlayCooldown playCooldown=new PlayCooldown();
    // Older saves can contain a filled pack. Clear it only after the level accepts the drop.
    private ItemStack legacyPack=ItemStack.EMPTY;
    private void returnLegacyPack(){
        if(legacyPack.isEmpty() || !(level() instanceof ServerLevel world))return;
        ItemEntity drop=new ItemEntity(world,getX(),getY()+.25,getZ(),legacyPack.copy());
        drop.setDefaultPickUpDelay();
        drop.setUnlimitedLifetime();
        if(world.addFreshEntity(drop))legacyPack=ItemStack.EMPTY;
    }

    private static final EntityDataAccessor<Integer> FEAR=SynchedEntityData.defineId(BabyAnon.class,EntityDataSerializers.INT);
    private FearGoal fear;
    int mood(){return entityData.get(FEAR);}
    private static final EntityDataAccessor<Integer> MILK_STATE =
        SynchedEntityData.defineId(BabyAnon.class, EntityDataSerializers.INT);
    static final int NORMAL=0, ASK=1, DRINK=2, WAIT=3;
    private static final EntityDataAccessor<Boolean> NAP =
        SynchedEntityData.defineId(BabyAnon.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<ItemStack> PLAY =
        SynchedEntityData.defineId(BabyAnon.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> PLAYMATE=SynchedEntityData.defineId(BabyAnon.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> BOUNCE=SynchedEntityData.defineId(BabyAnon.class,EntityDataSerializers.LONG);
    private Tensura playmate;
    private int laughAt, laughStarted=-1;
    boolean laughFinished(){
        return laughStarted>=0 && tickCount-laughStarted>=VoiceBrain.toyTicks() && !voice.laughing(tickCount);
    }
    private static final EntityDataAccessor<Boolean> EMBRACE=SynchedEntityData.defineId(BabyAnon.class,EntityDataSerializers.BOOLEAN);
    boolean huggingLittle(){return entityData.get(EMBRACE);}
    void embrace(boolean on){entityData.set(EMBRACE,on);}
    boolean littleReady(){return playmate==null && tagSafe() && soloAge(0)<0 && !voice.crying(tickCount);}
    boolean availableForTag(boolean forced){
        if(huggingLittle())return false;
        return playmate==null && (forced || playCooldown.ready(level().getGameTime())) && onGround()
            && getHealth()>=getMaxHealth()*.5f && !voice.crying(tickCount) && !isInSittingPose()
            && tagSafe() && soloAge(0)<0;
    }
    boolean canVisit(Tensura t){
        if(!Homes.inside(this,t.position()))return false;
        if(hasLineOfSight(t))return true;
        var path=getNavigation().createPath(t,0);
        return path!=null && path.canReach();
    }
    private boolean tagSafe(){
        return isAlive() && !isNoAi() && !isInLava() && !isVehicle() && !isPassenger()
            && !isLeashed() && !isOrderedToSit() && hurtTime==0 && !isOnFire() && !isInWater()
            && !napping() && !playing() && !holding() && !withMom() && lifter()==null
            && mood()==0 && !isCrying() && milkState()==NORMAL && tickCount>=nextPat
            && !Homes.recalling(this) && milkPlayer()==null && tickCount>=comfortUntil
            && (anchor==null || distanceToSqr(anchor)<324)
            && (getOwner()==null || Homes.local(this) || distanceToSqr(getOwner())<81);
    }
    void joinTag(Tensura t,int delay){
        playmate=t;
        laughStarted=-1;
        laughAt=delay<0?Integer.MAX_VALUE:tickCount+delay;
        stopSolo();
        entityData.set(PLAYMATE,t.getId());
    }
    boolean inTag(Tensura t){
        return playmate==t && !t.isNoAi() && t.isAlive() && !t.isRemoved() && level()==t.level()
            && t.playPose()!=0 && distanceToSqr(t)<324 && tagSafe();
    }
    void leaveTag(Tensura t){
        if(playmate!=t)return;
        playmate=null;
        if(laughAt!=Integer.MAX_VALUE)playCooldown.rest(level().getGameTime(),getRandom().nextInt(PlayCooldown.RANGE+1));
        entityData.set(PLAYMATE,-1);
        entityData.set(BOUNCE,-1L);
    }
    void startChaseLaugh(int delay){laughAt=tickCount+delay;}
    void bounceOn(long time){
        getNavigation().stop();
        laughAt=tickCount;
        entityData.set(BOUNCE,time);
    }
    double bounceAge(float partial){
        long start=entityData.get(BOUNCE);
        return start<0?-1:(level().getGameTime()-start)+partial;
    }
    Vec3 bounceOffset(float partial){
        double age=bounceAge(partial);
        if(age<14 || age>=PlayArc.OFF || !(level().getEntity(entityData.get(PLAYMATE)) instanceof Tensura t))return Vec3.ZERO;
        double blend=PlayArc.blend(age);
        Vec3 offset=t.getPosition(partial).subtract(getPosition(partial));
        return offset.add(0,.59*(1-PlayArc.compression(age)),0).scale(blend).add(0,PlayArc.lift(age),0);
    }
    private final class TagGoal extends Goal {
        private int route;
        TagGoal(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK,Flag.JUMP));}
        public boolean canUse(){return playmate!=null && inTag(playmate);}
        public boolean canContinueToUse(){return canUse();}
        public boolean requiresUpdateEveryTick(){return true;}
        public void start(){route=0;getNavigation().stop();}
        public void tick(){
            if(playmate==null)return;
            getLookControl().setLookAt(playmate,40,25);
            double d=distanceToSqr(playmate);
            if(playmate.playPose()==3 || d<.42)getNavigation().stop();
            else if(tickCount>=route){
                route=tickCount+5;
                getNavigation().moveTo(playmate,d>9?.93:.82);
                if(d<2.25 && getNavigation().isDone())getMoveControl().setWantedPosition(playmate.getX(),playmate.getY(),playmate.getZ(),.65);
            }
        }
        public void stop(){getNavigation().stop();if(playmate!=null)leaveTag(playmate);}
    }
    int napAge;
    static volatile java.util.function.BiFunction<BabyAnon,Integer,Runnable> voiceHandler=(pet,id)->()->{};
    private final java.util.Random voiceRandom=new java.util.Random();
    private long lastHit=-100,plannedCry=-100;
    int cryTone=3;
    Runnable stopVoice=()->{};
    final VoiceBrain voice=new VoiceBrain(new java.util.Random());
    private final VoiceBrain.Output audio=new VoiceBrain.Output(){
        public void send(int id){
            if(id==VoiceBrain.PLAY && playmate!=null)laughStarted=tickCount;
            level().broadcastEntityEvent(BabyAnon.this,(byte)(id==VoiceBrain.CRY ? 100+voice.tone : 90+id));
        }
        public void nearby(boolean allowReply){
            BabyAnon responder=null;
            int eligible=0;
            for (BabyAnon other:level().getEntitiesOfClass(BabyAnon.class,getBoundingBox().inflate(16))) {
                if (other==BabyAnon.this || distanceToSqr(other)>256)continue;
                other.voice.heard(other.tickCount,100+random.nextInt(61),false);
                if(allowReply && other.isAlive() && !other.isSilent() && !other.napping() &&
                    other.milkState()==NORMAL && !other.playing() && random.nextInt(++eligible)==0)responder=other;
            }
            if(responder!=null)responder.voice.heard(responder.tickCount,100,true);
        }
    };
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source,float amount){
        float before=getHealth()+getAbsorptionAmount();
        boolean accepted=super.hurt(source,amount);
        if(!level().isClientSide && accepted && isAlive() && before>getHealth()+getAbsorptionAmount()) {
            Homes.alarm(this);
            if(Homes.recalling(this))fear.rememberSit();
            boolean flee=Homes.local(this) || !isTame() && (source.getEntity()!=null || source.getDirectEntity()!=null);
            if(flee)interruptForPanic();
            int duration=startCry();
            if(source.getEntity() instanceof Mob attacker)warnMother(attacker.position());
            if(flee)fear.panic(duration,source.getEntity()!=null?source.getEntity().position():source.getSourcePosition(),false);
        }
        return accepted;
    }
    private void interruptForPanic(){
        wakeUpDoll();releaseToy();pauseForMom=0;patTicks=smileTicks=0;
        setOrderedToSit(false);setInSittingPose(false);
        if(milkState()==WAIT)dropEmptyBottle();
        if(milkState()==DRINK){
            ItemEntity bottle=spawnAtLocation(growth.drinkingInhibitor?DollUniverse.INHIBITOR.get():DollUniverse.MILK.get());
            if(bottle!=null)bottle.getPersistentData().putLong("DollRestUntil",level().getGameTime()+600);
        }
        feeder=null;milkTime=0;growth.drinkingInhibitor=false;
        entityData.set(MILK_STATE,NORMAL);
    }
    void gatherFamily(){
        if(fear.panicking())return;
        fear.rememberSit();
        wakeUpDoll();releaseToy();pauseForMom=0;
        setOrderedToSit(false);
        if(!holding())setInSittingPose(false);
    }
    void cancelSitRestore(){if(fear!=null)fear.cancelSitRestore();}
    void thunder(){
        fear.rememberSit();
        interruptForPanic();
        fear.panic(startCry(),null,true);
    }
    private int startCry(){
            wakeUpDoll();
            long now=level().getGameTime();
            int occupied=0;
            for(BabyAnon other:level().getEntitiesOfClass(BabyAnon.class,getBoundingBox().inflate(16))){
                if(other==this || distanceToSqr(other)>256 || now-other.lastHit>3) continue;
                int offset=(int)Math.max(0,other.plannedCry-now);
                occupied|=1<<offset;
            }
            int delay=VoiceBrain.stagger(voiceRandom,occupied);
            lastHit=now;
            comfortUntil=tickCount+1200;
            plannedCry=now+delay;
            int pitch=occupied==0?3:voiceRandom.nextInt(7);
            voice.hurt(delay,pitch);
            level().broadcastEntityEvent(this,(byte)99);
            return delay+VoiceBrain.duration(pitch)+2;

    }
    private int restTicks, playTicks, nextToy;
    private static final EntityDataAccessor<Boolean> CRAWLER =
        SynchedEntityData.defineId(BabyAnon.class, EntityDataSerializers.BOOLEAN);
    int rosterTraits(){return 1 | (crawler()?2:0) | (growth.stopped?4:0);}
    boolean crawler() { return entityData.get(CRAWLER); }
    private static final EntityDataAccessor<Long> SOLO=SynchedEntityData.defineId(BabyAnon.class,EntityDataSerializers.LONG);
    private static final RawAnimation STRETCH=RawAnimation.begin().thenPlayAndHold("animation.baby_anon.stretch");
    private static final RawAnimation PERCH=RawAnimation.begin().thenLoop("animation.baby_anon.perch");
    private static final RawAnimation CLING=RawAnimation.begin().thenLoop("animation.baby_anon.cling");
    int seat(){return getVehicle() instanceof MamaAnon mom?mom.getPassengers().indexOf(this):-1;}
    float soloAge(float partial){
        long start=entityData.get(SOLO);
        if(start<0 || hugged() || mood()!=0 || hurtTime>0 || napping() || holding() || playing() || isInSittingPose())return -1;
        long age=level().getGameTime()-start;
        return age<0 || age>=(crawler()?FamilyMotion.REST_END:FamilyMotion.STRETCH_END)?-1:age+partial;
    }
    private void stopSolo(){if(entityData.get(SOLO)>=0)entityData.set(SOLO,-1L);}
    private class SoloGoal extends Goal {
        int next;
        SoloGoal(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        private boolean ready(){
            return onGround() && freeToPlay() && !playing() && !napping() && !isVehicle() && lifter()==null
                && tickCount>=nextPat && !Homes.recalling(BabyAnon.this) && milkPlayer()==null;
        }
        public boolean canUse(){
            if(next==0)next=tickCount+120+random.nextInt(301);
            if(tickCount<next || !getNavigation().isDone() || getDeltaMovement().horizontalDistanceSqr()>.001 || !ready())return false;
            return !crawler() || level().noCollision(BabyAnon.this,getBoundingBox().inflate(.28,0,.28));
        }
        public void start(){
            getNavigation().stop();
            entityData.set(SOLO,level().getGameTime());
            if(crawler())voice.pat();
        }
        public boolean canContinueToUse(){return soloAge(0)>=0 && ready();}
        public void stop(){stopSolo();next=tickCount+520+random.nextInt(681);}
    }
    void warnMother(Vec3 source){
        if(hugged() || isLeashed() || isPassenger())return;
        for(MamaAnon m:level().getEntitiesOfClass(MamaAnon.class,getBoundingBox().inflate(6))){
            if(distanceToSqr(m)<=36 && rescueCandidate(m) && m.hasLineOfSight(this)){
                m.childAlarm(source);
                return;
            }
        }
    }
    boolean rescueCandidate(MamaAnon m){
        return bondedTo(m) && compatible(m) && isAlive() && !isPassenger() && !isVehicle() && !isLeashed()
            && !isNoAi() && !isOnFire() && !isInLava();
    }
    void prepareRide(boolean emergency){
        stopSolo();
        if(emergency){
            fear.rememberSit();
            interruptForPanic();
            fear.worryForFamily();
        }
        getNavigation().stop();
    }
    @Override public boolean isInWall(){return !hugged() && super.isInWall();}
    boolean hugged(){return getVehicle() instanceof MamaAnon;}
    @Override public boolean isEffectiveAi(){return !hugged() && super.isEffectiveAi();}
    boolean availableForHug(MamaAnon m){
        return canBeCaredFor(m) && isTame() && !isOrderedToSit() && !isLeashed() && !isVehicle()
            && !napping() && !playing() && milkState()==NORMAL && lifter()==null && !withMom()
            && !isCrying() && hurtTime==0 && mood()==0;
    }
    boolean crawling() {
        if(hugged())return false;
        return crawler() && !holding() && !playing() && (milkState()==ASK || !isInSittingPose()) && !napping();
    }
    boolean isCrying(){return voice.crying(tickCount);}
    boolean napping() { return entityData.get(NAP); }
    ItemStack toyStack() { return entityData.get(PLAY); }
    boolean playing() { return !toyStack().isEmpty(); }
    private void wakeUpDoll() {
        restTicks=0;
        entityData.set(NAP,false);
    }
    private void dailyTick(ServerLevel world) {
        long time=world.getDayTime()%24000;
        boolean canRest = mood()==0 && !voice.crying(tickCount) && (isOrderedToSit() || GoHome.atBed(this)) && !holding() && !playing()
            && world.dimensionType().hasSkyLight() && !world.dimensionType().hasFixedTime()
            && time>=13000 && time<23000 && hurtTime==0 && !isInWater() && !isOnFire()
            && tickCount>=nextPat;
        if(familySleep!=null && familySleep.bed!=null && !isOrderedToSit()){
            restTicks=0;
        }else if (!canRest) wakeUpDoll();
        else if (!napping()) {
            // Only falling asleep requires stillness. A bump is not a wake event.
            if ((isInSittingPose() || GoHome.atBed(this)) && onGround() && getDeltaMovement().horizontalDistanceSqr()<.0001) {
                if (++restTicks>=60) entityData.set(NAP,true);
            } else restTicks=0;
        }
        if (playing() && (--playTicks<=0 || !freeToPlay() || milkPlayer()!=null)) releaseToy();
    }
    private java.util.UUID motherId;
    private MamaAnon anchor;
    private int missingTicks, nextSearch;
    private boolean returning;

    void inheritMother(java.util.UUID id){motherId=id;}
    void bornWith(MamaAnon mother){motherId=mother.getUUID();}
    boolean bondedTo(MamaAnon mom){
        Homes.Nest n=Homes.get(this);
        if(n!=null)return n==Homes.get(mom) && mom.getUUID().equals(n.ids[0]);
        return Homes.get(mom)==null && mom.getUUID().equals(motherId);
    }
    void adoptOwner(MamaAnon mom){
        if(!isAlive() || isTame() || getOwnerUUID()!=null || !bondedTo(mom)
            || !mom.isAlive() || !mom.isTame() || mom.getOwnerUUID()==null
            || !(level() instanceof ServerLevel world))return;
        if(mom.getOwner() instanceof Player owner)tame(owner);
        else {setOwnerUUID(mom.getOwnerUUID());setTame(true,true);}
        setPersistenceRequired();
        setOrderedToSit(false);
        feeder=null;
        world.sendParticles(ParticleTypes.HEART,getX(),getY()+.69,getZ(),4,.12,.04,.12,.01);
    }
    private boolean compatible(MamaAnon mom){
        return Homes.get(this)==Homes.get(mom) && mom.isAlive() && mom.isTame()==isTame()
            && java.util.Objects.equals(mom.getOwnerUUID(),getOwnerUUID());
    }
    private void familyTick(ServerLevel world){
        anchor=null;
        Homes.Nest house=Homes.get(this);
        if(house!=null){
            motherId=house.ids[0];
            if(motherId!=null && !Homes.local(this) && world.getEntity(motherId) instanceof MamaAnon parent
                && compatible(parent) && !Homes.local(parent) && distanceToSqr(parent)<576
                && (getOwner()==null || distanceToSqr(getOwner())<100))anchor=parent;
            return;
        }
        if(motherId!=null && Homes.of(world).index.containsKey(motherId)){motherId=null;nextSearch=0;}
        MamaAnon mom=null;
        if(motherId!=null){
            Entity e=world.getEntity(motherId);
            // A child unloaded at tame time can rejoin before compatibility is checked.
            if(e instanceof MamaAnon parent && !isTame())adoptOwner(parent);
            if(e instanceof MamaAnon found && compatible(found)){
                mom=found;
            }else if(e!=null){
                motherId=null;
                nextSearch=0;
            }
        }
        if(motherId!=null && (mom==null || distanceToSqr(mom)>24*24)){
            if(++missingTicks<600)return;
            motherId=null;
            mom=null;
        }
        missingTicks=0;
        if(motherId==null && tickCount>=nextSearch){
            nextSearch=tickCount+20+random.nextInt(10);
            double best=144.01;
            for(MamaAnon candidate:world.getEntitiesOfClass(MamaAnon.class,getBoundingBox().inflate(12))){
                double dist=distanceToSqr(candidate);
                if(dist<best && compatible(candidate) && !candidate.isPassenger() && hasLineOfSight(candidate)){
                    best=dist;
                    mom=candidate;
                }
            }
            if(mom!=null)motherId=mom.getUUID();
        }
        if(mom==null || mom.isPassenger())return;
        LivingEntity owner=getOwner();
        if(owner!=null && owner.isAlive()){
            returning=FamilyRange.returning(returning,mom.isOrderedToSit(),
                mom.distanceToSqr(owner),distanceToSqr(owner));
            if(returning){
                if(familySleep!=null)familySleep.resetSearch();
                return;
            }
        }else returning=false;
        anchor=mom;
    }
    private FamilySleep familySleep;
    private class FamilySleep extends Goal {
        private MamaAnon mom;
        private Vec3 bed;
        private int retry,timeout,repath,settled,wakeAt,stuck;
        private Vec3 failed;
        private double closest;
        FamilySleep(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        private void resetSearch(){
            retry=0;
            failed=null;
        }
        private boolean available(){
            return !isOrderedToSit() && !isPassenger() && !isLeashed() && !holding()
                && !withMom() && !isInWater() && !isOnFire() && hurtTime==0
                && mood()==FearGoal.CALM && !voice.crying(tickCount) && tickCount>=nextPat;
        }
        private boolean spaced(Vec3 v,boolean arriving){
            if(v.distanceToSqr(mom.position())<(arriving?.81:1.21))return false;
            for(BabyAnon b:level().getEntitiesOfClass(BabyAnon.class,mom.getBoundingBox().inflate(5))){
                if(b==BabyAnon.this || !b.isAlive())continue;
                Vec3 claimed=b.familySleep==null?null:b.familySleep.bed;
                if(!b.napping() && claimed!=null && claimed.distanceToSqr(v)<(arriving?.64:.96))return false;
                if((b.isOrderedToSit() || b.napping() || b.holding()) && b.distanceToSqr(v)<.81)return false;
            }
            return true;
        }
        private boolean safe(BlockPos pos,Vec3 v,boolean arriving){
            if(!level().hasChunkAt(pos) || !level().getWorldBorder().isWithinBounds(pos)
                || !level().getBlockState(pos.below()).isFaceSturdy(level(),pos.below(),net.minecraft.core.Direction.UP)
                || !level().getFluidState(pos).isEmpty())return false;
            var type=net.minecraft.world.level.pathfinder.WalkNodeEvaluator.getPathTypeStatic(
                new net.minecraft.world.level.pathfinder.PathfindingContext(level(),BabyAnon.this),pos.mutable());
            return type==net.minecraft.world.level.pathfinder.PathType.WALKABLE
                && level().noCollision(BabyAnon.this,new net.minecraft.world.phys.AABB(v.x-.36,v.y,v.z-.36,v.x+.36,v.y+.7,v.z+.36))
                && spaced(v,arriving);
        }
        private Vec3 findSpot(){
            if(canLieHere())return position();
            var choices=new java.util.ArrayList<BlockPos>();
            var center=mom.blockPosition();
            for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++){
                var pos=center.offset(dx,0,dz);
                double dist=Vec3.atBottomCenterOf(pos).distanceToSqr(mom.position());
                if(dist>=1 && dist<=9)choices.add(pos);
            }
            choices.sort(java.util.Comparator.comparingDouble(pos->{
                Vec3 v=Vec3.atBottomCenterOf(pos);
                return v.distanceToSqr(mom.position())+1.8*Math.sqrt(distanceToSqr(v));
            }));
            int attempts=0;
            for(var pos:choices){
                var v=Vec3.atBottomCenterOf(pos);
                if(failed!=null && failed.distanceToSqr(v)<.5)continue;
                if(!safe(pos,v,false))continue;
                if(distanceToSqr(v)<.09)return v;
                var path=getNavigation().createPath(pos,0);
                if(path!=null && path.canReach())return v;
                if(++attempts>=10)break;
            }
            return null;
        }
        private boolean canLieHere(){
            return onGround() && Math.abs(getY()-mom.getY())<.65 && distanceToSqr(mom)<=5.76
                && hasLineOfSight(mom) && safe(blockPosition(),position(),true);
        }
        public boolean canUse(){
            if(anchor==null || !anchor.sleepingDoll() || !available() || tickCount<retry || milkPlayer()!=null)return false;
            retry=tickCount+30+random.nextInt(21);
            mom=anchor;settled=0;
            bed=findSpot();failed=null;
            if(bed==null)mom=null;
            return bed!=null;
        }
        public void start(){
            releaseToy();getNavigation().stop();
            settled=wakeAt=repath=0;
            timeout=tickCount+120;
            closest=Double.MAX_VALUE;stuck=0;
        }
        public boolean requiresUpdateEveryTick(){return true;}
        public boolean canContinueToUse(){
            if(!available() || mom==null || bed==null || !mom.isAlive() || mom!=anchor)return false;
            if(!mom.sleepingDoll()){
                if(!napping())return false;
                if(wakeAt==0)wakeAt=tickCount+5+random.nextInt(36);
                return tickCount<wakeAt;
            }
            wakeAt=0;
            return napping() || tickCount<timeout && bed.distanceToSqr(mom.position())<10;
        }
        public void stop(){
            mom=null;bed=null;retry=tickCount+4+random.nextInt(8);
            getNavigation().stop();
            wakeUpDoll();
        }
        private void retryElsewhere(){
            failed=bed;
            timeout=0;
            getNavigation().stop();
        }
        public void tick(){
            if(napping() || timeout==0)return;
            double dist=distanceToSqr(bed);
            if((dist<=.36 || distanceToSqr(mom)<=5.76) && canLieHere()){
                getNavigation().stop();
                getMoveControl().setWantedPosition(getX(),getY(),getZ(),0);
                bed=position();
                if(++settled>=12)entityData.set(NAP,true);
                return;
            }
            settled=0;
            if(dist+.012<closest){closest=dist;stuck=0;}
            if(++stuck>32 || dist<.025 || (tickCount%12==0 && !safe(BlockPos.containing(bed),bed,true))){
                retryElsewhere();return;
            }
            if(dist<.85 && Math.abs(getY()-bed.y)<.2 && getNavigation().isDone()){
                getMoveControl().setWantedPosition(bed.x,bed.y,bed.z,.46);
            }else if(tickCount>=repath){
                getNavigation().moveTo(bed.x,bed.y,bed.z,.95);
                repath=tickCount+15;
            }
        }
    }
    private class MotherGoal extends Goal {
        private MamaAnon target;
        private int repath;
        MotherGoal(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        private boolean ready(){
            return !playing() && anchor!=null && anchor.isAlive() && !isOrderedToSit() && !holding()
                && !isLeashed() && !isPassenger() && mood()==FearGoal.CALM;
        }
        public boolean canUse(){return ready() && distanceToSqr(anchor)>16;}
        public boolean canContinueToUse(){return ready() && anchor==target && distanceToSqr(target)>4;}
        public void start(){target=anchor;repath=0;}
        public void stop(){getNavigation().stop();target=null;}
        public void tick(){
            getLookControl().setLookAt(target,30,30);
            if(tickCount>=repath){
                repath=tickCount+10;
                getNavigation().moveTo(target,1.15);
            }
        }
    }
    private boolean nearby(double x,double y,double z) {
        if(Homes.local(this))return Homes.inside(this,new Vec3(x,y,z));
        if (anchor!=null) return anchor.distanceToSqr(x,y,z)<=16;
        if (!isTame()) return true;
        LivingEntity owner=getOwner();
        return owner!=null && owner.isAlive() && owner.distanceToSqr(x,y,z)<=25;
    }
    private boolean freeToPlay() {
        return !withMom() && mood()==FearGoal.CALM && getHealth()>=getMaxHealth()*.5f && !voice.crying(tickCount)
            && milkState()==NORMAL && !isOrderedToSit() && !isInSittingPose()
            && !isPassenger() && !isLeashed() && hurtTime==0 && !isOnFire() && !isInWater()
            && (playing() || nearby(getX(),getY(),getZ()));
    }
    private boolean familyToy;
    void scolded(){
        if(!isAlive())return;
        releaseToy();wakeUpDoll();
        if(fear!=null && mood()!=FearGoal.FLEE)fear.shaken(null);
    }
    private void releaseToy() {
        if (!playing()) return;
        ItemStack stack=toyStack();
        if (!stack.isEmpty()) {
            var dir=net.minecraft.world.phys.Vec3.directionFromRotation(0,yBodyRot);
            ItemEntity out=new ItemEntity(level(),getX(),getY()+.32,getZ(),stack.copy(),
                dir.x*.105,.13,dir.z*.105);
            out.setPickUpDelay(8);
            if(familyToy)out.getPersistentData().putBoolean(Mischief.USED,true);
            out.getPersistentData().putLong("DollRestUntil",level().getGameTime()+600);
            if (!level().addFreshEntity(out)) return;

        }
        entityData.set(PLAY,ItemStack.EMPTY);
        familyToy=false;playTicks=0;
        nextToy=tickCount+180+random.nextInt(100);
    }
    @Override public void die(net.minecraft.world.damagesource.DamageSource cause) {
        if (!level().isClientSide) releaseToy();
        super.die(cause);
        if(isDeadOrDying())returnLegacyPack();
        if(isDeadOrDying())Homes.release(this);
    }
    private class ToyGoal extends Goal {
        private ItemEntity target;
        private int deadline, scan;
        private final boolean special;
        ToyGoal(boolean special){this.special=special;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        private boolean eligible(ItemEntity it) {
            if(it!=null && it.getItem().is(DollUniverse.PACK.get()))return false;
            return it!=null && it.isAlive() && !it.hasPickUpDelay()
                && !it.getPersistentData().getBoolean(Mischief.USED)
                && it.getPersistentData().getBoolean(Mischief.NEW)==special && it.getTarget()==null
                && it.onGround() && !it.isInWater() && !it.isOnFire() && !it.getItem().isEmpty()
                && it.getPersistentData().getLong("DollRestUntil")<=level().getGameTime()
                && nearby(it.getX(),it.getY(),it.getZ()) && hasLineOfSight(it);
        }
        public boolean canUse() {
            if (playing()) return special==familyToy;
            if ((!special && tickCount<nextToy) || tickCount<scan || !getMainHandItem().isEmpty() || !freeToPlay()) return false;
            scan=tickCount+(special?6:16+random.nextInt(12));
            target=null;
            double limit=16;
            for (ItemEntity it:level().getEntitiesOfClass(ItemEntity.class,getBoundingBox().inflate(4,1.5,4))) {
                double dist=distanceToSqr(it);
                if (dist<limit && eligible(it)) {target=it;limit=dist;}
            }
            return target!=null;
        }
        public void start(){deadline=tickCount+80;}
        public boolean canContinueToUse(){
            return freeToPlay() && (playing() || (tickCount<deadline && eligible(target) && getMainHandItem().isEmpty()));
        }
        public boolean requiresUpdateEveryTick(){return true;}
        public void tick(){
            if (playing()) {getNavigation().stop();return;}
            if (!freeToPlay() || !eligible(target) || !getMainHandItem().isEmpty()) return;
            getLookControl().setLookAt(target,30,30);
            if (distanceToSqr(target)>.72) {
                if (tickCount%10==0 || getNavigation().isDone()) getNavigation().moveTo(target,.83);
                return;
            }
            getNavigation().stop();
            ItemStack rest=target.getItem().copy();
            ItemStack toy=rest.split(1);
            if (rest.isEmpty()) target.discard();
            else {target.setItem(rest);target.getPersistentData().putLong("DollRestUntil",level().getGameTime()+240);}

            familyToy=special;
            playTicks=VoiceBrain.toyTicks();
            entityData.set(PLAY,toy);
            target=null;
        }
        public void stop(){getNavigation().stop();target=null;if(playing()) releaseToy();}
    }
    private class ExploreGoal extends WaterAvoidingRandomStrollGoal {
        ExploreGoal(){super(BabyAnon.this,.65);setInterval(55);}
        public boolean canUse(){return !playing() && freeToPlay() && super.canUse();}
        public boolean canContinueToUse(){return freeToPlay() && super.canContinueToUse();}
        protected net.minecraft.world.phys.Vec3 getPosition(){
            for (int i=0;i<5;i++) {
                var v=net.minecraft.world.entity.ai.util.LandRandomPos.getPos(BabyAnon.this,4,1);
                if (v!=null && nearby(v.x,v.y,v.z)) return v;
            }
            return null;
        }
    }
    private static final EntityDataAccessor<Integer> LIFTER=SynchedEntityData.defineId(BabyAnon.class,EntityDataSerializers.INT);
    boolean stillPlayingWith(MamaAnon m){
        return canBeCaredFor(m) && mood()==0 && !isOrderedToSit() && !isInSittingPose()
            && milkState()==NORMAL && milkPlayer()==null && !playing() && !napping() && !isLeashed()
            && hurtTime==0 && !isCrying() && getHealth()>=getMaxHealth() && onGround();
    }
    boolean freeForFamily(MamaAnon m){
        return playmate==null && stillPlayingWith(m) && !withMom() && tickCount>=nextPat && tickCount>=comfortUntil;
    }
    boolean clearForLift(){
        return level().noCollision(this,getBoundingBox().inflate(.08,0,.08).expandTowards(0,1.05,0));
    }
    void liftBy(MamaAnon mom){entityData.set(LIFTER,mom.getId());}
    void finishLift(MamaAnon mom){if(entityData.get(LIFTER)==mom.getId())entityData.set(LIFTER,-1);}
    MamaAnon lifter(){
        int id=entityData.get(LIFTER);
        if(id>=0 && !isPassenger() && !holding() && mood()==0 && level().getEntity(id) instanceof MamaAnon m
            && m.isAlive() && m.fun()==MamaAnon.LIFT && m.funChild()==this && distanceToSqr(m)<1.5)return m;
        return null;
    }
    private int pauseForMom, comfortUntil;
    boolean withMom(){return tickCount<pauseForMom && mood()!=FearGoal.FLEE;}
    void waitForMom(){
        pauseForMom=tickCount+5;
        getNavigation().stop();
        releaseToy();
    }
    boolean canBeCaredFor(MamaAnon mom){
        return isAlive() && !isPassenger() && !isInWater() && !isOnFire() && !isNoAi()
            && bondedTo(mom) && compatible(mom) && mood()!=FearGoal.FLEE;
    }
    // The normal anchor can be cleared when the owner walks away during a rescue.
    MamaAnon comfortMother(){
        if(mood()!=FearGoal.UPSET || !(level() instanceof ServerLevel world))return null;
        Homes.Nest nest=Homes.get(this);
        java.util.UUID id=nest==null?motherId:nest.ids[0];
        if(id==null || !(world.getEntity(id) instanceof MamaAnon mom))return null;
        if(!canBeCaredFor(mom) || mom.isPassenger() || mom.isNoAi() || mom.isOnFire()
            || mom.mood()==FearGoal.FLEE || mom.isInLava() || distanceToSqr(mom)>144)return null;
        return mom;
    }
    boolean needsPat(){
        return readyForCare() && (mood()==FearGoal.UPSET || tickCount<comfortUntil);
    }
    private boolean readyForCare(){
        return milkState()!=DRINK && hurtTime==0 && tickCount>=nextPat && !voice.crying(tickCount);
    }
    boolean needsMilk(){
        return isTame() && readyForCare() && getHealth()<getMaxHealth()
            && (milkState()==WAIT || milkPlayer()==null);
    }
    private void dropEmptyBottle(){
        ItemEntity bottle=spawnAtLocation(DollUniverse.EMPTY.get());
        if (bottle!=null) bottle.getPersistentData().putLong("DollRestUntil",level().getGameTime()+600);
    }
    private final DollGrowth growth=new DollGrowth();
    private int retryGrowth;
    private static boolean babyDrink(ItemStack stack){
        return stack.is(DollUniverse.MILK.get()) || stack.is(DollUniverse.INHIBITOR.get());
    }
    private boolean growUp(ServerLevel world){
        if(!isAlive() || !growth.tick() || fear.panicking() || milkState()==DRINK || isPassenger() || isVehicle()
                || lifter()!=null || tickCount<retryGrowth)return false;
        var type=DollUniverse.MAMA.get();
        if(!world.noCollision(this,type.getDimensions().makeBoundingBox(position()))){
            retryGrowth=tickCount+20;
            return false;
        }
        MamaAnon adult=type.create(world);
        if(adult==null)return false;
        adult.moveTo(getX(),getY(),getZ(),getYRot(),getXRot());
        adult.yBodyRot=yBodyRot;adult.setYHeadRot(getYHeadRot());
        if(isTame() && getOwnerUUID()!=null){
            adult.setOwnerUUID(getOwnerUUID());
            adult.setTame(true,true);
            adult.sit(isOrderedToSit());
        }
        adult.setCustomName(getCustomName());
        adult.setCustomNameVisible(isCustomNameVisible());
        adult.setPersistenceRequired();
        adult.setNoAi(isNoAi());adult.setSilent(isSilent());adult.setInvulnerable(isInvulnerable());
        adult.setHealth(adult.getMaxHealth()*getHealth()/getMaxHealth());
        adult.setDeltaMovement(getDeltaMovement());adult.fallDistance=fallDistance;
        for(var effect:getActiveEffects())adult.addEffect(new net.minecraft.world.effect.MobEffectInstance(effect));
        for(String tag:getTags())adult.addTag(tag);
        if(!world.addFreshEntity(adult)){retryGrowth=tickCount+20;return false;}
        Homes.release(this);
        Entity holder=getLeashHolder();
        if(holder!=null){dropLeash(true,false);adult.setLeashedTo(holder,true);}
        if(milkState()==WAIT)dropEmptyBottle();
        releaseToy();
        world.sendParticles(ParticleTypes.HAPPY_VILLAGER,getX(),getY()+.65,getZ(),18,.28,.34,.28,.025);
        discard();
        return true;
    }
    boolean acceptMilkFromMom(){
        if(!needsMilk() || needsPat())return false;
        if(milkState()==WAIT)dropEmptyBottle();
        drinkBottle(null);
        return true;
    }
    void patDoll(ServerLevel server){
        wakeUpDoll();
        if(fear!=null)fear.comfort();
        comfortUntil=0;
        voice.pat(patVoice.firstPat(tickCount));
        nextPat=tickCount+32;
        server.broadcastEntityEvent(this,(byte)71);
        double neck=(crawling()?9:(isInSittingPose() || crawler() && playing())?11:14)*.32/16;
        server.sendParticles(ParticleTypes.HEART,getX(),getY()+neck+.39,getZ(),4,.13,.045,.13,.01);
    }
    void drinkBottle(java.util.UUID giver){
        growth.drinkingInhibitor=false;
        wakeUpDoll(); releaseToy();
        feeder=giver;
        milkTime=80;
        entityData.set(MILK_STATE,DRINK);
        getNavigation().stop();
        setInSittingPose(true);
    }
    boolean dangerNow(){return fear.dangerNow();}
    private int milkTime, nextAsk;
    private java.util.UUID feeder;
    private static final double DROP_RADIUS = 6.0;
    private boolean bottleOffered;
    boolean wantsMilk(){return milkPlayer()!=null;}
    private Player milkPlayer() {
        if (mood()!=0 || isOrderedToSit() || tickCount < nextAsk) return null;
        Player best = null;
        double min = isTame() && motherId!=null ? 225 : 100;
        for (Player pl : level().players()) {
            if (!pl.isAlive() || pl.isSpectator() || (isTame() && !isOwnedBy(pl))
                || !pl.isHolding(BabyAnon::babyDrink)) continue;
            double dist = distanceToSqr(pl);
            if (Homes.inside(this,pl.position()) && dist < min && hasLineOfSight(pl)) { min = dist; best = pl; }
        }
        return best;
    }
    int milkState() { return entityData.get(MILK_STATE); }
    boolean holding() { return milkState() >= DRINK; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(FEAR,0);builder.define(LIFTER,-1);
        builder.define(SOLO,-1L);builder.define(CRAWLER,false); builder.define(MILK_STATE,NORMAL);
        builder.define(PLAYMATE,-1);builder.define(BOUNCE,-1L);
        builder.define(EMBRACE,false);builder.define(NAP,false);builder.define(PLAY,ItemStack.EMPTY);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);playCooldown.save(tag);if(!legacyPack.isEmpty())tag.put("DollPack",legacyPack.save(registryAccess())); if(fear!=null)fear.save(tag);
        tag.putInt("DollGrowthLeft",growth.remaining);
        tag.putBoolean("DollGrowthStopped",growth.stopped);
        tag.putBoolean("DollDrinkingInhibitor",growth.drinkingInhibitor && milkState()==DRINK);
        if(motherId!=null)tag.putUUID("DollMother",motherId);
        tag.putBoolean("DollCrawler",crawler());
        if(comfortUntil>tickCount)tag.putInt("DollComfortLeft",comfortUntil-tickCount);
        if (playing()) {
            tag.putBoolean("FamilyToy",familyToy);tag.putInt("DollPlay",Math.max(1,playTicks));
            tag.put("DollToy",toyStack().save(registryAccess()));
        }
        if (feeder != null) tag.putUUID("DollFeeder",feeder);
        if (holding()) tag.putInt("DollMilk", milkState()==WAIT ? 0 : milkTime);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);playCooldown.load(tag);legacyPack=ItemStack.parseOptional(registryAccess(),tag.getCompound("DollPack")); if(fear!=null)fear.load(tag);
        growth.remaining=tag.contains("DollGrowthLeft")?Math.clamp(tag.getInt("DollGrowthLeft"),0,DollGrowth.DURATION):DollGrowth.DURATION;
        growth.stopped=tag.getBoolean("DollGrowthStopped");
        growth.drinkingInhibitor=tag.getBoolean("DollDrinkingInhibitor") && tag.getInt("DollMilk")>0;
        motherId=tag.hasUUID("DollMother")?tag.getUUID("DollMother"):null;
        if (tag.contains("DollCrawler") || tag.hasUUID("UUID"))
            entityData.set(CRAWLER,tag.getBoolean("DollCrawler"));
        comfortUntil=tickCount+Math.clamp(tag.getInt("DollComfortLeft"),0,1200);
        familyToy=tag.getBoolean("FamilyToy");
        entityData.set(PLAY,ItemStack.parseOptional(registryAccess(),tag.getCompound("DollToy")));
        // The client restarts the clip on reload, so do not use a partial timer.
        playTicks=playing()?VoiceBrain.toyTicks():0;
        if (tag.contains("DollMilk")) {
            feeder = tag.hasUUID("DollFeeder") ? tag.getUUID("DollFeeder") : null;
            milkTime = Math.max(0,Math.min(80,tag.getInt("DollMilk")));
            entityData.set(MILK_STATE,milkTime > 0 ? DRINK : WAIT);
            setInSittingPose(true);
        }
    }
    private boolean ownerOffersBottle(){
        return getOwner() instanceof Player p && p.isHolding(BabyAnon::babyDrink);
    }
    private void milkTick(ServerLevel world) {
        if (!holding()) return;
        getNavigation().stop();
        setInSittingPose(true);
        if (onGround()) setDeltaMovement(0,getDeltaMovement().y,0);
        if (milkState()==DRINK) {
            if (--milkTime == 0) {
                bottleOffered=ownerOffersBottle();
                if (!isTame() && feeder != null) {
                    Player giver = world.getPlayerByUUID(feeder);
                    if (giver != null) tame(giver);
                    else { setOwnerUUID(feeder); setTame(true,true); }
                    setOrderedToSit(false);
                    setPersistenceRequired();
                }
                feeder = null;
                if(growth.finishBottle()){
                    world.sendParticles(ParticleTypes.FLASH,getX(),getY()+.35,getZ(),1,0,0,0,0);
                    world.sendParticles(ParticleTypes.END_ROD,getX(),getY()+.36,getZ(),24,.22,.25,.22,.035);
                }
                heal(6f);
                entityData.set(MILK_STATE,WAIT);

            }
            if (milkTime % 20 == 0)
                world.sendParticles(ParticleTypes.HEART,getX(),getY()+.69,getZ(),milkTime==0?4:1,.12,.04,.12,.01);
        } else if (!isOrderedToSit()) {
            LivingEntity owner = getOwner();
            boolean sheltered=Homes.sheltered(this);
            boolean offered=ownerOffersBottle();
            boolean renewed=sheltered && !GoHome.night(this) && offered && !bottleOffered && wantsMilk();
            bottleOffered=offered;
            boolean far=owner!=null && owner.isAlive() && distanceToSqr(owner)>DROP_RADIUS*DROP_RADIUS;
            if (renewed || mood()!=0 || Homes.local(this) && (GoHome.night(this) || Homes.recalling(this) && !Homes.arrived(this)) || ((!Homes.recalling(this) || sheltered) && far)) {
                entityData.set(MILK_STATE,NORMAL);
                setInSittingPose(false);
                nextAsk = sheltered && mood()==0 ? tickCount : tickCount + 60;
                dropEmptyBottle();
            }
        }
    }
    private class MilkGoal extends Goal {
        MilkGoal() { setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK,Flag.JUMP)); }
        public boolean canUse() {
            if (holding()) return true;
            return milkPlayer()!=null;
        }
        public boolean requiresUpdateEveryTick() {return true;}
        public void start() {if (!holding()) setInSittingPose(false);}
        public void tick() {
            if (holding()) {
                getNavigation().stop();
                if (milkState()==WAIT && getOwner() instanceof Player pl && distanceToSqr(pl)<100)
                    getLookControl().setLookAt(pl,30,30);
                return;
            }
            LivingEntity owner=milkPlayer();
            if (owner==null) return;
            entityData.set(MILK_STATE,ASK);
            setInSittingPose(false);
            getLookControl().setLookAt(owner,30,30);
            if (distanceToSqr(owner)>2.25) {
                if (getNavigation().isDone() || tickCount%10==0) getNavigation().moveTo(owner,1.13);
            } else getNavigation().stop();
        }
        public void stop() {
            getNavigation().stop();
            if (!holding()) {
                entityData.set(MILK_STATE,NORMAL);
                setInSittingPose(isOrderedToSit());
            }
        }
    }
    @Override public boolean isPushable() { return !holding() && super.isPushable(); }
    double crawlRate = 1.45;
    int movingTicks, blinkTicks, smileTicks, tearTicks;
    private int nextBlink, nextPat;
    int patTicks;
    float pitchLook, yawLook, lastPitch, lastYaw;

    @Override public void tick() {
        if(playmate!=null && !inTag(playmate))leaveTag(playmate);
        returnLegacyPack();
        Homes.check(this);Homes.respond(this);
        double x = getX(), z = getZ();
        if(!level().isClientSide && fear!=null && !isNoAi())fear.sense();
        if(level() instanceof ServerLevel server && !hugged() && !isNoAi())familyTick(server);
        super.tick();
        if (level() instanceof ServerLevel world) { if(!hugged()){milkTick(world); dailyTick(world);}
            if(legacyPack.isEmpty() && growUp(world))return;
            // Let an already-started clip finish if navigation separates the group.
            boolean tail=playmate==null && laughStarted>=0 && tickCount-laughStarted<VoiceBrain.toyTicks()
                    && voice.laughing(tickCount) && mood()==0 && hurtTime==0 && !isOnFire()
                    && !isPassenger() && milkState()==NORMAL && tickCount>=nextPat;
            if(playmate!=null && tickCount>=laughAt && laughStarted<0)laughStarted=tickCount;
            voice.tick(tickCount,napping(),milkState()==ASK,milkState()==DRINK,milkState()==WAIT,
                playing() || tail || (playmate!=null && tickCount>=laughAt),mood()!=0 || getHealth()<getMaxHealth()*.5f,isSilent()||!isAlive(),audio);
            return; }
        napAge=napping() ? napAge+1 : 0;
        if (napAge>0 && !isInvisible() && isAlive()) {
            int phase=(napAge-1)%54;
            if (phase==0 || phase==10 || phase==20) {
                var dir=net.minecraft.world.phys.Vec3.directionFromRotation(0,yBodyRot);
                level().addParticle(DollUniverse.SLEEP_Z.get(), true,
                    getX()+(crawler()?.09:-.17)*dir.x+.09*dir.z, getY()+.435, getZ()+(crawler()?.09:-.17)*dir.z-.09*dir.x,
                    dir.z*.0038,.009,-dir.x*.0038);
            }
        }
        double dx = getX()-x, dz = getZ()-z;
        double targetRate = Math.clamp(1.15 + Math.hypot(dx,dz)*6, 1.45, 2.4);
        crawlRate += (targetRate-crawlRate)*.35;
        movingTicks = dx*dx+dz*dz > .0001 ? 3 : Math.max(0, movingTicks-1);
        if (smileTicks > 0) smileTicks--;
        if (patTicks > 0) patTicks--;
        if (tearTicks > 0) tearTicks--;
        if (hurtTime > 0) tearTicks = Math.max(tearTicks, 10);
        if (blinkTicks > 0) blinkTicks--;
        if (--nextBlink <= 0) {
            if (tickCount > 2) blinkTicks = 3;
            nextBlink = 55 + random.nextInt(76);
        }
        lastPitch = pitchLook;
        lastYaw = yawLook;
        float pitch = 0, yaw = 0;
        if(hugged()){pitchLook=0;yawLook=0;return;}
        MamaAnon raised=lifter();
        if(raised!=null){
            float rot=MamaAnon.careYaw(raised.getX()-getX(),raised.getZ()-getZ(),yBodyRot);
            setYBodyRot(rot);setYHeadRot(rot);setYRot(rot);
            pitchLook=12-20*raised.liftAmount(0);yawLook=0;return;
        }
        LivingEntity owner = milkState()==ASK ? milkPlayer() : getOwner();
        if (owner != null && owner.isAlive() && distanceToSqr(owner) < (milkState()==WAIT ? 100 : 25) && hasLineOfSight(owner)) {
            double vx = owner.getX()-getX(), vz = owner.getZ()-getZ();
            float delta = net.minecraft.util.Mth.wrapDegrees((float)Math.toDegrees(Math.atan2(-vx,vz))-yBodyRot);
            if (Math.abs(delta) < 105) {
                yaw = net.minecraft.util.Mth.clamp(-delta,-42,42);
                pitch = net.minecraft.util.Mth.clamp((float)Math.toDegrees(Math.atan2(
                    owner.getEyeY()-getEyeY(), Math.hypot(vx,vz))),-10,28);
            }
        }
        pitchLook += (pitch-pitchLook)*.2f;
        yawLook += (yaw-yawLook)*.2f;
    }
    private final VoiceGate patVoice=new VoiceGate(5*20);
    int patStart=-100;
    @Override public void handleEntityEvent(byte code) {
        if(code>=99 && code<=106){
            if(level().isClientSide){
                if(code==99){
                    stopVoice=voiceHandler.apply(this,VoiceBrain.STOP);
                    tearTicks=22;
                } else {
                    cryTone=code-100;
                    tearTicks=VoiceBrain.duration(cryTone)+2;
                    stopVoice=voiceHandler.apply(this,VoiceBrain.CRY);
                }
            }
            return;
        }
        if(code>=90 && code<=98){
            if(level().isClientSide){
                int clip=code-90;
                tearTicks=VoiceBrain.faceTicks(clip);
                stopVoice=voiceHandler.apply(this,clip);
            }
            return;
        }
        if (code == 71) { patStart=tickCount; tearTicks=0; patTicks = smileTicks = 32; return; }
        if (code == 70) { smileTicks = 32; return; }
        super.handleEntityEvent(code);
    }
    String expression() {
        if (napping()) return "_blink";
        if (tearTicks > 0) return "_cry";
        if ((mood()==FearGoal.FLEE || mood()==FearGoal.UPSET) && hurtTime==0) return blinkTicks>0 ? "_sad_blink" : "_sad";
        if (huggingLittle() || milkState()==DRINK || entityData.get(PLAYMATE)!=-1) return "_happy";
        if (milkState()==ASK) return "_eager";
        if (crawler() && playing()) return blinkTicks > 0 ? "_blink" : "";
        if (smileTicks > 0 || lifter()!=null || soloAge(0)>=0 && soloAge(0)<(crawler()?65:42)) return "_happy";
        if (getHealth() < getMaxHealth()*.5f) return blinkTicks > 0 ? "_sad_blink" : "_sad";
        if (blinkTicks > 0) return "_blink";

        return "";
    }
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation ROCK = RawAnimation.begin().thenLoop("animation.baby_anon.rock");
    private static final RawAnimation CRAWL = RawAnimation.begin().thenLoop("animation.baby_anon.crawl");
    private static final RawAnimation REST = RawAnimation.begin().thenLoop("animation.baby_anon.rest");
    private static final RawAnimation CURL = RawAnimation.begin().thenLoop("animation.baby_anon.curl");
    private static final RawAnimation CHASE = RawAnimation.begin().thenLoop("animation.baby_anon.chase");
    private static final RawAnimation ASKING = RawAnimation.begin().thenLoop("animation.baby_anon.ask");
    private static final RawAnimation HOLD = RawAnimation.begin().thenLoop("animation.baby_anon.hold");
    private static final RawAnimation SLEEP = RawAnimation.begin().thenLoop("animation.baby_anon.sleep");
    private static final RawAnimation PLAYING = RawAnimation.begin().thenLoop("animation.baby_anon.play");
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.baby_anon.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.baby_anon.walk");
    private static final RawAnimation SIT = RawAnimation.begin().thenLoop("animation.baby_anon.sit");

    public BabyAnon(EntityType<? extends BabyAnon> type, Level level) {
        super(type, level);
        if (!level.isClientSide) entityData.set(CRAWLER,random.nextBoolean());
        setPersistenceRequired();
    }

    protected void registerGoals() {
        goalSelector.addGoal(1,fear=new FearGoal(this,FEAR));
        goalSelector.addGoal(1,new GoHome(this));
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MilkGoal());
        goalSelector.addGoal(3, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(3, familySleep=new FamilySleep());
        goalSelector.addGoal(3, new ToyGoal(true));
        goalSelector.addGoal(3,new TagGoal());
        goalSelector.addGoal(3,new LittlePlay(this));
        goalSelector.addGoal(4, new MotherGoal());
        goalSelector.addGoal(4, new FollowOwnerGoal(this,1.1,6f,3f){
            public boolean canUse(){return !Homes.local(BabyAnon.this) && !withMom() && !playing() && anchor==null && super.canUse();}
            public boolean canContinueToUse(){return !Homes.local(BabyAnon.this) && !withMom() && anchor==null && super.canContinueToUse();}
        });
        goalSelector.addGoal(5, new ToyGoal(false));
        goalSelector.addGoal(6,new SoloGoal());
        goalSelector.addGoal(7, new ExploreGoal());
    }

    @Override public InteractionResult interactAt(Player player, net.minecraft.world.phys.Vec3 hit, InteractionHand hand) {
        if(getVehicle() instanceof MamaAnon mom && mom.riderInput(this,player,hand))return InteractionResult.sidedSuccess(level().isClientSide);
        if(hugged() || mood()==FearGoal.FLEE && fear!=null && fear.panicking())return InteractionResult.SUCCESS;
        if ((holding() && !(mood()==FearGoal.UPSET && milkState()==WAIT)) || player.isHolding(BabyAnon::babyDrink) || player.isShiftKeyDown() || hand != InteractionHand.MAIN_HAND ||
                !player.getMainHandItem().isEmpty() || (!isOwnedBy(player) && (isTame() || mood()!=FearGoal.UPSET)))
            return InteractionResult.PASS;
        // Neck at 14 model units, lowered by three when seated. Render scale 0.32.
        double neck = (crawling() ? 9 : (isInSittingPose() || crawler() && playing()) ? 11 : 14) * .32 / 16;
        if (hit.y < neck) return InteractionResult.PASS;
        if (level() instanceof ServerLevel server && hurtTime == 0) {
            patDoll(server);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if(hugged() || mood()==FearGoal.FLEE && fear!=null && fear.panicking())return InteractionResult.SUCCESS;
        ItemStack item = player.getItemInHand(hand);
        if (holding()) {
            if (!isOwnedBy(player) || player.isShiftKeyDown()) return InteractionResult.PASS;
            if (milkState()==WAIT && hand==InteractionHand.MAIN_HAND && !level().isClientSide) {
                entityData.set(MILK_STATE,NORMAL);
                setInSittingPose(isOrderedToSit());
                ItemStack bottle = new ItemStack(DollUniverse.EMPTY.get());
                if (item.isEmpty()) player.setItemInHand(hand,bottle);
                else if (!player.getInventory().add(bottle)) player.drop(bottle,false);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if ((!isTame() || isOwnedBy(player)) && babyDrink(item)) {
            if (!level().isClientSide) {
                boolean inhibitor=item.is(DollUniverse.INHIBITOR.get());
                item.shrink(1);
                drinkBottle(isTame()?null:player.getUUID());
                growth.drinkingInhibitor=inhibitor;
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (hand==InteractionHand.MAIN_HAND && item.isEmpty() && babyDrink(player.getOffhandItem()))
            return InteractionResult.PASS;
        if (isOwnedBy(player) && item.isEmpty() && hand == InteractionHand.MAIN_HAND) {
            if (player.isShiftKeyDown()) return InteractionResult.PASS;
            if (!level().isClientSide) {
                wakeUpDoll(); releaseToy();
                setOrderedToSit(!isOrderedToSit());
                getNavigation().stop();
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }
    public boolean isFood(ItemStack item) { return false; }
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) { return null; }
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<BabyAnon>(this, "movement", 4,
            state -> {
                double hop=bounceAge(state.getPartialTick());
                if(hop>=14 && hop<PlayArc.OFF){
                    state.getController().setAnimationSpeed(1);
                    return state.setAndContinue(crawler()?REST:IDLE);
                }
                float age=soloAge(state.getPartialTick());
                if(age>=0){
                    state.getController().setAnimationSpeed(crawler() && age<FamilyMotion.SPIN_END?2.1:1);
                    return state.setAndContinue(!crawler()?STRETCH:age<FamilyMotion.SPIN_END?CRAWL:REST);
                }
                state.getController().setAnimationSpeed(crawling() && movingTicks>0 ? crawlRate : 1.0);
                if(huggingLittle())return state.setAndContinue(HOLD);
                return state.setAndContinue(seat()==2?CLING:seat()==1?PERCH:hugged()?SIT:holding() ? HOLD : crawler() && napping() ? CURL : crawling() ? (movingTicks>0 ? CRAWL : REST) : milkState()==ASK ? (movingTicks>0 ? CHASE : ASKING) : napping() ? SLEEP : playing() ? (crawler() ? ROCK : PLAYING) : isInSittingPose() ? SIT : movingTicks > 0 ? WALK : IDLE);
            }));
    }
    @Override public boolean isCurrentlyGlowing(){
        return (level().isClientSide && NestMenu.highlight==this) || super.isCurrentlyGlowing();
    }
}
