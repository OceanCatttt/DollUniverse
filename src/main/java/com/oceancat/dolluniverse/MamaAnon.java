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

public final class MamaAnon extends TamableAnimal implements GeoEntity {
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> HAS_PACK=net.minecraft.network.syncher.SynchedEntityData.defineId(MamaAnon.class,net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    Pack pack;
    boolean hasPack(){return entityData.get(HAS_PACK);}
    void setPack(Pack value){pack=value;entityData.set(HAS_PACK,value!=null);}

    private static final EntityDataAccessor<Integer> FEAR=SynchedEntityData.defineId(MamaAnon.class,EntityDataSerializers.INT);
    private FearGoal fear;
    final MamaVoice voice=new MamaVoice(this);
    static volatile java.util.function.BiFunction<MamaAnon,Integer,Runnable> voiceHandler=(pet,id)->()->{};
    Runnable stopVoice=()->{};
    boolean fleeingThreat(){return fear!=null && fear.fleeingThreat();}
    int mood(){return entityData.get(FEAR);}
    private static final EntityDataAccessor<Boolean> SEATED=SynchedEntityData.defineId(MamaAnon.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ASLEEP=SynchedEntityData.defineId(MamaAnon.class,EntityDataSerializers.BOOLEAN);
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private int rest,blink,delay,moving,napAge;
    private void sleepParticles(){
        napAge=sleepingDoll()?napAge+1:0;
        if(napAge==0 || isInvisible() || !isAlive())return;
        int phase=(napAge-1)%54;
        if(phase==0 || phase==10 || phase==20){
            var dir=net.minecraft.world.phys.Vec3.directionFromRotation(0,yBodyRot);
            level().addParticle(DollUniverse.SLEEP_Z.get(),true,
                getX()+.31*dir.z,getY()+.78,getZ()-.31*dir.x,
                dir.z*.004,.011,-dir.x*.004);
        }
    }
    private int wildLitter;
    private boolean wildSpawn;
    @Override public int getMaxSpawnClusterSize(){return 1;}
    @Override public boolean isPersistenceRequired(){
        // Wild adults count toward the passive mob cap. Animal already prevents distance despawning.
        return wildSpawn && !isTame() && !hasCustomName()?false:super.isPersistenceRequired();
    }
    @Override public SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor world,
            DifficultyInstance difficulty,MobSpawnType reason,SpawnGroupData data){
        if(reason==MobSpawnType.NATURAL || reason==MobSpawnType.CHUNK_GENERATION){
            wildSpawn=true;
            wildLitter=WildFamily.count(random.nextInt(100));
            data=new AgeableMob.AgeableMobGroupData(false);
        }
        return super.finalizeSpawn(world,difficulty,reason,data);
    }
    public MamaAnon(EntityType<? extends MamaAnon> type,Level level){
        super(type,level);
        setPersistenceRequired();
        delay=40+random.nextInt(70);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder data){
        super.defineSynchedData(data);data.define(HAS_PACK,false); data.define(FEAR,0);data.define(WORRIED,false);data.define(CARE,0);data.define(CARE_CHILD,-1);
        data.define(FRIEND,-1);data.define(FUN,0);data.define(FUN_CHILD,-1);data.define(START,0L);data.define(TREASURE,ItemStack.EMPTY);
        data.define(WANT,-1);data.define(MEAL,ItemStack.EMPTY);data.define(SEATED,false);
        data.define(ASLEEP,false);
    }
    boolean seated(){return entityData.get(SEATED);}
    boolean sleepingDoll(){return entityData.get(ASLEEP);}
    private static final EntityDataAccessor<Integer> WANT=SynchedEntityData.defineId(MamaAnon.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<ItemStack> MEAL=SynchedEntityData.defineId(MamaAnon.class,EntityDataSerializers.ITEM_STACK);
    private int mealTicks, cooldown;
    ItemStack meal(){return entityData.get(MEAL);}
    boolean eatingDoll(){return !meal().isEmpty();}
    boolean cryingFace(){return tears>0;}
    boolean sandwichMeal(){return meal().is(DollUniverse.SANDWICH.get());}
    private static final EntityDataAccessor<Integer> CARE=SynchedEntityData.defineId(MamaAnon.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CARE_CHILD=SynchedEntityData.defineId(MamaAnon.class,EntityDataSerializers.INT);
    static float careYaw(double dx,double dz,float fallback){
        if(dx*dx+dz*dz<1e-6)return fallback;
        return (float)Math.toDegrees(Math.atan2(-dx,dz));
    }
    private void faceChild(BabyAnon child){
        float yaw=careYaw(child.getX()-getX(),child.getZ()-getZ(),yBodyRot);
        setYRot(yaw);setYBodyRot(yaw);setYHeadRot(yaw);
    }
    private ItemStack bottles=ItemStack.EMPTY;
    int carePose(){return entityData.get(CARE);}
    private void pose(int phase){entityData.set(CARE,phase);}
    @Override public void die(net.minecraft.world.damagesource.DamageSource source){
        if(!level().isClientSide){disarm(null);toss();}
        super.die(source);
        if(isDeadOrDying())Homes.release(this);
        if(isDeadOrDying())Pack.drop(this);
        if(!level().isClientSide && isDeadOrDying() && !bottles.isEmpty()){
            spawnAtLocation(bottles);
            bottles=ItemStack.EMPTY;
        }
    }
    static final int SNUGGLE=10, DRUM=11, JUGGLE=12;
    boolean littleReady(boolean active){
        return !hasPlush() && fun()==(active?JUGGLE:0) && plushGoal.safe();
    }
    void juggle(boolean start){
        if(start){act(JUGGLE);voice.leisure(MamaVoice.PLAY);}
        else if(fun()==JUGGLE){act(0);voice.endLeisure();}
    }
    private static final EntityDataAccessor<Integer> FRIEND=SynchedEntityData.defineId(MamaAnon.class,EntityDataSerializers.INT);
    final PlayCooldown plushRest=new PlayCooldown();
    private PlushGoal plushGoal;
    boolean hasPlush(){return entityData.get(FRIEND)>=0;}
    boolean holdingPillow(){
        return sleepingDoll() && hasPlush() && level().getEntity(entityData.get(FRIEND)) instanceof Tensura t
            && t.pillow() && t.mama()==this;
    }
    boolean withPlush(Tensura t){return entityData.get(FRIEND)==t.getId();}
    void linkPlush(Tensura t){entityData.set(FRIEND,t.getId());}
    void unlinkPlush(Tensura t){if(withPlush(t))entityData.set(FRIEND,-1);}
    boolean canPillow(){
        return sleepingDoll() && isAlive() && !isRemoved() && !isNoAi() && !carryingBaby()
            && !isPassenger() && !isOnFire() && !isInWater() && hurtTime==0 && mood()==0
            && !eatingDoll() && carePose()==0 && fun()==0;
    }
    private Tensura invitation;
    private int inviteUntil;
    boolean canVisit(Tensura t){
        if(plushGoal==null || hasPlush() || fun()!=0 || !plushGoal.safe()
            || !plushRest.ready(level().getGameTime()) || tickCount<inviteUntil
            || !Homes.inside(this,t.position()))return false;
        if(hasLineOfSight(t))return true;
        var path=getNavigation().createPath(t,0);
        return path!=null && path.canReach();
    }
    void invite(Tensura t){invitation=t;inviteUntil=tickCount+30;}
    private final class PlushGoal extends Goal {
        private Tensura target;
        private int plan, deadline, route;
        private boolean started,laugh;
        PlushGoal(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        private boolean safe(){
            return isAlive() && !isNoAi() && !isLeashed() && !isVehicle() && !isPassenger()
                && !armed() && !carryingBaby() && !mischief() && !isOrderedToSit() && !seated()
                && !sleepingDoll() && !homeBedtime() && !Homes.recalling(MamaAnon.this)
                && !begging() && !eatingDoll() && carePose()==0 && patTicks==0 && mood()==0
                && !voice.apologizing() && !voice.crying() && hurtTime==0 && !isOnFire() && !isInWater()
                && (Homes.local(MamaAnon.this) || getOwner()==null || distanceToSqr(getOwner())<64);
        }
        public boolean canUse(){
            boolean press=getTags().contains("mama_press");
            boolean forced=press || getTags().contains("mama_hug");
            if(!forced && (invitation==null || tickCount>=inviteUntil || !plushRest.ready(level().getGameTime()))){
                invitation=null;return false;
            }
            if(hasPlush() || fun()!=0 || !safe())return false;
            if(forced){
                int r=PlayCooldown.RANGE_BLOCKS;
                target=level().getEntitiesOfClass(Tensura.class,getBoundingBox().inflate(r,3,r),
                    t->t.freeForMama(true) && distanceToSqr(t)<=PlayCooldown.RANGE_SQ && hasLineOfSight(t)
                        && Homes.inside(MamaAnon.this,t.position()))
                    .stream().min(java.util.Comparator.comparingDouble(t->distanceToSqr(t))).orElse(null);
            }else{
                target=invitation;
                if(target.isRemoved() || target.level()!=level() || distanceToSqr(target)>PlayCooldown.RANGE_SQ
                    || !target.freeForMama(false) || !Homes.inside(MamaAnon.this,target.position()))return false;
            }
            plan=forced?(press?DRUM:SNUGGLE):(random.nextBoolean()?SNUGGLE:DRUM);
            return target!=null;
        }
        public void start(){
            removeTag(plan==DRUM?"mama_press":"mama_hug");
            invitation=null;inviteUntil=0;
            linkPlush(target);target.reserveMama(MamaAnon.this);
            started=laugh=false;deadline=tickCount+PlayCooldown.APPROACH;route=0;
        }
        public boolean requiresUpdateEveryTick(){return true;}
        public boolean canContinueToUse(){
            return target!=null && tickCount<deadline && safe() && withPlush(target)
                && target.stillWithMama(MamaAnon.this) && (!started || hasLineOfSight(target))
                && (!started || (fun()==plan && distanceToSqr(target)<1.6 && onGround()));
        }
        public void tick(){
            if(target==null)return;
            getLookControl().setLookAt(target,50,30);
            if(!started && (!hasLineOfSight(target) || distanceToSqr(target)>1.1 || Math.abs(target.getY()-getY())>.2)){
                if(tickCount>=route){
                    route=tickCount+6;
                    getNavigation().moveTo(target,1);
                    if(getNavigation().isDone() && distanceToSqr(target)<3)
                        getMoveControl().setWantedPosition(target.getX(),target.getY(),target.getZ(),.7);
                }
                return;
            }
            if(!onGround())return;
            getNavigation().stop();
            float yaw=careYaw(target.getX()-getX(),target.getZ()-getZ(),yBodyRot);
            setYRot(yaw);setYBodyRot(yaw);setYHeadRot(yaw);
            target.alignPlush(plan==SNUGGLE?yaw:yaw+180);
            if(!started){
                started=true;act(plan);
                deadline=tickCount+(plan==SNUGGLE?PlushMotion.HUG:PlushMotion.INTRO+MamaVoice.LENGTH[MamaVoice.PLAY]+2);
            }
            if(plan==DRUM && !laugh && elapsed(0)>=PlushMotion.INTRO){
                laugh=true;voice.leisure(MamaVoice.PLAY);
            }
        }
        public void stop(){
            if(target==null)return;
            if(laugh)voice.endLeisure();
            if(started && fun()==plan)act(0);
            unlinkPlush(target);target.releaseMama(MamaAnon.this,started);
            if(started)plushRest.rest(level().getGameTime(),random.nextInt(PlayCooldown.RANGE+1));
            target=null;started=laugh=false;getNavigation().stop();
        }
    }
    static final int PRANK=8;
    private String prankResult="none";
    private long prankAfter;
    private boolean prankNext;
    private int pendingPrank;
    private PrankGoal prank;
    // Reserve the whole event, including the gap before the selector starts the goal.
    boolean mischief(){return tickCount<pendingPrank || fun()==PRANK || prank!=null && prank.running;}
    private boolean prankSafe(){
        return isAlive() && !armed() && !carryingBaby() && !isPassenger() && !isLeashed()
            && !seated() && !sleepingDoll() && !eatingDoll()
            && !voice.crying() && !voice.apologizing() && !isOnFire() && !isInWater() && hurtTime==0
            && mood()==0 && (Homes.local(MamaAnon.this) || !isTame() || getOwner()!=null && distanceToSqr(getOwner())<=144);
    }
    private boolean prankReady(){
        return prankSafe() && patTicks==0 && carePose()==0;
    }
    private void considerPrank(boolean full){
        if(!prankReady() || fun()!=0 || !Mischief.enabled(this) || fear.dangerNow())return;
        if(!prankNext && (level().getGameTime()<prankAfter || random.nextInt(100)>=(full?20:10)))return;
        prankNext=false;pendingPrank=tickCount+10;entityData.set(WANT,-1);
    }
    private final class PrankGoal extends Goal{
        boolean running;
        int phase,until,deadline,broken,warningEnd,reachAt;
        BlockPos target;
        net.minecraft.world.level.block.state.BlockState expected;
        PrankGoal(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK,Flag.JUMP));}
        public boolean requiresUpdateEveryTick(){return true;}
        public boolean canUse(){
            return tickCount<pendingPrank && prankReady() && fun()==0 && treasure().isEmpty() && Mischief.enabled(MamaAnon.this);
        }
        public boolean canContinueToUse(){return running && prankSafe() && Mischief.enabled(MamaAnon.this);}
        @Override public boolean isInterruptable(){return !running || !prankSafe();}
        public void start(){
            obstacle="intro";prankResult="running";sites.clear();skip.clear();origin=null;running=true;warningEnd=0;pendingPrank=0;broken=0;target=null;
            prankAfter=level().getGameTime()+6000;entityData.set(WANT,-1);
            getNavigation().stop();act(PRANK);clip(1,MamaVoice.GIGGLE);
        }
        void clip(int stage,int id){
            phase=stage;until=tickCount+MamaVoice.LENGTH[id]+2;voice.leisure(id);
        }
        private final java.util.ArrayList<BlockPos> sites=new java.util.ArrayList<>();
        private final java.util.Map<BlockPos,Integer> skip=new java.util.HashMap<>();
        private Vec3 origin;
        private int nextRoute,seekUntil,lastProgress;
        private double bestRange;
        private boolean moved(){
            return origin==null || PrankSpacing.moved(origin.x,origin.z,getX(),getZ());
        }
        private boolean fresh(BlockPos p){
            for(BlockPos site:sites)
                if(!PrankSpacing.fresh(site.getX(),site.getZ(),p.getX(),p.getZ()))return false;
            return skip.getOrDefault(p,0)<=tickCount;
        }
        private boolean safeRange(BlockPos p){
            if(Homes.local(MamaAnon.this))return Homes.inside(MamaAnon.this,Vec3.atCenterOf(p));
            return getOwner()==null || p.distToCenterSqr(getOwner().position())<100;
        }
        private BlockPos stand;
        private String obstacle;
        private boolean walkable(BlockPos p){
            if(!safeRange(p) || !level().hasChunkAt(p) || !level().getWorldBorder().isWithinBounds(p))return false;
            if(origin!=null && !PrankSpacing.moved(origin.x,origin.z,p.getX()+.5,p.getZ()+.5))return false;
            var floor=p.below();
            return level().getBlockState(floor).isFaceSturdy(level(),floor,net.minecraft.core.Direction.UP)
                && level().getFluidState(p).isEmpty() && level().getFluidState(p.above()).isEmpty()
                && level().getBlockState(p).getCollisionShape(level(),p).isEmpty()
                && level().getBlockState(p.above()).getCollisionShape(level(),p.above()).isEmpty();
        }
        private void stroll(){
            nextRoute=tickCount+16;
            getNavigation().stop();
            java.util.List<BlockPos> choices=new java.util.ArrayList<>();
            for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){
                if(x*x+z*z==0 || x*x+z*z>25)continue;
                for(int dy:new int[]{0,1,-1}){
                    var p=blockPosition().offset(x,dy,z);
                    if(walkable(p)){choices.add(p);break;}
                }
            }
            java.util.Collections.shuffle(choices,new java.util.Random(random.nextLong()));
            choices.sort(java.util.Comparator.comparingInt(p->p.distToCenterSqr(position())>=9?0:1));
            for(int i=0;i<choices.size();i+=12){
                var group=new java.util.HashSet<>(choices.subList(i,Math.min(i+12,choices.size())));
                var path=getNavigation().createPath(group,0);
                if(path!=null && path.canReach() && getNavigation().moveTo(path,.87))return;
            }
            if(!choices.isEmpty())obstacle="no_walk_path";
        }
        private void relocate(int delay){
            phase=5;until=tickCount+delay;stroll();
        }
        private void retry(){
            if(target!=null)skip.put(target,tickCount+55);
            target=null;reachAt=0;obstacle="route_or_block_changed";
            getNavigation().stop();phase=5;until=tickCount+2;nextRoute=until;
        }
        private void select(BlockPos block,BlockPos foot){
            target=block;stand=foot;expected=level().getBlockState(block);
            reachAt=0;phase=3;until=tickCount+140;nextRoute=tickCount+12;
            bestRange=Double.MAX_VALUE;lastProgress=tickCount;
            obstacle="approaching";
        }
        void search(){
            if(broken>=3 || tickCount+162>deadline || tickCount>=seekUntil){stop();return;}
            if(!moved()){obstacle="not_enough_space_to_move";relocate(20);return;}
            getNavigation().stop();
            target=null;
            var candidates=new java.util.ArrayList<BlockPos>();
            for(BlockPos p:BlockPos.betweenClosed(blockPosition().offset(-8,-1,-8),blockPosition().offset(8,2,8))){
                if(p.distToCenterSqr(position())>72 || !fresh(p) || !level().hasChunkAt(p))continue;
                var state=level().getBlockState(p);
                if(state.isAir() || !safeRange(p) || !Mischief.allowed(MamaAnon.this,p,state))continue;
                candidates.add(p.immutable());
            }
            candidates.sort(java.util.Comparator.comparingDouble(p->p.distToCenterSqr(position())));
            var options=new java.util.LinkedHashMap<BlockPos,BlockPos>();
            for(var p:candidates){
                if(p.distToCenterSqr(position())<=3.24 && Mischief.visible(MamaAnon.this,p)){
                    select(p,blockPosition());return;
                }
                for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)for(int dy:new int[]{0,-1,1}){
                    var foot=p.offset(dx,dy,dz);
                    if(options.containsKey(foot) || foot.equals(blockPosition()) || !walkable(foot))continue;
                    if(dy>0 && Mischief.MATERIAL.contains(level().getBlockState(p).getBlock()))continue;
                    var feet=Vec3.atBottomCenterOf(foot);
                    if(p.distToCenterSqr(feet)>3.24 || !Mischief.visibleFrom(MamaAnon.this,p,feet.add(0,getEyeHeight(),0)))continue;
                    options.put(foot,p);
                }
                if(options.size()>=64)break;
            }
            if(!options.isEmpty()){
                var path=getNavigation().createPath(new java.util.HashSet<>(options.keySet()),0);
                if(path!=null && path.canReach() && options.containsKey(path.getTarget()) && getNavigation().moveTo(path,1.08)){
                    select(options.get(path.getTarget()),path.getTarget());return;
                }
            }
            obstacle=candidates.isEmpty()?"no_allowed_blocks":options.isEmpty()?"no_standing_space":"no_reachable_path";
            relocate(24);
        }
        void face(){
            var v=Vec3.atCenterOf(target);
            getLookControl().setLookAt(v.x,v.y,v.z,40,30);
            yBodyRot=careYaw(v.x-getX(),v.z-getZ(),yBodyRot);
        }
        public void tick(){
            if(!running)return;
            if(phase==3){
                if(tickCount+162>deadline || tickCount>=seekUntil){stop();return;}
                if(tickCount>=until || level().getBlockState(target)!=expected || !safeRange(target)){retry();return;}
                face();
                double range=target.distToCenterSqr(position());
                double remaining=stand.distToCenterSqr(position());
                if(range>3.24 || !moved() || !Mischief.visible(MamaAnon.this,target)){
                    reachAt=0;
                    if(remaining<bestRange-.12){bestRange=remaining;lastProgress=tickCount;}
                    if(tickCount-lastProgress>=48){retry();return;}
                    if(tickCount>=nextRoute && (getNavigation().isDone() || tickCount-lastProgress>=16)){
                        nextRoute=tickCount+12;
                        getNavigation().stop();
                        var path=getNavigation().createPath(stand,0);
                        if(path==null || !path.canReach() || !getNavigation().moveTo(path,1.08))retry();
                    }
                    return;
                }
                lastProgress=tickCount;
                getNavigation().stop();
                if(reachAt==0)reachAt=tickCount+(broken==0?20:0);
                if(tickCount<reachAt)return;
                var m=MamaAnon.this;
                if(level().getBlockState(target)!=expected || !Mischief.enabled(m) || !Mischief.allowed(m,target,expected)
                    || !Mischief.visible(m,target) || !net.neoforged.neoforge.event.EventHooks.onEntityDestroyBlock(m,target,expected)
                    || level().getBlockState(target)!=expected || !level().destroyBlock(target,false,m)){retry();return;}
                sites.add(target);
                broken++;entityData.set(TREASURE,new ItemStack(expected.getBlock()));
                if(tickCount<warningEnd){phase=6;until=warningEnd;}
                else playBlock();
                return;
            }
            if(phase==5 && tickCount<until && tickCount>=nextRoute && (!moved() || getNavigation().isDone() && until-tickCount>26)){
                if(getNavigation().isDone() || horizontalCollision)stroll();
            }
            if(tickCount<until)return;
            if(phase==1){
                clip(2,MamaVoice.WARNING);
                warningEnd=until;
                deadline=tickCount+1200;seekUntil=tickCount+200;
                search();
            }else if(phase==6)playBlock();

            else if(phase==4){
                toss();
                if(!treasure().isEmpty() || broken>=3){stop();return;}
                act(PRANK);
                origin=position();seekUntil=tickCount+260;
                relocate(79+random.nextInt(21));
            }else if(phase==5)search();
        }
        void playBlock(){act(TOY);clip(4,MamaVoice.PLAY);}
        public void stop(){
            if(!running)return;
            String reason=broken>=3?"complete":!Mischief.enabled(MamaAnon.this)?"griefing_disabled":
                hurtTime>0?"hurt":mood()!=0?"fear":isInWater()?"water":!prankSafe()?"conditions_changed":obstacle;
            prankResult=reason+" count="+broken+" phase="+phase;
            com.mojang.logging.LogUtils.getLogger().info("[DollUniverse] Prank ended: {} at {}",prankResult,blockPosition());
            running=false;target=null;voice.endPrank();act(0);toss();getNavigation().stop();
        }
    }
    static final int TOY=1,GIFT=2,OFFER=3,GROOM=4,PET=5,LIFT=6,SNACK=7;
    private static final EntityDataAccessor<Integer> FUN=SynchedEntityData.defineId(MamaAnon.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START=SynchedEntityData.defineId(MamaAnon.class,EntityDataSerializers.LONG);
    private static final EntityDataAccessor<ItemStack> TREASURE=SynchedEntityData.defineId(MamaAnon.class,EntityDataSerializers.ITEM_STACK);
    int fun(){return entityData.get(FUN);}
    float elapsed(float partial){return Math.max(0,level().getGameTime()-entityData.get(START)+partial);}
    ItemStack treasure(){return entityData.get(TREASURE);}
    private void act(int id){
        entityData.set(START,level().getGameTime());entityData.set(FUN,id);
    }
    private void toss(){
        if(treasure().isEmpty())return;
        var dir=net.minecraft.world.phys.Vec3.directionFromRotation(0,yBodyRot);
        if(prank!=null && prank.running){
            BabyAnon nearest=null;double best=36;
            for(BabyAnon b:level().getEntitiesOfClass(BabyAnon.class,getBoundingBox().inflate(6))){
                if(b.bondedTo(this) && !b.isOrderedToSit() && !b.playing() && b.isAlive() && hasLineOfSight(b) && distanceToSqr(b)<best){
                    nearest=b;best=distanceToSqr(b);
                }
            }
            if(nearest!=null)dir=new Vec3(nearest.getX()-getX(),0,nearest.getZ()-getZ()).normalize();
        }
        var it=new ItemEntity(level(),getX(),getY()+.50,getZ(),treasure().copy(),dir.x*.15,.14,dir.z*.15);
        it.setPickUpDelay(8);
        if(prank!=null && prank.running)it.getPersistentData().putBoolean(Mischief.NEW,true);
        else it.getPersistentData().putLong("DollRestUntil",level().getGameTime()+600);
        if(level().addFreshEntity(it))entityData.set(TREASURE,ItemStack.EMPTY);
    }
    private int returnUntil;
    private boolean chooseGift(){
        return getOwner() instanceof Player p && Homes.inside(this,p.position()) && distanceToSqr(p)<144 && random.nextBoolean();
    }
    private boolean chasingSnack;
    private boolean receiving(Player p, InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND || p.isShiftKeyDown() || !isOwnedBy(p) ||
            fun()!=OFFER || treasure().isEmpty() || !isAlive() || !p.isAlive() ||
            distanceToSqr(p)>9 || elapsed(0)>=160 || mood()!=0 || !hasLineOfSight(p))return false;
        if(level() instanceof ServerLevel server){
            ItemStack gift=treasure().copy();
            entityData.set(TREASURE,ItemStack.EMPTY);
            act(0);
            p.getInventory().placeItemBackInInventory(gift);
            server.sendParticles(ParticleTypes.HEART,getX(),getY()+1.2,getZ(),3,.12,.05,.12,.01);
        }
        return true;
    }
    private class Leisure extends Goal {
        int scan,nextGame,nextBrush,nextToy,end,repath,plan;
        ItemEntity item;
        BabyAnon kid;
        final boolean snacks;
        Leisure(boolean snacks){this.snacks=snacks;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        boolean idle(){
            return !mischief() && !voice.apologizing() && !armed() && !carryingBaby() && isAlive() && !isPassenger() && !isLeashed() && !seated() && !isOrderedToSit()
                && !sleepingDoll() && !eatingDoll() && (snacks || !begging()) && hurtTime==0 && !voice.crying()
                && !isInWater() && !isOnFire() && patTicks==0 && mood()==0 && carePose()==0
                && (Homes.local(MamaAnon.this) || !isTame() || getOwner()!=null && getOwner().isAlive() && distanceToSqr(getOwner())<(snacks?100:36));
        }
        boolean eligible(ItemEntity it){
            return it!=null && it.isAlive() && it.onGround() && !it.hasPickUpDelay() && it.getTarget()==null
                && !it.isInWater() && !it.isOnFire() && !it.getItem().isEmpty() && distanceToSqr(it)<(snacks?64:36)
                && !it.getPersistentData().getBoolean(Mischief.NEW) && !it.getPersistentData().getBoolean(Mischief.USED) && it.getPersistentData().getLong("DollRestUntil")<=level().getGameTime()
                && (Homes.local(MamaAnon.this) || !isTame() || getOwner()!=null && it.distanceToSqr(getOwner())<(snacks?81:30)) && hasLineOfSight(it);
        }
        boolean choose(){
            double best=100;
            for(ItemEntity it:level().getEntitiesOfClass(ItemEntity.class,getBoundingBox().inflate(snacks?8:5,2,snacks?8:5))){
                if(!eligible(it))continue;
                boolean snack=it.getItem().is(DollUniverse.SANDWICH.get());
                if(snack!=snacks || (!snacks && (tickCount<nextToy || getHealth()<getMaxHealth()*.5f)))continue;
                double score=distanceToSqr(it)+(snack?0:40);
                if(score<best){best=score;item=it;plan=snack?SNACK:TOY;}
            }
            return item!=null;
        }
        public boolean canUse(){
            if(tickCount<scan || !idle() || !treasure().isEmpty())return false;
            if(snacks && (cooldown>32 || fun()==PET || fun()==LIFT || fun()==GROOM))return false;
            scan=tickCount+(snacks?5:10+random.nextInt(8));
            kid=null;item=null;
            if(nextGame==0){nextGame=tickCount+260+random.nextInt(360);nextBrush=tickCount+540+random.nextInt(620);}
            if(choose())return true;
            if(snacks)return false;
            if(getHealth()<getMaxHealth()*.5f || nearbyCry())return false;
            if(tickCount>=nextGame){
                nextGame=tickCount+80;
                int count=0;
                for(BabyAnon b:level().getEntitiesOfClass(BabyAnon.class,getBoundingBox().inflate(4))){
                    if(b.freeForFamily(MamaAnon.this) && distanceToSqr(b)<16 && hasLineOfSight(b)
                        && random.nextInt(++count)==0)kid=b;
                }
                if(kid!=null){plan=random.nextBoolean()?PET:LIFT;return true;}
            }
            if(tickCount>=nextBrush && onGround()){plan=GROOM;return true;}
            return false;
        }
        public void start(){
            if(mischief()){end=0;return;}
            end=tickCount+110;repath=0;
            if(snacks){chasingSnack=true;entityData.set(WANT,-1);}
            if(plan==GROOM){
                getNavigation().stop();act(GROOM);end=tickCount+72;
                nextBrush=tickCount+1200+random.nextInt(1200);
            }
        }
        public boolean requiresUpdateEveryTick(){return true;}
        public boolean canContinueToUse(){
            if(tickCount>=end || !idle())return false;
            if(fun()==GIFT || fun()==OFFER)return !treasure().isEmpty() &&
                getOwner() instanceof net.minecraft.server.level.ServerPlayer owner && Homes.inside(MamaAnon.this,owner.position()) && distanceToSqr(owner)<196 && (fun()!=OFFER || distanceToSqr(owner)<=9);
            if(fun()==PET || fun()==LIFT)return kid!=null && hasLineOfSight(kid) && kid.stillPlayingWith(MamaAnon.this) && distanceToSqr(kid)<1.5;
            if(fun()!=0)return true;
            return kid!=null?kid.freeForFamily(MamaAnon.this):eligible(item);
        }
        void approach(Entity target,double speed){
            getLookControl().setLookAt(target,45,35);
            if(tickCount>=repath){
                repath=tickCount+9;
                getNavigation().moveTo(target,speed);
            }
        }
        void face(Entity target){
            float yaw=careYaw(target.getX()-getX(),target.getZ()-getZ(),yBodyRot);
            setYRot(yaw);setYBodyRot(yaw);setYHeadRot(yaw);
        }
        public void tick(){
            if(!canContinueToUse())return;
            if(fun()==GROOM || fun()==TOY)return;
            if(fun()==GIFT || fun()==OFFER){
                if(!(getOwner() instanceof net.minecraft.server.level.ServerPlayer owner))return;
                if(fun()!=OFFER && (distanceToSqr(owner)>5.76 || !hasLineOfSight(owner))){
                    approach(owner,1.08);return;
                }
                face(owner);getNavigation().stop();
                if(fun()!=OFFER){
                    act(OFFER);end=tickCount+160;
                    voice.leisure(MamaVoice.GIFT);
                }
                return;
            }
            if(kid!=null){
                if(fun()==0 && (distanceToSqr(kid)>.81 || !hasLineOfSight(kid))){
                    if(distanceToSqr(kid)<1.65 && hasLineOfSight(kid) && Math.abs(kid.getY()-getY())<.2){
                        getNavigation().stop();
                        getMoveControl().setWantedPosition(kid.getX(),kid.getY(),kid.getZ(),.35);
                    }else approach(kid,.86);
                    return;
                }
                getNavigation().stop();faceChild(kid);kid.waitForMom();
                if(onGround())setDeltaMovement(0,getDeltaMovement().y,0);
                if(fun()!=0)return;
                if(plan==LIFT && (!kid.clearForLift() || Math.abs(kid.getY()-getY())>.15))plan=PET;
                entityData.set(FUN_CHILD,kid.getId());act(plan);
                nextGame=tickCount+600+random.nextInt(700);
                if(plan==PET){
                    kid.patDoll((ServerLevel)level());end=tickCount+32;
                }else{
                    kid.liftBy(MamaAnon.this);end=tickCount+62;
                    level().broadcastEntityEvent(kid,(byte)70);
                }
                return;
            }
            if(!eligible(item))return;
            if(distanceToSqr(item)>(snacks?1.44:1.0)){approach(item,snacks?1.28:.94);return;}
            getNavigation().stop();
            ItemStack rest=item.getItem().copy();
            if(rest.is(DollUniverse.SANDWICH.get())!=(plan==SNACK)){end=0;return;}
            ItemStack one=rest.split(1);
            if(rest.isEmpty())item.discard();
            else{item.setItem(rest);item.getPersistentData().putLong("DollRestUntil",level().getGameTime()+120);}
            item=null;
            if(plan==SNACK){
                entityData.set(MEAL,one);mealTicks=60;voice.meal(false,true);end=0;return;
            }
            entityData.set(TREASURE,one);
            boolean give=chooseGift();repath=0;
            act(give?GIFT:TOY);
            end=tickCount+(give?160:MamaVoice.LENGTH[MamaVoice.PLAY]);
            if(!give)voice.leisure(MamaVoice.PLAY);
            nextToy=end+40+random.nextInt(41);
        }
        public void stop(){
            if(snacks){chasingSnack=false;item=null;getNavigation().stop();scan=tickCount+5;return;}
            if(prank!=null && prank.running){kid=null;item=null;return;}
            if(fun()==GIFT || fun()==OFFER)returnUntil=tickCount+100;
            if(fun()==TOY || fun()==OFFER)voice.endLeisure();
            if(kid!=null)kid.finishLift(MamaAnon.this);
            entityData.set(FUN_CHILD,-1);
            kid=null;item=null;act(0);toss();getNavigation().stop();scan=tickCount+12;
        }
    }
    private static final EntityDataAccessor<Integer> FUN_CHILD=SynchedEntityData.defineId(MamaAnon.class,EntityDataSerializers.INT);
    BabyAnon funChild(){
        int id=entityData.get(FUN_CHILD);
        return id>=0 && level().getEntity(id) instanceof BabyAnon b?b:null;
    }
    float liftAmount(float partial){
        if(fun()!=LIFT)return 0;
        double t=elapsed(partial);
        double v=Math.clamp(Math.min(t,60-t)/15.0,0,1);
        return (float)(v*v*(3-2*v)*(.94+.06*Math.cos((t-21)*Math.PI/10)));
    }
    static final int NURSE=9;
    private long nextBall;
    private boolean forceBall;
    private class NestCare extends Goal {
        private Homes.Nest nest;
        private final GoHome.Route route=new GoHome.Route();
        private int slot,scan,end,stroke,nextPath;
        private boolean laying;
        NestCare(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        private boolean free(){
            return isAlive() && !isPassenger() && !isLeashed() && !seated() && !sleepingDoll() && !armed()
                && !carryingBaby() && !eatingDoll() && !begging() && !mischief() && !voice.apologizing()
                && !voice.crying() && patTicks==0 && carePose()==0 && mood()==0 && hurtTime==0
                && !isInWater() && !isOnFire() && !GoHome.night(MamaAnon.this)
                && Homes.local(MamaAnon.this) && !Homes.recalling(MamaAnon.this);
        }
        public boolean canUse(){
            if(tickCount<scan || fun()!=0 || !free())return false;
            scan=tickCount+40;
            nest=Homes.get(MamaAnon.this);
            if(nest==null || !nest.here(MamaAnon.this) || !getUUID().equals(nest.ids[0])
                || !level().hasChunkAt(nest.pos) || fear.dangerNow())return false;
            int vacant=nest.vacancy();
            long now=level().getGameTime();
            if(vacant>0 && (forceBall || now>=nextBall)){
                if(nextBall==0 && !forceBall)nextBall=now+1200;
                else{
                    nextBall=now+1200;
                    if(forceBall || random.nextInt(20)==0){slot=vacant;laying=true;return true;}
                }
            }
            if(random.nextInt(15)!=0)return false;
            int start=random.nextInt(3);
            for(int k=0;k<3;k++){
                slot=1+(start+k)%3;
                if(nest.eggs[slot]!=0){laying=false;return true;}
            }
            return false;
        }
        public void start(){end=tickCount+600;stroke=nextPath=0;route.reset();}
        public boolean requiresUpdateEveryTick(){return true;}
        public boolean canContinueToUse(){
            return tickCount<end && free() && (fun()==0 || fun()==NURSE)
                && Homes.get(MamaAnon.this)==nest && getUUID().equals(nest.ids[0])
                && (laying?!nest.taken(slot):nest.eggs[slot]>0);
        }
        public void tick(){
            if(!canContinueToUse())return;
            var w=(ServerLevel)level();
            BlockPos pad=nest.pad(slot);
            Vec3 ball=Vec3.atBottomCenterOf(pad).add(0,.52,0);
            Vec3 stand=nest.spot(getUUID()).relative(nest.front.getClockWise(),(slot-2)*.54);
            if(!w.hasChunkAt(pad)||GoHome.unsafe(MamaAnon.this,ball)){end=0;return;}
            if(distanceToSqr(stand)>.36 || distanceToSqr(ball)>2.1){
                if(stroke>0){end=0;return;}
                if(tickCount>=nextPath){
                    nextPath=tickCount+10;
                    route.walk(MamaAnon.this,stand,1.0);
                }
                return;
            }
            getNavigation().stop();
            float yaw=careYaw(ball.x-getX(),ball.z-getZ(),yBodyRot);
            setYRot(yaw);setYHeadRot(yaw);setYBodyRot(yaw);
            getLookControl().setLookAt(ball.x,ball.y,ball.z,40,35);
            if(++stroke==1)act(NURSE);
            if(laying && stroke==26){
                if(!CottonNest.placeBall(w,nest,slot)){end=0;return;}
                laying=false;forceBall=false;nextBall=w.getGameTime()+72000;
                CottonNest.hearts(w,pad,5);
            }
            if(!laying && (stroke==34 || stroke==53))CottonNest.hearts(w,pad,2);
            if(stroke>=68)end=0;
        }
        public void stop(){
            if(fun()==NURSE)act(0);
            getNavigation().stop();scan=tickCount+400;nest=null;
        }
    }
    private class CareGoal extends Goal {
        private BabyAnon child;
        private int scan,deadline,pathAt,touch,restUntil;
        private boolean watching;
        CareGoal(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        private boolean ready(){
            if(mood()==FearGoal.FLEE || voice.crying() || hurtTime>0 || fear.panicking())return false;
            if(Homes.recalling(MamaAnon.this) && !Homes.arrived(MamaAnon.this))return false;
            return !mischief() && !voice.apologizing() && !armed() && !carryingBaby() && isAlive() && !isPassenger() && (!seated() || Homes.recalling(MamaAnon.this)) && !sleepingDoll() && !eatingDoll()
                && patTicks==0 && !isInWater() && !isOnFire();
        }
        private boolean feed(BabyAnon b){return !bottles.isEmpty() && b.needsMilk();}
        public boolean canUse(){
            if(tickCount<scan || !voice.canSpeakCare() || !ready())return false;
            scan=tickCount+8;
            child=null;
            double best=Double.MAX_VALUE;
            for(BabyAnon b:level().getEntitiesOfClass(BabyAnon.class,getBoundingBox().inflate(10))){
                double dist=distanceToSqr(b);
                if(Homes.recalling(b) && !Homes.arrived(b))continue;
                if(dist>100 || !b.canBeCaredFor(MamaAnon.this) || !hasLineOfSight(b))continue;
                boolean sad=b.needsPat();
                if(!sad && !feed(b))continue;
                double score=dist+(sad?0:101);
                if(score<best){best=score;child=b;}
            }
            return child!=null && !fear.dangerNow() && !child.dangerNow();
        }
        public boolean requiresUpdateEveryTick(){return true;}
        public void start(){
            entityData.set(CARE_CHILD,child.getId());
            deadline=tickCount+240; touch=restUntil=pathAt=0; watching=false;
            entityData.set(WANT,-1);
            getNavigation().stop();
        }
        public boolean canContinueToUse(){
            if(!ready() || child==null || (Homes.recalling(child) && !Homes.arrived(child)) || !child.canBeCaredFor(MamaAnon.this)
                || tickCount>=deadline || distanceToSqr(child)>144)return false;
            if(watching)return child.milkState()==BabyAnon.DRINK;
            return child.milkState()!=BabyAnon.DRINK && (tickCount<restUntil || child.needsPat() || feed(child));
        }
        public void stop(){
            entityData.set(CARE_CHILD,-1);
            child=null;pose(0);getNavigation().stop();scan=tickCount+10;
        }
        public void tick(){
            if(!canContinueToUse())return;
            getLookControl().setLookAt(child,90,45);
            double dist=distanceToSqr(child);
            double reach=Homes.recalling(MamaAnon.this) && Homes.arrived(child)?1.65:(carePose()==0 ? .90 : 1.02);
            if(dist>reach*reach || !hasLineOfSight(child)){
                if(dist<1.8 && Math.abs(getY()-child.getY())<.25 && hasLineOfSight(child)
                    && level().getBlockState(blockPosition().below()).isSolidRender(level(),blockPosition().below())
                    && level().getBlockState(child.blockPosition().below()).isSolidRender(level(),child.blockPosition().below())){
                    getNavigation().stop();
                    getMoveControl().setWantedPosition(child.getX(),child.getY(),child.getZ(),.35);
                    return;
                }
                pose(0);touch=0;
                if(tickCount>=pathAt){
                    pathAt=tickCount+8;
                    getNavigation().moveTo(child,1.1);
                }
                return;
            }
            getNavigation().stop();
            if(onGround() && hurtTime==0){
                getMoveControl().setWantedPosition(getX(),getY(),getZ(),0);
                setDeltaMovement(0,getDeltaMovement().y,0);
            }
            faceChild(child);
            if(watching){pose(2);return;}
            if(tickCount<restUntil){if(child.hurtTime>0){deadline=0;pose(0);return;}child.waitForMom();return;}
            if(child.hurtTime>0){touch=0;pose(0);return;}
            if(!voice.canSpeakCare())return;
            if(child.needsPat()){
                child.waitForMom();
                pose(child.crawling() || child.isInSittingPose()?3:1);
                if(++touch>=7){
                    if(fear.dangerNow() || child.dangerNow()){deadline=0;return;}
                    child.patDoll((ServerLevel)level());
                    restUntil=voice.comfort();
                    deadline=restUntil+120;
                }
            }else if(feed(child)){
                if(fear.dangerNow() || child.dangerNow()){deadline=0;return;}
                if(!child.acceptMilkFromMom())return;
                bottles.shrink(1);
                voice.feed();
                watching=true;pose(2);deadline=tickCount+90;
            }
        }
    }
    private boolean edible(ItemStack stack){
        return DollFood.safe(stack,this);
    }
    private ItemStack remainder(ItemStack food){
        if(food.is(Items.HONEY_BOTTLE)) return new ItemStack(Items.GLASS_BOTTLE);
        if(food.is(Items.MUSHROOM_STEW) || food.is(Items.RABBIT_STEW) ||
           food.is(Items.BEETROOT_SOUP) || food.is(Items.SUSPICIOUS_STEW)) return new ItemStack(Items.BOWL);
        var props=food.getFoodProperties(this);
        return props==null ? ItemStack.EMPTY : props.usingConvertsTo().map(ItemStack::copy).orElse(ItemStack.EMPTY);
    }
    boolean begging(){return entityData.get(WANT)>=0;}
    private void foodTick(ServerLevel world){
        if(cooldown>0) --cooldown;
        if(mealTicks>0){
            if(--mealTicks==0){
                boolean sandwich=sandwichMeal(),full=getHealth()>=getMaxHealth();
                float recovery=meal().is(DollUniverse.SHRIMP.get())?2f:6f;
                entityData.set(MEAL,ItemStack.EMPTY);
                cooldown=45;
                heal(recovery);
                if(sandwich)considerPrank(full);
                world.sendParticles(ParticleTypes.HEART,getX(),getY()+(seated()?1:1.2),getZ(),5,.18,.1,.18,.01);
            }
            return;
        }
        Player target=null;
        if(!mischief() && !voice.apologizing() && !armed() && !chasingSnack && fun()!=OFFER && fun()!=GIFT && fun()!=TOY && carePose()==0 && mood()==0 && !sleepingDoll() && cooldown==0 && hurtTime==0 && patTicks==0 && !isInWater() && !isOnFire()){
            double best=64;
            for(Player p:world.players()){
                double dist=distanceToSqr(p);
                if((!Homes.recalling(this) || Homes.sheltered(this)) && !(Homes.local(this) && GoHome.night(this)) && Homes.inside(this,p.position()) && dist<best && p.isAlive() && !p.isSpectator() && (!isTame() || isOwnedBy(p))
                    && p.isHolding(DollUniverse.SANDWICH.get()) && hasLineOfSight(p)){
                    best=dist;target=p;
                }
            }
        }
        if(target==null && begging() && !seated())getNavigation().stop();
        entityData.set(WANT,target==null?-1:target.getId());
        if(target!=null && seated())getLookControl().setLookAt(target,30,20);
    }
    private ItemStack interruptedMeal=ItemStack.EMPTY;
    private void interruptForPanic(){
        pendingPrank=0;
        if(prank!=null && prank.running)prank.stop();
        wakeDoll();sit(false);patTicks=0;opponent=null;watching=null;
        entityData.set(WANT,-1);
        if(eatingDoll()){
            interruptedMeal=meal();
            entityData.set(MEAL,ItemStack.EMPTY);
        }
        // A frightened mother keeps her passengers.
    }
    void familyWorry(){if(!armed() && !fear.panicking())fear.worryForFamily();}
    void gatherFamily(boolean worried){
        if(armed())return;
        if(!fear.panicking()){
            fear.rememberSit();
            interruptForPanic();
            if(worried)fear.worryForFamily();
        }
    }
    void cancelSitRestore(){if(fear!=null)fear.cancelSitRestore();}
    void thunder(){
        if(armed())return;
        fear.rememberSit();
        interruptForPanic();
        voice.thunder();
        fear.panic(MamaVoice.LENGTH[MamaVoice.CRY],null,true);
    }
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source,float amount){
        float before=getHealth()+getAbsorptionAmount();
        boolean hit=super.hurt(source,amount);
        if(!level().isClientSide && hit && isAlive() && before>getHealth()+getAbsorptionAmount()){
            if(fun()==DRUM && source.getEntity() instanceof Player){
                plushGoal.stop();wakeDoll();fear.shaken(null);voice.punished();return hit;
            }
            Homes.alarm(this);
            if(Homes.recalling(this))fear.rememberSit();
            if(mischief()){
                pendingPrank=0;prank.stop();fear.shaken(null);voice.punished();
                for(BabyAnon b:level().getEntitiesOfClass(BabyAnon.class,getBoundingBox().inflate(12)))
                    if(b.bondedTo(this))b.scolded();
            }
            if(armed() && (source.getEntity()!=null || source.getDirectEntity()!=null)){
                disarm(null);needsComfort=true;sit(false);interruptedMeal=ItemStack.EMPTY;mealTicks=0;entityData.set(MEAL,ItemStack.EMPTY);
                fear.shaken(source.getEntity() instanceof LivingEntity attacker?attacker:null);
            }
            if(Homes.local(this) || !isTame() && (source.getEntity()!=null || source.getDirectEntity()!=null)){
                interruptForPanic();
                fear.panic(MamaVoice.LENGTH[MamaVoice.CRY],source.getEntity()!=null?source.getEntity().position():source.getSourcePosition(),false);
            }
            wakeDoll();voice.hurt();
        }
        return hit;
    }
    private int tears;
    int patTicks;
    float pitchLook, yawLook, prevPitch, prevYaw;

    private static final EntityDataAccessor<Boolean> WORRIED=SynchedEntityData.defineId(MamaAnon.class,EntityDataSerializers.BOOLEAN);
    boolean nearbyCry(){
        Homes.Nest n=Homes.get(this);
        if(n!=null && level() instanceof ServerLevel w){
            for(int i=1;i<4;i++)if(n.ids[i]!=null && w.getEntity(n.ids[i]) instanceof BabyAnon baby
                && baby.isAlive() && baby.bondedTo(this) && baby.isCrying())return true;
            return false;
        }
        for(BabyAnon baby:level().getEntitiesOfClass(BabyAnon.class,getBoundingBox().inflate(10))){
            if(baby.isAlive() && baby.bondedTo(this) && baby.isCrying() && distanceToSqr(baby)<=100)return true;
        }
        return false;
    }
    boolean closed(){return !carryingBaby() && (sleepingDoll() || (fun()==0 && carePose()!=2 && !begging() && !eatingDoll() && patTicks==0 && blink>0 && tears==0));}
    String face(){
        if (sleepingDoll()) return "_sleep";
        if(armed())return eatingDoll()?"_eat":"_play";
        if(tears>0)return "_cry";
        if(fun()==SNUGGLE)return "_pat";
        if(fun()==DRUM)return elapsed(0)<PlushMotion.INTRO?"_care":"_play";
        if(fun()==JUGGLE || fun()==PRANK || fun()==TOY)return "_play";

        if((mood()==FearGoal.FLEE || mood()==FearGoal.UPSET) && hurtTime==0)return "_sad";
        if(entityData.get(WORRIED) && hurtTime==0 && tears==0)return "_sad";
        if(fun()==NURSE || fun()==PET || fun()==LIFT || fun()==OFFER || fun()==GROOM || carePose()==2)return "_care";
        if (patTicks>0) return "_pat";
        if (eatingDoll() && hurtTime==0) return "_eat";

        if (begging()) return "_hungry";
        return getHealth()<getMaxHealth()*.5f ? "_sad" : "";
    }
    private void updateFace(){
        if(tears>0)--tears;
        if(hurtTime>0)tears=Math.max(tears,10);
        if (sleepingDoll()) {
            prevPitch=prevYaw=pitchLook=yawLook=0;
            return;
        }
        prevPitch=pitchLook;
        prevYaw=yawLook;
        float yaw=0,pitch=0;
        double best=begging()?66:36;
        for(Player p:level().players()){
            if(begging() && p.getId()!=entityData.get(WANT))continue;
            double distance=distanceToSqr(p);
            if(distance>=best || !p.isAlive() || p.isSpectator() || p.isInvisible()) continue;
            double dx=p.getX()-getX(),dz=p.getZ()-getZ();
            float angle=net.minecraft.util.Mth.wrapDegrees((float)Math.toDegrees(Math.atan2(-dx,dz))-yBodyRot);
            if(Math.abs(angle)>100 || !hasLineOfSight(p)) continue;
            best=distance;
            yaw=net.minecraft.util.Mth.clamp(-angle,-30f,30f);
            double eye=getY()+(seated()?.62:.84);
            pitch=net.minecraft.util.Mth.clamp((float)Math.toDegrees(Math.atan2(p.getEyeY()-eye,Math.hypot(dx,dz))),-10f,18f);
        }
        if(armed()){
            yaw=net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.wrapDegrees(yBodyRot-getYHeadRot()),-40f,40f);
            pitch=net.minecraft.util.Mth.clamp(-getXRot(),-20f,20f);
        }
        if(fun()==SNUGGLE){yaw=12*(float)Math.sin(elapsed(0)*.25)*PlushMotion.lift(elapsed(0));pitch=-6;}
        if(fun()==DRUM){yaw=0;pitch=-16;}
        if(fun()==GROOM){yaw=35;pitch=-19;}
        if(fun()==TOY){yaw=0;pitch=-15;}
        if(fun()==LIFT){yaw=0;pitch=-18+liftAmount(0)*26;}
        if(carePose()!=0 || fun()==PET || fun()==NURSE){yaw=0;pitch=-18;}
        yawLook+=(yaw-yawLook)*.18f;
        pitchLook+=(pitch-pitchLook)*.18f;
    }
    @Override public boolean isFood(ItemStack stack){return false;}
    @Override public AgeableMob getBreedOffspring(ServerLevel level,AgeableMob partner){return null;}
    void sit(boolean value){
        entityData.set(SEATED,value);
        setOrderedToSit(value);
        setInSittingPose(value);
    }
    @Override protected void registerGoals(){
        goalSelector.addGoal(1,fear=new FearGoal(this,FEAR));
        goalSelector.addGoal(1,new GoHome(this));
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(2,prank=new PrankGoal());
        goalSelector.addGoal(2,new Goal(){
            {setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK,Flag.JUMP));}
            public boolean canUse(){return (seated() || eatingDoll() || patTicks>0) && !isInWater();}
            public void start(){getNavigation().stop();}
        });
        goalSelector.addGoal(0,new CareGoal());
        goalSelector.addGoal(3,new Assist());
        goalSelector.addGoal(3,new Leisure(true));
        goalSelector.addGoal(4,new Goal(){
            {setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
            public boolean canUse(){return begging() && !seated() && !eatingDoll();}
            public boolean requiresUpdateEveryTick(){return true;}
            public void tick(){
                if(level().getEntity(entityData.get(WANT)) instanceof Player p){
                    getLookControl().setLookAt(p,35,20);
                    if(distanceToSqr(p)<=2.56)getNavigation().stop();
                    else if(getNavigation().isDone() || tickCount%8==0)getNavigation().moveTo(p,1.05);
                }
            }
            public void stop(){getNavigation().stop();}
        });
        goalSelector.addGoal(4,new FollowOwnerGoal(this,1.12,6f,3f){
            public boolean canUse(){return !Homes.local(MamaAnon.this) && super.canUse();}
            public boolean canContinueToUse(){return !Homes.local(MamaAnon.this) && super.canContinueToUse();}
        });
        goalSelector.addGoal(4,new FollowOwnerGoal(this,1.1,2.5f,1.6f){
            public boolean canUse(){return !Homes.local(MamaAnon.this) && tickCount<returnUntil && super.canUse();}
            public boolean canContinueToUse(){return !Homes.local(MamaAnon.this) && tickCount<returnUntil && super.canContinueToUse();}
            public void stop(){super.stop();returnUntil=0;}
        });
        goalSelector.addGoal(5,new NestCare());
        goalSelector.addGoal(5,plushGoal=new PlushGoal());
        goalSelector.addGoal(5,new LittlePlay(this));
        goalSelector.addGoal(5,new Leisure(false));
        goalSelector.addGoal(6,new WaterAvoidingRandomStrollGoal(this,.86,55));
        goalSelector.addGoal(7,new RandomLookAroundGoal(this));
    }
    private static final byte SLASH_EVENT=-110;
    private int slashStart=-100;
    float slashTime(float partial){return tickCount-slashStart+partial;}
    private final VoiceGate patVoice=new VoiceGate(5*20);
    int patStart=-100;
    @Override public void handleEntityEvent(byte code){
        if(code==SLASH_EVENT){slashStart=tickCount;return;}
        boolean thunder=code==MamaVoice.THUNDER_CRY;
        int sound=thunder?MamaVoice.CRY:code-MamaVoice.BASE;
        if(sound>=MamaVoice.STOP && sound<MamaVoice.KEYS.length){
            if(level().isClientSide){
                if(sound==MamaVoice.CRY)tears=MamaVoice.LENGTH[sound];
                else if(sound==MamaVoice.PROUD)tears=0;
                stopVoice=voiceHandler.apply(this,thunder?MamaVoice.THUNDER_CRY:sound);
            }
            return;
        }
        if(code==71){
            patStart=tickCount;
            patTicks=32;
        } else super.handleEntityEvent(code);
    }
    private void wakeDoll(){
        entityData.set(ASLEEP,false);
        rest=0;
        getNavigation().stop();
    }
    boolean needsComfort;
    private int lastAttack,lastDefense,expire,strikeAt;
    private Player watching;
    private LivingEntity opponent;
    boolean armed(){return !getMainHandItem().isEmpty();}
    boolean showWeapon(){return armed() && !sleepingDoll() && !eatingDoll() && mood()==0;}
    // Only permanent home mode has a bedtime. A temporary family recall
    // must not cancel an armed escort on a night expedition.
    boolean homeBedtime(){
        if(!GoHome.night(this))return false;
        Homes.Nest n=Homes.get(this);
        return n!=null && n.here(this) && !n.follow.contains(getUUID());
    }
    private void standDown(){
        if(opponent!=null)getNavigation().stop();
        watching=null;opponent=null;expire=0;
    }
    static boolean melee(ItemStack stack){
        if(stack.isEmpty() || stack.getItem() instanceof ProjectileWeaponItem)return false;
        if(stack.getItem() instanceof SwordItem || stack.getItem() instanceof AxeItem ||
           stack.getItem() instanceof TridentItem || stack.getItem() instanceof MaceItem)return true;
        boolean[] damage={false};
        stack.forEachModifier(EquipmentSlot.MAINHAND,(attribute,mod)->{
            if(attribute.equals(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) && mod.amount()>0)damage[0]=true;
        });
        return damage[0];
    }
    private void watch(Player p){
        watching=p;opponent=null;
        lastAttack=p.getLastHurtMobTimestamp();lastDefense=p.getLastHurtByMobTimestamp();
    }
    private void disarm(Player owner){
        if(!armed())return;
        ItemStack item=getMainHandItem();
        setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
        opponent=null;watching=null;
        if(owner!=null){owner.setItemInHand(InteractionHand.MAIN_HAND,item);return;}
        var drop=spawnAtLocation(item);
        if(drop!=null){
            drop.setExtendedLifetime();
            drop.getPersistentData().putLong("DollRestUntil",level().getGameTime()+600);
        }
    }
    private boolean weaponClick(Player p,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND || p.isShiftKeyDown() || !isOwnedBy(p))return false;
        ItemStack held=p.getMainHandItem();
        if(armed()){
            if(held.isEmpty() && !edible(p.getOffhandItem()) && !p.getOffhandItem().is(DollUniverse.MILK.get())){
                if(!level().isClientSide)disarm(p);
                return true;
            }
            return melee(held) && !edible(held);
        }
        if(!melee(held) || edible(held))return false;
        if(!level().isClientSide){
            if(voice.apologizing()){
                p.displayClientMessage(net.minecraft.network.chat.Component.literal("先摸摸头安慰一下吧"),true);
            }else if(!isPassenger() && !sleepingDoll() && !eatingDoll()
                && fun()==0 && carePose()==0 && hurtTime==0){
                boolean scared=mood()!=FearGoal.CALM || needsComfort || fear.frightenedByThunder() || Homes.recalling(this);
                if(carryingBaby())putDownFamily();
                setItemSlot(EquipmentSlot.MAINHAND,held.split(1));
                watch(p);sit(false);patTicks=0;entityData.set(WANT,-1);
                needsComfort=false;fear.brave();getNavigation().stop();voice.proud();
                if(scared && !homeBedtime())resumeFight(p);
            }else p.displayClientMessage(net.minecraft.network.chat.Component.literal("妈妈现在腾不出手"),true);
        }
        return true;
    }
    private boolean validEnemy(LivingEntity e,Player owner){
        return e!=null && e!=this && e!=owner && e.level()==level() && e.isAlive() && canAttack(e)
            && !isAlliedTo(e) && !owner.isAlliedTo(e) && !(e instanceof BabyAnon) && !(e instanceof MamaAnon)
            && !(e instanceof TamableAnimal t && t.isOwnedBy(owner))
            && (!(e instanceof Player other) || owner.canHarmPlayer(other))
            && distanceToSqr(e)<=400 && owner.distanceToSqr(e)<=256;
    }
    // Only resume recent, owner-linked combat on a frightened hand-off.
    private void resumeFight(Player p){
        int attackAge=p.tickCount-lastAttack, defenseAge=p.tickCount-lastDefense;
        if(lastDefense>0 && defenseAge>=0 && defenseAge<=100 && validEnemy(p.getLastHurtByMob(),p))
            opponent=p.getLastHurtByMob();
        if(lastAttack>0 && attackAge>=0 && attackAge<=100 && (opponent==null || attackAge<=defenseAge)
                && validEnemy(p.getLastHurtMob(),p))opponent=p.getLastHurtMob();
        if(opponent!=null)expire=tickCount+300;
    }
    boolean assisting(){return armed() && opponent!=null && !seated() && !eatingDoll() && !sleepingDoll() && !homeBedtime();}
    private void orders(){
        if(homeBedtime() || sleepingDoll()){standDown();return;}
        if(!armed() || !(getOwner() instanceof Player p) || !Homes.inside(this,p.position()) || !p.isAlive() || p.isSpectator()){
            watching=null;opponent=null;return;
        }
        if(watching!=p)watch(p);
        if(lastDefense!=p.getLastHurtByMobTimestamp()){
            lastDefense=p.getLastHurtByMobTimestamp();
            if(validEnemy(p.getLastHurtByMob(),p)){opponent=p.getLastHurtByMob();expire=tickCount+300;}
        }
        if(lastAttack!=p.getLastHurtMobTimestamp()){
            lastAttack=p.getLastHurtMobTimestamp();
            if(validEnemy(p.getLastHurtMob(),p)){opponent=p.getLastHurtMob();expire=tickCount+300;}
        }
        if(tickCount>=expire || distanceToSqr(p)>256 || !validEnemy(opponent,p))opponent=null;
    }
    private final class Assist extends Goal {
        Assist(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        public boolean canUse(){return assisting() && !isPassenger() && !isLeashed();}
        public boolean canContinueToUse(){return canUse();}
        public boolean requiresUpdateEveryTick(){return true;}
        public void stop(){getNavigation().stop();}
        public void tick(){
            LivingEntity enemy=opponent;
            if(enemy==null || !assisting() || !enemy.isAlive())return;
            getLookControl().setLookAt(enemy,40,30);
            yBodyRot=careYaw(enemy.getX()-getX(),enemy.getZ()-getZ(),yBodyRot);
            if(distanceToSqr(enemy)>Math.pow(1.28+enemy.getBbWidth()*.5,2) || !hasLineOfSight(enemy)){
                if(tickCount%6==0 || getNavigation().isDone())getNavigation().moveTo(enemy,1.22);
                return;
            }
            getNavigation().stop();
            if(tickCount<strikeAt)return;
            strikeAt=tickCount+20;
            level().broadcastEntityEvent(MamaAnon.this,SLASH_EVENT);
            swing(InteractionHand.MAIN_HAND);
            ItemStack blade=getMainHandItem();
            if(doHurtTarget(enemy) && getMainHandItem()==blade)
                blade.hurtAndBreak(1,MamaAnon.this,EquipmentSlot.MAINHAND);
        }
    }
    boolean carryingBaby(){return getFirstPassenger() instanceof BabyAnon;}
    @Override public LivingEntity getControllingPassenger(){
        return carryingBaby()?null:super.getControllingPassenger();
    }
    @Override protected void positionRider(Entity e,Entity.MoveFunction move){
        if(!(e instanceof BabyAnon b)){super.positionRider(e,move);return;}
        var front=Vec3.directionFromRotation(0,yBodyRot);
        int index=getPassengers().indexOf(b);
        double offset=index==1?0:index==2?-.672:.46;
        double height=index==1?1.125:index==2?.1035:.33;
        move.accept(b,getX()+front.x*offset,getY()+height,getZ()+front.z*offset);
        b.setYRot(yBodyRot);b.yBodyRot=yBodyRot;b.setYHeadRot(yBodyRot);
        b.fallDistance=0;
    }
    @Override protected boolean canAddPassenger(Entity rider){
        return rider instanceof BabyAnon ? getPassengers().size()<FamilyMotion.CAPACITY
            && (!isVehicle() || carryingBaby()) : !carryingBaby() && super.canAddPassenger(rider);
    }
    boolean riderInput(BabyAnon b,Player p,InteractionHand hand){
        if(weaponClick(p,hand))return true;
        if(b.seat()!=2 || !tailInput(p,hand))return false;
        if(!level().isClientSide && !rescuing && mood()!=FearGoal.FLEE)toggleBaby(p);
        return true;
    }
    boolean tailInput(Player p,InteractionHand hand){
        return !armed() && hand==InteractionHand.MAIN_HAND && !p.isShiftKeyDown() && !p.isSpectator()
            && p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty() && isOwnedBy(p)
            && !sleepingDoll() && !seated() && !isPassenger();
    }
    private Vec3 landing(BabyAnon b){
        for(double r:new double[]{.92,1.48,2.12})
            for(int angle:new int[]{0,45,-45,90,-90,135,-135,180}){
                var dir=Vec3.directionFromRotation(0,yBodyRot+angle);
                var pos=net.minecraft.core.BlockPos.containing(getX()+dir.x*r,getY()+.1,getZ()+dir.z*r);
                for(int dy:new int[]{0,1,-1}){
                    var block=pos.offset(0,dy,0);
                    Vec3 v=net.minecraft.world.entity.vehicle.DismountHelper.findSafeDismountLocation(b.getType(),level(),block,true);
                    if(v==null || v.distanceToSqr(position())<.48 || Math.abs(v.y-getY())>1.05
                        || !level().getFluidState(block).isEmpty() || !level().getWorldBorder().isWithinBounds(block))continue;
                    var path=new net.minecraft.world.level.ClipContext(position().add(0,.46,0),v.add(0,.32,0),
                        net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,this);
                    if(level().clip(path).getType()!=net.minecraft.world.phys.HitResult.Type.MISS)continue;
                    var box=b.getBoundingBox().move(v.subtract(b.position()));
                    if(level().noCollision(b,box) && level().getEntities(b,box,e->e instanceof LivingEntity && e.isAlive() && !e.isSpectator()).isEmpty())return v;
                }
            }
        return null;
    }
    private long nextTail;
    private boolean rescuing,completedRecall;
    private int quietTicks;
    private final FamilyMotion.SafeStop safeStop=new FamilyMotion.SafeStop();

    private void putDownFamily(){
        // Snapshot the list: stopRiding removes the child from the vehicle immediately.
        for(Entity rider:java.util.List.copyOf(getPassengers()).reversed()){
            if(!(rider instanceof BabyAnon b))continue;
            Vec3 spot=landing(b);
            if(spot==null)continue;
            b.stopRiding();
            if(b.isPassenger())continue;
            b.teleportTo(spot.x,spot.y,spot.z);
            b.setDeltaMovement(Vec3.ZERO);
            b.fallDistance=0;
        }
        if(!carryingBaby()){rescuing=false;quietTicks=0;}
    }
    private void collectFamily(boolean emergency){
        if(getPassengers().size()>=FamilyMotion.CAPACITY || isVehicle() && !carryingBaby())return;
        int radius=emergency?6:4;
        var children=level().getEntitiesOfClass(BabyAnon.class,getBoundingBox().inflate(radius),
            b->distanceToSqr(b)<=radius*radius && (emergency?b.rescueCandidate(this):b.availableForHug(this))
                && hasLineOfSight(b));
        children.sort(java.util.Comparator.comparingDouble(b->distanceToSqr(b)));
        for(BabyAnon baby:children){
            if(!canAddPassenger(baby))break;
            if(emergency && baby.isPassenger())continue;
            if(!baby.startRiding(this,true))continue;
            baby.prepareRide(emergency);
            entityData.set(WANT,-1);
            positionRider(baby);
        }
    }
    void childAlarm(Vec3 source){
        if(armed() || isNoAi() || isPassenger() || mood()==FearGoal.FLEE || fear.panicking())return;
        fear.rememberSit();
        interruptForPanic();
        fear.panic(24,source,false);
        rescuing=true;
        quietTicks=0;
        collectFamily(true);
    }
    private void familyRideTick(){
        if(armed()){
            rescuing=false;
            quietTicks=0;
            if(carryingBaby() && tickCount%5==0)putDownFamily();
            return;
        }
        if(isPassenger() || !isAlive())return;
        boolean alert=mood()==FearGoal.FLEE || fear.panicking();
        boolean returning=Homes.recalling(this) && !Homes.sheltered(this);
        if(!returning)completedRecall=false;
        if(!rescuing && (alert || returning && !completedRecall && !Homes.arrived(this))){
                fear.rememberSit();
                interruptForPanic();
                rescuing=true;
                quietTicks=0;
                collectFamily(true);
        }
        if(rescuing){
            for(Entity rider:getPassengers()){
                if(rider instanceof BabyAnon b && b.mood()==FearGoal.FLEE){alert=true;break;}
            }
            if(alert)quietTicks=0;else if(quietTicks<400)quietTicks++;
            boolean settled=true;
            if(carryingBaby() && isTame() && !Homes.local(this)){
                LivingEntity owner=getOwner();
                if(owner==null || !owner.isAlive())owner=this;
                settled=safeStop.ready(quietTicks,getX(),getY(),getZ(),owner.getX(),owner.getY(),owner.getZ());
                if(!onGround() || !getNavigation().isDone()){
                    safeStop.reset();
                    settled=false;
                }
            }else safeStop.reset();
            if((alert || returning) && tickCount%4==0)
                collectFamily(true);
            if(settled && FamilyMotion.release(armed(),alert,returning,Homes.arrived(this),quietTicks)
                && (quietTicks==30 || tickCount%5==0)){
                completedRecall=returning;
                putDownFamily();
            }
        }else if(carryingBaby() && Homes.local(this) && GoHome.night(this) && tickCount%20==0){
            putDownFamily();
        }
    }
    private void toggleBaby(Player p){
        if(level().getGameTime()<nextTail || rescuing || mood()==FearGoal.FLEE)return;
        nextTail=level().getGameTime()+8;
        String note="附近没有可以抱的宝宝";
        if(carryingBaby()){
            putDownFamily();
            if(!carryingBaby())return;
            note="附近没有足够的安全落脚点";
        }else if(fun()!=0 || eatingDoll() || carePose()!=0 || mood()!=0 || voice.crying() || isVehicle() || isInWater() || isOnFire()){
            note="妈妈现在有点忙";
        }else{
            collectFamily(false);
            if(carryingBaby())return;
        }
        p.displayClientMessage(net.minecraft.network.chat.Component.literal(note),true);
    }
    @Override public void tame(Player player){
        boolean wasWild=!isTame();
        super.tame(player);
        if(wasWild && isOwnedBy(player) && level() instanceof ServerLevel world){
            setPersistenceRequired();
            for(Entity entity:world.getAllEntities()){
                if(entity instanceof BabyAnon baby && baby.bondedTo(this))baby.adoptOwner(this);
            }
        }
    }
    @Override public InteractionResult interactAt(Player p,net.minecraft.world.phys.Vec3 hit,InteractionHand hand){
        var bagResult=Pack.interact(this,hasPack(),p,hand,hit);
        if(bagResult!=null)return bagResult;
        if(!isTame() || !isOwnedBy(p))return InteractionResult.PASS;
        if(!p.isShiftKeyDown() && mischief())return InteractionResult.SUCCESS;
        if(weaponClick(p,hand))return InteractionResult.sidedSuccess(level().isClientSide);
        if(fear!=null && fear.panicking())return InteractionResult.SUCCESS;
        if(armed())return InteractionResult.PASS;
        if(tailInput(p,hand) && hit.y>=0 && hit.y<=.42 && hit.horizontalDistance()<=.78
            && hit.dot(Vec3.directionFromRotation(0,yBodyRot))<-.12){
            if(!level().isClientSide)toggleBaby(p);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if(receiving(p,hand))return InteractionResult.sidedSuccess(level().isClientSide);
        if(hand!=InteractionHand.MAIN_HAND || p.isShiftKeyDown() || !p.getMainHandItem().isEmpty()
            || p.getOffhandItem().is(DollUniverse.MILK.get()) || edible(p.getOffhandItem()) || hit.y < (seated()?.43:.63) || sleepingDoll()) return InteractionResult.PASS;
        if(eatingDoll())return InteractionResult.SUCCESS;
        if(level() instanceof ServerLevel server && hurtTime==0){
            wakeDoll();
            patTicks=32;
            if(fear!=null){fear.comfort();if(mood()==0)needsComfort=false;}
            if(patVoice.firstPat(tickCount))voice.pat();
            server.broadcastEntityEvent(this,(byte)71);
            server.sendParticles(ParticleTypes.HEART,getX(),getY()+(seated()?1.03:1.24),getZ(),5,.15,.06,.15,.01);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override public InteractionResult mobInteract(Player p,InteractionHand hand){
        var bagResult=Pack.interact(this,hasPack(),p,hand,null);
        if(bagResult!=null)return bagResult;
        if(receiving(p,hand))return InteractionResult.sidedSuccess(level().isClientSide);
        if(p.isShiftKeyDown() || (isTame() && !isOwnedBy(p))) return InteractionResult.PASS;
        if(!p.isShiftKeyDown() && mischief())return InteractionResult.SUCCESS;
        if(weaponClick(p,hand))return InteractionResult.sidedSuccess(level().isClientSide);
        if(carryingBaby() || fear!=null && (fear.panicking() || fear.frightenedByThunder()) || !interruptedMeal.isEmpty())return InteractionResult.SUCCESS;
        ItemStack food=p.getItemInHand(hand);
        if(armed() && !edible(food))return InteractionResult.PASS;
        if(food.is(DollUniverse.MILK.get()) && isOwnedBy(p)){
            if(!level().isClientSide){
                if(bottles.isEmpty() || (ItemStack.isSameItemSameComponents(bottles,food) && bottles.getCount()<Bottles.CAPACITY)){
                    if(bottles.isEmpty())bottles=food.copyWithCount(1);
                    else bottles.grow(1);
                    if(!p.getAbilities().instabuild)food.shrink(1);
                }
                p.displayClientMessage(bottles.getHoverName().copy().append(" "+bottles.getCount()+" / "+Bottles.CAPACITY),true);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if(hand==InteractionHand.MAIN_HAND && food.isEmpty() && p.getOffhandItem().is(DollUniverse.MILK.get()))return InteractionResult.PASS;
        if(eatingDoll())return InteractionResult.sidedSuccess(level().isClientSide);
        if(edible(food)){
            if(!level().isClientSide){
                wakeDoll();
                boolean justTamed=!isTame() && food.is(DollUniverse.SANDWICH.get());
                if(justTamed)tame(p);
                voice.meal(justTamed && isTame(),food.is(DollUniverse.SANDWICH.get()));
                patTicks=0;
                entityData.set(WANT,-1);
                entityData.set(MEAL,food.copyWithCount(1));
                mealTicks=60;
                if(!p.getAbilities().instabuild){
                    ItemStack container=remainder(food);
                    food.shrink(1);
                    if(!container.isEmpty()){
                        if(food.isEmpty()) p.setItemInHand(hand,container);
                        else if(!p.getInventory().add(container)) p.drop(container,false);
                    }
                }
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if(hand!=InteractionHand.MAIN_HAND || !food.isEmpty() || edible(p.getOffhandItem()))
            return super.mobInteract(p,hand);
        if(!isTame() || !isOwnedBy(p))return InteractionResult.PASS;
        if(!level().isClientSide){
            wakeDoll();
            sit(!seated());
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override public void tick(){
        if(!level().isClientSide && hasPlush() && (!(level().getEntity(entityData.get(FRIEND)) instanceof Tensura t)
            || t.mama()!=this || !t.isAlive() || t.isNoAi()))entityData.set(FRIEND,-1);
        Homes.check(this);Homes.respond(this);
        double x=getX(),z=getZ();
        if(wildLitter>0 && level() instanceof ServerLevel server){
            int count=wildLitter;wildLitter=0;
            WildFamily.arrive(server,this,count,wildSpawn);
        }
        if(!level().isClientSide && fear!=null && !isNoAi()){
            if(!armed())fear.sense();
            else if(mood()!=0 || needsComfort || fear.frightenedByThunder() || fear.panicking()){
                needsComfort=false;fear.brave();
            }
            familyRideTick();
            if(mood()==0)orders();else opponent=null;
            if(pendingPrank!=0 && (tickCount>=pendingPrank || !prankSafe() || !Mischief.enabled(this)))pendingPrank=0;
        }
        super.tick();
        if(hasPlush() && level().getEntity(entityData.get(FRIEND)) instanceof Tensura t
                && (holdingPillow() || fun()==SNUGGLE || fun()==DRUM)){
            float angle=careYaw(t.getX()-getX(),t.getZ()-getZ(),yBodyRot);
            setYRot(angle);setYBodyRot(angle);setYHeadRot(angle);
        }
        if(hurtTime>0) patTicks=0;
        else if(patTicks>0) --patTicks;
        if(level().isClientSide){
            if(eatingDoll())patTicks=0;

            sleepParticles();
            if(carePose()!=0 && level().getEntity(entityData.get(CARE_CHILD)) instanceof BabyAnon baby && baby.isAlive()){
                faceChild(baby);
            }
            if((fun()==LIFT || fun()==PET) && funChild()!=null)faceChild(funChild());
            updateFace();
            moving=Math.hypot(getX()-x,getZ()-z)>.009 ? 3 : Math.max(0,moving-1);
            if(blink>0)blink--;
            if(--delay<=0){blink=3;delay=55+random.nextInt(76);}
            return;
        }
        if(bottles.getCount()>Bottles.CAPACITY){
            ItemStack extra=bottles.copyWithCount(bottles.getCount()-Bottles.CAPACITY);
            if(getOwner() instanceof net.minecraft.server.level.ServerPlayer owner){
                owner.getInventory().placeItemBackInInventory(extra);
                bottles.setCount(Bottles.CAPACITY);
            }else{
            ItemEntity returned=spawnAtLocation(extra);
            if(returned!=null){
                returned.setExtendedLifetime();
                returned.getPersistentData().putLong("DollRestUntil",level().getGameTime()+600);
                bottles.setCount(Bottles.CAPACITY);
            }
            }
        }
        if(fun()==0 && !treasure().isEmpty())toss();
        if(!carryingBaby() && !interruptedMeal.isEmpty() && mood()==0 && patTicks==0){
            entityData.set(MEAL,interruptedMeal);interruptedMeal=ItemStack.EMPTY;
        }
        if(!carryingBaby() && interruptedMeal.isEmpty())foodTick((ServerLevel)level());
        if((tickCount+getId())%4==0)entityData.set(WORRIED,nearbyCry());
        voice.tick();
        boolean night=GoHome.night(this);
        if(assisting() || voice.crying() || mood()!=0 || eatingDoll() || begging() || patTicks>0 || !night || (!seated() && !GoHome.atBed(this)) || isInWater() || isOnFire() || hurtTime>0){
            rest=0;
            entityData.set(ASLEEP,false);
        } else if(!sleepingDoll()){
            rest=onGround() && getDeltaMovement().horizontalDistanceSqr()<.0001 ? rest+1 : 0;
            if(rest>=60)entityData.set(ASLEEP,true);
        }
    }
    @Override public void addAdditionalSaveData(CompoundTag tag){
        super.addAdditionalSaveData(tag);plushRest.save(tag);if(pack!=null)pack.savePack(tag,registryAccess()); if(fear!=null)fear.save(tag);
        if(rescuing)tag.putBoolean("DollRescuing",true);
        if(!bottles.isEmpty())tag.put("DollBottles",bottles.save(registryAccess()));
        if(!treasure().isEmpty())tag.put("DollTreasure",treasure().save(registryAccess()));
        tag.putLong("DollNextBall",nextBall);tag.putBoolean("DollBallNext",forceBall);
        tag.putBoolean("DollWildSpawn",wildSpawn);tag.putInt("DollWildLitter",wildLitter);
        tag.putString("DollPrankResult",prankResult);
        tag.putLong("DollPrankAfter",prankAfter);tag.putBoolean("DollPrankNext",prankNext);
        tag.putBoolean("NeedsComfort",needsComfort);tag.putBoolean("DollSit",seated());
        tag.putInt("MealLeft",mealTicks);
        if(!interruptedMeal.isEmpty())tag.put("DollPausedFood",interruptedMeal.save(registryAccess()));
        if(eatingDoll()) tag.put("DollFood",meal().save(registryAccess()));
    }
    @Override public void readAdditionalSaveData(CompoundTag tag){
        super.readAdditionalSaveData(tag);plushRest.load(tag);setPack(Pack.read(tag,registryAccess(),this,null)); if(fear!=null)fear.load(tag);
        rescuing=tag.getBoolean("DollRescuing");
        bottles=ItemStack.parseOptional(registryAccess(),tag.getCompound("DollBottles"));
        if(!bottles.is(DollUniverse.MILK.get()))bottles=ItemStack.EMPTY;
        entityData.set(TREASURE,ItemStack.parseOptional(registryAccess(),tag.getCompound("DollTreasure")));
        nextBall=tag.getLong("DollNextBall");forceBall=tag.getBoolean("DollBallNext");
        wildSpawn=tag.getBoolean("DollWildSpawn");wildLitter=Math.clamp(tag.getInt("DollWildLitter"),0,2);
        prankResult=tag.getString("DollPrankResult");prankAfter=tag.getLong("DollPrankAfter");prankNext=tag.getBoolean("DollPrankNext");
        needsComfort=tag.getBoolean("NeedsComfort");sit(isTame() && tag.getBoolean("DollSit"));
        mealTicks=Math.clamp(tag.getInt("MealLeft"),0,60);
        ItemStack saved=ItemStack.parseOptional(registryAccess(),tag.getCompound("DollFood"));
        interruptedMeal=ItemStack.parseOptional(registryAccess(),tag.getCompound("DollPausedFood"));
        if(mealTicks>0 && interruptedMeal.isEmpty() && saved.isEmpty()) saved=new ItemStack(DollUniverse.SANDWICH.get());
        entityData.set(MEAL,mealTicks>0 ? saved : ItemStack.EMPTY);
    }
    private static RawAnimation loop(String s){return RawAnimation.begin().thenLoop("animation.mama_anon."+s);}
    private static final RawAnimation IDLE=loop("idle"),WALK=loop("walk"),SIT=loop("sit"),SLEEP=loop("sleep");
    private static final RawAnimation ASK=loop("ask"),ASK_SIT=loop("ask_sit"),EAT=loop("eat"),EAT_SIT=loop("eat_sit");
    private RawAnimation motion(){
        if(sleepingDoll())return SLEEP;
        if(eatingDoll())return seated()?EAT_SIT:EAT;
        if(!seated() && moving>0)return WALK;
        if(begging() && patTicks==0)return seated()?ASK_SIT:ASK;
        return seated()?SIT:IDLE;
    }
    public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
    public void registerControllers(AnimatableManager.ControllerRegistrar c){
        c.add(new AnimationController<MamaAnon>(this,"movement",4,state ->
            state.setAndContinue(motion())));
    }
    @Override public boolean isCurrentlyGlowing(){
        return (level().isClientSide && NestMenu.highlight==this) || super.isCurrentlyGlowing();
    }
}
