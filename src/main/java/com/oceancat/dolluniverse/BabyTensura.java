package com.oceancat.dolluniverse;

import java.util.*;
import net.minecraft.world.entity.*;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

final class BabyTensura extends TamableAnimal implements GeoEntity {
    private static final EntityDataAccessor<Boolean> SCARED=SynchedEntityData.defineId(BabyTensura.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BEG=SynchedEntityData.defineId(BabyTensura.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> NAP=SynchedEntityData.defineId(BabyTensura.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> HOLDER=SynchedEntityData.defineId(BabyTensura.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SLOT=SynchedEntityData.defineId(BabyTensura.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> LIFTED=SynchedEntityData.defineId(BabyTensura.class,EntityDataSerializers.LONG);
    private static final RawAnimation NAPPING=loop("little_nap"), KICK=loop("little_kick");
    final PlayCooldown playRest=new PlayCooldown();
    LittlePlay game;
    private int quiet,wakeDelay;
    boolean sleepingLittle(){return entityData.get(NAP);}
    int heldBy(){return entityData.get(HOLDER);}
    int slot(){return entityData.get(SLOT);}
    float liftAge(float partial){return level().getGameTime()-entityData.get(LIFTED)+partial;}
    private boolean bedtime(){
        long time=level().getDayTime()%24000;
        return level().dimensionType().hasSkyLight() && !level().dimensionType().hasFixedTime() && time>=13000 && time<23000;
    }
    private final DollGrowth growth=new DollGrowth();
    int rosterTraits(){return 1 | (growth.stopped?4:0);}
    boolean canReturnHome(){return panic==0 && drink==0 && game==null && outing==null;}
    @Override public boolean isCurrentlyGlowing(){return level().isClientSide && NestMenu.highlight==this || super.isCurrentlyGlowing();}
    private boolean besideMom(){return anchor!=null && anchor.isAlive() && anchor.napping();}
    private boolean restful(){
        return !isPassenger() && !isVehicle() && !isLeashed() && !isOnFire() && !isInWater() && !isInLava()
            && !isNoAi() && !isRemoved() && isAlive() && panic==0 && hurtTime==0 && drink==0 && !begging() && outing==null;
    }
    private void wakeLittle(){quiet=0;entityData.set(NAP,false);}
    private void restTick(){
        if(!restful() || game!=null || tickCount<wakeDelay || upset()){wakeLittle();return;}
        boolean seated=isOrderedToSit() || GoHome.atBed(this);
        boolean near=!Homes.local(this) && besideMom() && distanceToSqr(anchor)<5.76 && hasLineOfSight(anchor);
        if(!(seated?bedtime():near)){wakeLittle();return;}
        if(onGround() && getDeltaMovement().horizontalDistanceSqr()<.0004){
            if(++quiet>=(seated?60:12))entityData.set(NAP,true);
        }else if(!sleepingLittle())quiet=0;
    }
    private final class SleepNearMom extends Goal {
        private int route;
        SleepNearMom(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        public boolean canUse(){
            return !Homes.local(BabyTensura.this) && besideMom() && restful() && game==null && !upset() && !isOrderedToSit()
                && tickCount>=wakeDelay && !home.pending() && level().players().stream().noneMatch(p->
                    !p.isSpectator() && (!isTame() || isOwnedBy(p)) && p.isHolding(DollUniverse.SHRIMP_MILK.get()) && distanceToSqr(p)<=100 && hasLineOfSight(p));
        }
        public void tick(){
            if(anchor==null)return;
            if(sleepingLittle() || distanceToSqr(anchor)<4 && hasLineOfSight(anchor)){getNavigation().stop();return;}
            if(tickCount>=route){route=tickCount+10;getNavigation().moveTo(anchor,.95);}
        }
        public void stop(){getNavigation().stop();wakeLittle();}
    }
    boolean playable(){
        return !Homes.recalling(this) && !(Homes.local(this) && GoHome.night(this)) && restful() && !sleepingLittle() && !besideMom() && !isOrderedToSit() && !home.pending()
            && cryLeft==0 && tickCount>=wakeDelay && (anchor==null || !anchor.trail.active() || game!=null);
    }
    void liftLittle(TamableAnimal dog,int i){
        getNavigation().stop();
        entityData.set(SLOT,i);entityData.set(LIFTED,level().getGameTime());
        entityData.set(HOLDER,dog.getId());entityData.set(SCARED,true);
        level().broadcastEntityEvent(this,(byte)74);
    }
    void dropLittle(){
        if(heldBy()>=0){
            playRest.rest(level().getGameTime(),random.nextInt(PlayCooldown.RANGE+1));
            if(tickCount>=wakeDelay)cryLeft=Math.max(cryLeft,65);
        }
        entityData.set(HOLDER,-1);game=null;
    }
    private final class JoinAnon extends Goal {
        JoinAnon(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        public boolean canUse(){return game!=null && playable();}
        public void tick(){
            if(game==null)return;
            var dog=game.dog;
            if(heldBy()>=0){
                getNavigation().stop();
                setYRot(dog.yBodyRot);setYBodyRot(dog.yBodyRot);setYHeadRot(dog.yBodyRot);
            }else if(distanceToSqr(dog)>1.3 || !hasLineOfSight(dog)){
                if(getNavigation().isDone() || tickCount%6==0)getNavigation().moveTo(dog,1.12);
            }else getNavigation().stop();
        }
        public void stop(){getNavigation().stop();}
    }
    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){
        super.addAdditionalSaveData(tag);playRest.save(tag);
        tag.putInt("DollGrowthLeft",growth.remaining);
        tag.putBoolean("DollGrowthStopped",growth.stopped);
    }
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){
        super.readAdditionalSaveData(tag);playRest.load(tag);
        growth.remaining=tag.contains("DollGrowthLeft")?Math.clamp(tag.getInt("DollGrowthLeft"),0,DollGrowth.DURATION):DollGrowth.DURATION;
        growth.stopped=tag.getBoolean("DollGrowthStopped");
    }
    boolean begging(){return entityData.get(BEG);}
    private static final EntityDataAccessor<Boolean> FAST=SynchedEntityData.defineId(BabyTensura.class,EntityDataSerializers.BOOLEAN);
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private Tensura anchor;
    private boolean returning;
    private int panic,drink,nextFamily,missing;
    int patStart=-100;
    private int movingTicks,cryLeft,calmUntil,nextEscape;
    private final BowlReturn home=new BowlReturn();
    private Tensura familyMom;
    private boolean ownerScare;
    private net.minecraft.world.phys.Vec3 scareCenter;
    boolean upset(){return entityData.get(SCARED);}
    private void fright(int ticks,LivingEntity source){
        if(panic==0){
            Homes.alarm(this);
            scareCenter=position();
            home.begin(isTame() && !isOrderedToSit());
            getNavigation().stop();
        }
        threat=source;
        panic=Math.max(panic,ticks);
        cryLeft=160;
        drink=0;
        entityData.set(DRINK,false);
        entityData.set(BEG,false);
        entityData.set(SCARED,true);
    }
    @Override public boolean shouldTryTeleportToOwner(){
        return panic==0 && !home.pending() && super.shouldTryTeleportToOwner();
    }
    private void returnTick(){
        if(!home.pending() || panic>0)return;
        LivingEntity owner=getOwner();
        if(Homes.local(this) || isOrderedToSit() || isPassenger() || isLeashed() || !isAlive() || owner==null || !owner.isAlive()){
            home.begin(false);return;
        }
        if(drink>0 || begging() || isInWater())return;
        LivingEntity target=anchor!=null && anchor.isAlive()?anchor:owner;
        if(home.tick(distanceTo(target),hasLineOfSight(target),true)){
            if(!unableToMoveToOwner() && distanceToSqr(owner)>16)tryToTeleportToOwner();
            if(distanceToSqr(owner)<=16)home.begin(false);
        }
    }
    @Override public void handleEntityEvent(byte code){
        if(code>=72 && code<=74){
            if(level().isClientSide)BabyTensuraSound.cue(this,code);
            return;
        }
        if(code==71){patStart=tickCount;return;}
        super.handleEntityEvent(code);
    }
    private void comfort(){
        wakeLittle();wakeDelay=tickCount+60;if(game!=null)dropLittle();
        calmUntil=tickCount+45;
        panic=cryLeft=0;threat=null;ownerScare=false;
        entityData.set(SCARED,false);
        getNavigation().stop();
        level().broadcastEntityEvent(this,(byte)71);
        ((ServerLevel)level()).sendParticles(ParticleTypes.HEART,getX(),getY()+.35,getZ(),3,.06,.03,.06,0);
    }
    @Override public InteractionResult interactAt(Player p,net.minecraft.world.phys.Vec3 hit,InteractionHand hand){
        if(p.isShiftKeyDown() || isPassenger() || hand!=InteractionHand.MAIN_HAND ||
           !p.getMainHandItem().isEmpty() || !p.getOffhandItem().isEmpty() ||
           (!isOwnedBy(p) && (isTame() || !upset())) || hit.y<getBbHeight()*.56)return InteractionResult.PASS;
        if(!level().isClientSide)comfort();
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    private static final EntityDataAccessor<Boolean> DRINK=SynchedEntityData.defineId(BabyTensura.class,EntityDataSerializers.BOOLEAN);
    boolean drinking(){return entityData.get(DRINK);}
    private LivingEntity threat;
    BabyTensura(EntityType<? extends BabyTensura> type,Level level){
        super(type,level);setPersistenceRequired();
    }
    protected void defineSynchedData(SynchedEntityData.Builder b){
        super.defineSynchedData(b);b.define(NAP,false);b.define(HOLDER,-1);b.define(SLOT,0);b.define(LIFTED,0L);b.define(SCARED,false);b.define(FAST,false);b.define(HOP,false);b.define(BEG,false);b.define(DRINK,false);
    }
    public AgeableMob getBreedOffspring(ServerLevel w,AgeableMob mate){return null;}
    public boolean isFood(ItemStack stack){return false;}
    void inherit(TensuraFamilies f,UUID mom){
        UUID owner=f.owner(mom);
        if(owner==null || !mom.equals(f.mother(getUUID())))return;
        if(isTame()){
            if(!owner.equals(getOwnerUUID())){f.leave(getUUID());anchor=null;}
            return;
        }
        setOwnerUUID(owner);setTame(true,true);setOrderedToSit(false);
        level().broadcastEntityEvent(this,(byte)7);
    }
    private int retryGrowth;
    private boolean growUp(ServerLevel world){
        if(!isAlive() || !growth.tick() || panic>0 || drink>0 || sleepingLittle() || game!=null || outing!=null || isPassenger() || isVehicle()
                || tickCount<retryGrowth)return false;
        var type=DollUniverse.TENSURA.get();
        if(!world.noCollision(this,type.getDimensions().makeBoundingBox(position()))){
            retryGrowth=tickCount+20;
            return false;
        }
        Tensura adult=type.create(world);
        if(adult==null)return false;
        adult.moveTo(getX(),getY(),getZ(),getYRot(),getXRot());
        adult.yBodyRot=yBodyRot;adult.setYHeadRot(getYHeadRot());
        if(isTame() && getOwnerUUID()!=null){
            adult.setOwnerUUID(getOwnerUUID());
            adult.setTame(true,true);
            adult.setOrderedToSit(isOrderedToSit());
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

        world.sendParticles(ParticleTypes.HAPPY_VILLAGER,getX(),getY()+.65,getZ(),18,.28,.34,.28,.025);
        discard();return true;
    }
    private void family(ServerLevel w){
        var f=TensuraFamilies.of(w);
        var nest=Homes.get(this);
        UUID id=f.mother(getUUID());
        if(nest!=null && !Objects.equals(nest.ids[0],id)){
            f.leave(getUUID());id=nest.ids[0];
            if(id!=null && !f.join(getUUID(),id))id=null;
        }
        anchor=familyMom=null;
        if(id!=null){
            inherit(f,id);
            if(f.mother(getUUID())==null)return;
            if(w.getEntity(id) instanceof Tensura mom && mom.isAlive() && distanceToSqr(mom)<=576){
                missing=0;
                if(mom.isTame() && !Objects.equals(mom.getOwnerUUID(),getOwnerUUID())){f.leave(getUUID());return;}
                if(!mom.isPassenger() && (!Homes.local(this) || Homes.get(mom)==nest && Homes.local(mom))
                    && (nest==null || Homes.local(this)==Homes.local(mom)))anchor=mom;
            }else if(nest==null && (missing+=10)>=600){f.leave(getUUID());missing=0;}
        }else{
            if(nest!=null)return;
            double best=144.01;
            for(var m:w.getEntitiesOfClass(Tensura.class,getBoundingBox().inflate(12))){
                double d=distanceToSqr(m);
                if(d<best && m.acceptsFamily() && m.isAlive() && !m.isPassenger() && m.isTame()==isTame()
                    && Objects.equals(m.getOwnerUUID(),getOwnerUUID()) && f.available(m.getUUID()) && (Homes.get(m)==null || f.room(Homes.get(m))>0) && hasLineOfSight(m)){
                    anchor=m;best=d;
                }
            }
            if(anchor!=null && !f.join(getUUID(),anchor.getUUID()))anchor=null;
        }
        LivingEntity owner=getOwner();
        familyMom=anchor;
        if(!Homes.local(this) && anchor!=null && owner!=null && owner.isAlive()){
            returning=FamilyRange.returning(returning,anchor.isOrderedToSit(),anchor.distanceToSqr(owner),distanceToSqr(owner));
            if(returning)anchor=null;
        }
    }
    public void remove(RemovalReason reason){
        if(reason.shouldDestroy() && level() instanceof ServerLevel w){Homes.release(this);TensuraFamilies.of(w).leave(getUUID());}
        super.remove(reason);
    }
    public InteractionResult mobInteract(Player p,InteractionHand hand){
        if(p.isShiftKeyDown() || isPassenger())return InteractionResult.PASS;
        ItemStack stack=p.getItemInHand(hand);
        boolean inhibitor=stack.is(DollUniverse.INHIBITOR.get());
        if(inhibitor || stack.is(DollUniverse.SHRIMP_MILK.get())){
            if(level() instanceof ServerLevel w){
                var f=TensuraFamilies.of(w);
                UUID mom=f.mother(getUUID());
                if(mom!=null)inherit(f,mom);
                if(drink>0 || panic>0 || (isTame() && !isOwnedBy(p)))return InteractionResult.CONSUME;
                if(!inhibitor && !isTame()){tame(p);setOrderedToSit(false);}
                // Exchange once at acceptance, including creative. The rendered bottle is cosmetic.
                stack.shrink(1);
                ItemStack empty=new ItemStack(DollUniverse.EMPTY.get());
                if(stack.isEmpty())p.setItemInHand(hand,empty);
                else if((p.getInventory().getFreeSlot()<0 && p.getInventory().getSlotWithRemainingSpace(empty)<0)
                    || !p.getInventory().add(empty))p.drop(empty,false);
                entityData.set(BEG,false);
                if(!inhibitor)level().broadcastEntityEvent(this,(byte)73);
                growth.drinkingInhibitor=inhibitor;
                if(growth.finishBottle()){
                    w.sendParticles(ParticleTypes.END_ROD,getX(),getY()+.24,getZ(),14,.12,.12,.12,.025);
                }
                wakeLittle();if(game!=null)dropLittle();heal(6);drink=32;entityData.set(DRINK,true);getNavigation().stop();
                level().broadcastEntityEvent(this,(byte)7);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if(isOwnedBy(p) && hand==InteractionHand.MAIN_HAND && stack.isEmpty() && p.getOffhandItem().isEmpty()){
            if(!level().isClientSide){
                if(upset())comfort();
                else setOrderedToSit(!isOrderedToSit());
                getNavigation().stop();
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return InteractionResult.PASS;
    }
    public boolean hurt(DamageSource source,float amount){
        boolean ok=super.hurt(source,amount);
        if(ok && isAlive() && !level().isClientSide){
            LivingEntity attacker=source.getEntity() instanceof LivingEntity e?e:null;
            ownerScare=attacker!=null && isOwnedBy(attacker);
            level().broadcastEntityEvent(this,(byte)74);
            fright(70,attacker);nextEscape=calmUntil=0;getNavigation().stop();
        }
        return ok;
    }
    public void tick(){
        if(level() instanceof ServerLevel w && isAlive() && !isNoAi()){
            Homes.check(this);Homes.respond(this);
            if(growUp(w))return;
            if(tickCount>=nextFamily){family(w);nextFamily=tickCount+10;}
            if(outing!=null && (familyMom==null || !familyMom.isAlive() || !familyMom.familyBusy || !availableFor(familyMom))){
                outing=null;destination=null;hop(false);
            }
            if(panic>0)panic--;else if(cryLeft>0)cryLeft--;
            if(drink>0 && --drink%8==0){
                w.sendParticles(ParticleTypes.HEART,getX(),getY()+.35,getZ(),1,.05,.03,.05,0);
            }
            if(tickCount%10==0 && tickCount>=calmUntil && !isOrderedToSit() && !isPassenger()){
                var mobs=w.getEntitiesOfClass(Mob.class,getBoundingBox().inflate(6),m->FearGoal.hostileTo(this,m) && hasLineOfSight(m));
                if(!mobs.isEmpty() || familyMom!=null && familyMom.isAlive() && familyMom.fleeingDanger() && distanceToSqr(familyMom)<144){
                    ownerScare=false;
                    fright(35,mobs.isEmpty()?null:mobs.get(0));
                }
            }
            if(game!=null && (!game.dog.isAlive() || game.dog.isNoAi() || game.dog.level()!=level() || !playable() || !game.balls.contains(this)))dropLittle();
            entityData.set(SCARED,heldBy()>=0 || panic>0 || cryLeft>0);
            restTick();
            if(game==null && !sleepingLittle() && !upset() && drink==0 && !begging() && !isPassenger() && !isSilent()
                && !entityData.get(FAST) && getDeltaMovement().horizontalDistanceSqr()<.0001
                && tickCount%20==0 && getRandom().nextInt(35)==0)
                w.broadcastEntityEvent(this,(byte)72);
            returnTick();
            entityData.set(DRINK,drink>0 && panic==0);
        }
        double x=getX(),z=getZ();
        super.tick();
        Tensura.buoyancy(this);
        if(level().isClientSide){
            if(sleepingLittle() && tickCount%36==0)
                level().addParticle(DollUniverse.SLEEP_Z.get(),true,getX(),getY()+.34,getZ(),.002,.006,0);
            double dx=getX()-x,dz=getZ()-z;
            movingTicks=dx*dx+dz*dz>.00001?3:Math.max(0,movingTicks-1);
        }
        if(!level().isClientSide)entityData.set(FAST,(!getNavigation().isDone() && getMoveControl().getSpeedModifier()>1.14)
            || (tickCount<fastTrainUntil && anchor!=null && canQueue(anchor) && anchor.trail.active()));
    }
    private final class BegBottleGoal extends Goal {
        private Player target;
        private int route;
        BegBottleGoal(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        private boolean ready(){
            return panic==0 && cryLeft==0 && drink==0 && !isOrderedToSit() && !isPassenger()
                && !isInWater() && !isOnFire() && hurtTime==0 && !isLeashed();
        }
        private boolean eligible(Player p){
            return Homes.inside(BabyTensura.this,p.position()) && p.isAlive() && !p.isSpectator() && p.level()==level() && (!isTame() || isOwnedBy(p))
                && p.isHolding(DollUniverse.SHRIMP_MILK.get()) && distanceToSqr(p)<=100 && hasLineOfSight(p);
        }
        public boolean canUse(){
            if(!ready() || !onGround())return false;
            target=level().getNearestPlayer(getX(),getY(),getZ(),10,e->e instanceof Player p && eligible(p));
            return target!=null;
        }
        public boolean canContinueToUse(){return ready() && target!=null && eligible(target);}
        public boolean requiresUpdateEveryTick(){return true;}
        public void tick(){
            getLookControl().setLookAt(target,35,40);
            double radius=begging()?2.25:1.75;
            if(onGround() && distanceToSqr(target)<=radius*radius){
                getNavigation().stop();setSpeed(0);
                lookAt(target,35,40);setYBodyRot(getYRot());
                entityData.set(BEG,true);route=0;
            }else{
                entityData.set(BEG,false);
                if(tickCount>=route){getNavigation().moveTo(target,1.22);route=tickCount+6;}
            }
        }
        public void stop(){target=null;route=0;getNavigation().stop();entityData.set(BEG,false);}
    }
    protected void registerGoals(){
        goalSelector.addGoal(2,new GoHome(this));
        goalSelector.addGoal(2,new JoinAnon());
        goalSelector.addGoal(2,new SleepNearMom());
        goalSelector.addGoal(2,new FamilyMove());
        goalSelector.addGoal(2,new BegBottleGoal());
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new Goal(){
            {setFlags(EnumSet.of(Flag.MOVE,Flag.JUMP));}
            public boolean canUse(){return drink>0 || panic>0;}
            public void start(){getNavigation().stop();}
            public void tick(){
                if(panic==0 || isOrderedToSit()){getNavigation().stop();return;}
                if(tickCount<nextEscape)return;
                nextEscape=tickCount+6;
                if(!ownerScare && familyMom!=null && familyMom.isAlive() && !familyMom.isPassenger()){
                    double gap=distanceToSqr(familyMom);
                    if(gap>1.1 && (threat==null || familyMom.distanceToSqr(threat)>4)){
                        if(getNavigation().moveTo(familyMom,1.55))return;
                    }else if(gap<=1.1 && (threat==null || distanceToSqr(threat)>9)){
                        getNavigation().stop();return;
                    }
                }
                if(!getNavigation().isDone() && !ownerScare && threat==null)return;
                var dest=LandRandomPos.getPos(BabyTensura.this,ownerScare?4:7,2,pos->{
                    var v=net.minecraft.world.phys.Vec3.atBottomCenterOf(pos);
                    if(ownerScare){
                        if(v.distanceToSqr(scareCenter)>16 || v.distanceToSqr(position())<1)return Double.NEGATIVE_INFINITY;
                        return random.nextDouble();
                    }
                    double safety=threat==null?0:v.distanceTo(threat.position())-distanceTo(threat);
                    if(threat!=null && safety<.15)return Double.NEGATIVE_INFINITY;
                    LivingEntity near=familyMom!=null?familyMom:getOwner();
                    return 2*safety-(near==null?0:.65*v.distanceTo(near.position()))+random.nextDouble();
                });
                if(dest!=null)getNavigation().moveTo(dest.x,dest.y,dest.z,1.48);
            }
            public void stop(){getNavigation().stop();threat=null;ownerScare=false;}
        });
        goalSelector.addGoal(3,new Goal(){
            {setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
            public boolean canUse(){return home.pending() && panic==0 && drink==0 && !isOrderedToSit() && getOwner()!=null;}
            public void tick(){
                LivingEntity target=anchor!=null?anchor:getOwner();
                if(target!=null)getNavigation().moveTo(target,1.05);
            }
            public void stop(){getNavigation().stop();}
        });
        goalSelector.addGoal(2,new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(3,new Goal(){
            {setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
            private boolean follow(double range){
                return anchor!=null && anchor.isAlive() && !isOrderedToSit() && !isLeashed() && !home.pending()
                    && (anchor.trail.slot(anchor,BabyTensura.this)!=null || distanceToSqr(anchor)>range);
            }
            public boolean canUse(){return follow(27.56);}
            public boolean canContinueToUse(){return follow(6.25);}
            public boolean requiresUpdateEveryTick(){return true;}
            public void tick(){
                if(anchor==null)return;
                var point=anchor.trail.slot(anchor,BabyTensura.this);
                if(point!=null){
                    steer(point,anchor,false);
                }else{
                    getLookControl().setLookAt(anchor,35,30);
                    if(tickCount%6==0 || getNavigation().isDone())
                        getNavigation().moveTo(anchor,distanceToSqr(anchor)>16?1.34:.95);
                }
            }
            public void stop(){getNavigation().stop();}
        });
        goalSelector.addGoal(4,new FollowOwnerGoal(this,1.3,5,2){
            public boolean canUse(){return !Homes.local(BabyTensura.this) && !home.pending() && anchor==null && super.canUse();}
            public boolean canContinueToUse(){return !Homes.local(BabyTensura.this) && !home.pending() && anchor==null && super.canContinueToUse();}
        });
        goalSelector.addGoal(5,new NearbyStroll());
        goalSelector.addGoal(5,new WaterAvoidingRandomStrollGoal(this,.77,90){
            public boolean canUse(){return anchor==null && !isOrderedToSit() && super.canUse();}
            public boolean canContinueToUse(){return anchor==null && !isOrderedToSit() && super.canContinueToUse();}
        });
    }
    // Family membership survives a stop. Keep stroll targets inside the 5.25-block recall radius.
    private final class NearbyStroll extends Goal {
        private int next,deadline;
        private Tensura center;
        private net.minecraft.world.level.pathfinder.Path path;
        NearbyStroll(){setFlags(EnumSet.of(Flag.MOVE));}
        private boolean free(){
            return anchor!=null && anchor.isAlive() && canQueue(anchor) && !anchor.trail.active()
                && !anchor.familyBusy && !anchor.isPassenger() && !upset() && !isInWater()
                && !isOnFire() && !isInLava() && distanceToSqr(anchor)<=27.56;
        }
        public boolean canUse(){
            if(!free() || !onGround()){next=0;return false;}
            if(next==0)next=tickCount+15+random.nextInt(51);
            if(tickCount<next)return false;
            next=tickCount+30+random.nextInt(31);
            for(int i=0;i<10;i++){
                var pos=anchor.blockPosition().offset(random.nextInt(9)-4,0,random.nextInt(9)-4);
                var target=net.minecraft.world.phys.Vec3.atBottomCenterOf(pos);
                double r=anchor.distanceToSqr(target);
                if(r<1.44 || r>16 || distanceToSqr(target)<1.44 || distanceToSqr(target)>20
                    || !level().getFluidState(pos).isEmpty() || !getNavigation().isStableDestination(pos))continue;
                var candidate=getNavigation().createPath(pos,0);
                if(candidate==null || !candidate.canReach())continue;
                boolean inside=true;
                for(int n=0;n<candidate.getNodeCount();n++){
                    var step=candidate.getNodePos(n);
                    if(!level().getFluidState(step).isEmpty()
                        || anchor.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(step))>20.25){
                        inside=false;break;
                    }
                }
                if(!inside)continue;
                center=anchor;path=candidate;
                return true;
            }
            return false;
        }
        public void start(){deadline=tickCount+100;getNavigation().moveTo(path,.77);}
        public boolean canContinueToUse(){
            return center==anchor && free() && tickCount<deadline && !getNavigation().isDone();
        }
        public void stop(){
            getNavigation().stop();path=null;center=null;
            next=tickCount+40+random.nextInt(61);
        }
    }
    boolean fastMoving(){return entityData.get(FAST);}
    private int fastTrainUntil;
    FamilyPlay outing;
    net.minecraft.world.phys.Vec3 destination;
    private static final EntityDataAccessor<Boolean> HOP=SynchedEntityData.defineId(BabyTensura.class,EntityDataSerializers.BOOLEAN);
    private static final RawAnimation DANCE=loop("family_hop");
    boolean hopping(){return entityData.get(HOP);}
    void hop(boolean flag){entityData.set(HOP,flag);}
    boolean availableFor(Tensura m){
        return game==null && !besideMom() && !sleepingLittle() && anchor==m && isAlive() && !isNoAi() && !isPassenger() && !isLeashed() && !isOrderedToSit()
            && !home.pending() && !upset() && panic==0 && drink==0 && !begging() && !isInWater() && !isOnFire()
            && !isInLava() && hurtTime==0 && level().players().stream().noneMatch(p->p.isAlive() && !p.isSpectator() && (!isTame() || isOwnedBy(p)) && p.isHolding(DollUniverse.SHRIMP_MILK.get()) && distanceToSqr(p)<=100 && hasLineOfSight(p));
    }
    boolean inFormation(Tensura m){
        return familyMom==m && (m.tendingNest() || outing!=null || m.trail.active() && canQueue(m));
    }
    boolean canQueue(Tensura m){
        return game==null && !besideMom() && !sleepingLittle() && anchor==m && isAlive() && level()==m.level() && !isNoAi() && !isPassenger() && !isLeashed()
            && !isOrderedToSit() && !home.pending() && panic==0 && drink==0 && !begging() && outing==null;
    }
    private void steer(net.minecraft.world.phys.Vec3 point,Tensura mom,boolean dance){
        double d=distanceToSqr(point);
        if(d<(dance?.09:.025)){
            getNavigation().stop();
            getLookControl().setLookAt(mom,40,35);
            float yaw=(float)Math.toDegrees(Math.atan2(getX()-mom.getX(),mom.getZ()-getZ()));
            if(dance){setYRot(yaw);setYBodyRot(yaw);setYHeadRot(yaw);}
            return;
        }
        double speed=d>5?1.35:d>.5?.96:.72;
        if(outing==null){
            // Match the leader's pace, then add catch-up speed for a missed slot.
            double pace=mom.trainPace()*.18/.23;
            speed=Math.min(2.18,Math.max(speed,pace+.36*Math.sqrt(d)));
            if(speed>1.14)fastTrainUntil=tickCount+6;
        }
        if(d<2.25 && Math.abs(point.y-getY())<.45 && hasLineOfSight(mom)){
            getNavigation().stop();
            getMoveControl().setWantedPosition(point.x,point.y,point.z,speed);
        }else if(tickCount%6==0 || getNavigation().isDone())
            getNavigation().moveTo(point.x,point.y,point.z,speed);
    }
    private final class FamilyMove extends Goal {
        {setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        public boolean canUse(){return outing!=null && destination!=null && familyMom!=null && availableFor(familyMom);}
        public boolean requiresUpdateEveryTick(){return true;}
        public void tick(){
            if(destination==null || familyMom==null)return;
            steer(destination,familyMom,hopping());
        }
        public void stop(){getNavigation().stop();hop(false);}
    }
    private static final RawAnimation BEG_MILK=loop("beg_milk"),WALK=loop("walk"),LOOK=loop("idle_look"),ROLL=turn("roll"),ESCAPE=turn("roll_cry"),BLINK=loop("blink"),CRY=loop("cry");
    // The controller reports a boundary only after the actual last frame of a turn.
    private boolean turnComplete,showingRoll;
    boolean showingBottle(){return drinking() && !showingRoll;}
    private static RawAnimation turn(String name){
        return RawAnimation.begin().then(name,(pet,controller,animation)->{
            ((BabyTensura)pet).turnComplete=true;
            return true;
        });
    }
    private static RawAnimation loop(String name){return RawAnimation.begin().thenLoop(name);}
    public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
    public void registerControllers(AnimatableManager.ControllerRegistrar c){
        c.add(new AnimationController<BabyTensura>(this,"body",0,s->{
            RawAnimation current=s.getController().getCurrentRawAnimation();
            boolean finishing=showingRoll && (current==ROLL || current==ESCAPE) && !turnComplete && !isPassenger();
            turnComplete=false;
            if(finishing)return s.setAndContinue(current);
            showingRoll=false;
            if(sleepingLittle())return s.setAndContinue(NAPPING);
            if(heldBy()>=0)return s.setAndContinue(KICK);
            if(drinking())return PlayState.STOP;
            if(hopping() && !upset())return s.setAndContinue(DANCE);
            if(begging() && !entityData.get(SCARED))return s.setAndContinue(BEG_MILK);
            boolean moving=(movingTicks>0 || s.isMoving()) && !isPassenger();
            showingRoll=moving && fastMoving();
            return s.setAndContinue(!moving?LOOK:showingRoll?(upset()?ESCAPE:ROLL):WALK);
        }));
        c.add(new AnimationController<BabyTensura>(this,"face",0,s->{
            if(sleepingLittle())return PlayState.STOP;
            if(upset())return s.setAndContinue(CRY);
            return s.setAndContinue(BLINK);
        }));
    }

    @Override public void push(Entity other){
        if(other instanceof Tensura m && inFormation(m))return;
        if(other instanceof BabyTensura b && outing!=null && b.outing==outing)return;
        super.push(other);
    }
}
