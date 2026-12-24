package com.oceancat.dolluniverse;

import net.minecraft.world.entity.*;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class Tensura extends TamableAnimal implements GeoEntity {
    final PlayCooldown playCooldown=new PlayCooldown();
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation BLINK = RawAnimation.begin().thenLoop("blink");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation KICK = RawAnimation.begin().thenLoop("hug_kick");
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");

    private static final RawAnimation[] GESTURES = {
        RawAnimation.begin().thenPlay("peek_a"), RawAnimation.begin().thenPlay("peek_b"),
        RawAnimation.begin().thenPlay("tap_a"), RawAnimation.begin().thenPlay("tap_b")
    };
    private final java.util.Random gestures = new java.util.Random();
    private int nextGesture = 45 + gestures.nextInt(65);
    private int gesture = -1;
    private int endGesture;

    private static final EntityDataAccessor<Integer> FLOOR = SynchedEntityData.defineId(Tensura.class, EntityDataSerializers.INT);
    private static final RawAnimation FLOP = RawAnimation.begin().thenPlay("flop");
    private static final RawAnimation TRIP = RawAnimation.begin().thenPlay("trip");
    private static final RawAnimation BEG = RawAnimation.begin().thenLoop("beg_chips");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run_cry");
    private static final EntityDataAccessor<Integer> ACTIVITY = SynchedEntityData.defineId(Tensura.class, EntityDataSerializers.INT);
    private static final int FREE = 0, APPROACH = 1, BEGGING = 2, FLEEING = 3;
    private static final RawAnimation HUNGRY = RawAnimation.begin().thenLoop("hungry_face");
    private static final double ESCAPE_SPEED = 2.55;
    private static final int ESCAPE_TICKS = 120;
    private static final EntityDataAccessor<Boolean> UPSET = SynchedEntityData.defineId(Tensura.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation TEARS = RawAnimation.begin().thenLoop("tears");
    private static final int COMFORT_TICKS = 300;
    private final VoiceGate fleeVoice=new VoiceGate(10*20);
    private int cryLeft, nextScan, calmUntil;
    private java.util.List<Mob> dangers = java.util.List.of();
    boolean upset() { return entityData.get(UPSET); }
    boolean fleeingDanger(){return escaping();}
    private boolean escaping() { return tickCount < escapeUntil || !dangers.isEmpty(); }
    void cryAfterPlay(){
        // Cosmetic distress only. No hit, panic speed or escape target.
        cryLeft=Math.max(cryLeft,160);
        entityData.set(UPSET,true);
    }
    private void frighten() {
        clearGrudge();
        cryLeft = COMFORT_TICKS;
        calmUntil = 0;
        entityData.set(UPSET, true);
        entityData.set(NAPPING, false);
        entityData.set(PATTED, false);
        patLeft = quiet = 0;
    }
    private void scanDanger() {
        nextScan = tickCount + 8;
        boolean previouslySafe = dangers.isEmpty();
        dangers = level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(8), m -> FearGoal.hostileTo(this,m));
        if (!dangers.isEmpty()) {
            frighten();
            if (previouslySafe) {
                Homes.alarm(this);
                if(fleeVoice.allow(tickCount,true,false))level().broadcastEntityEvent(this,MONSTER_VOICE);
                getNavigation().stop();
                nextRoute = 0;
            }
        } else if (!previouslySafe) {
            nextRoute = 0;
            getNavigation().stop();
        }
    }
    private double clearance(Vec3 point) {
        double d = 256;
        for (Mob m : dangers) d = Math.min(d,point.distanceToSqr(m.position()));
        return Math.sqrt(d);
    }
    private void fleeMonsters() {
        if (tickCount < nextRoute) return;
        nextRoute = tickCount + 6;
        LivingEntity owner = getOwner();
        Vec3 here = position();
        double before = clearance(here);
        Vec3 dest = LandRandomPos.getPos(this,6,2,pos -> {
            Vec3 v = Vec3.atBottomCenterOf(pos);
            double safe = clearance(v);
            double ownerDist = owner == null ? 0 : owner.position().distanceTo(v);
            if (safe < before+.15 || clearance(here.lerp(v,.5)) < before-.35
                    || owner != null && ownerDist > Math.max(10, distanceTo(owner))) return Double.NEGATIVE_INFINITY;
            return safe*2.5 - (owner == null ? 0 : Math.abs(ownerDist-4)*.85);
        });
        if (dest != null) getNavigation().moveTo(dest.x,dest.y,dest.z,ESCAPE_SPEED);
    }
    private static final EntityDataAccessor<Boolean> ROLLING = SynchedEntityData.defineId(Tensura.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation BOWL = RawAnimation.begin().thenPlayAndHold("bowl");
    private static final int MISSED_TRIP = -1;
    private static final RawAnimation BOWL_LAND = RawAnimation.begin().thenPlay("bowl_land");
    private static final int ROLL_TICKS = 18;
    private static final int IMPACT_SCRAMBLE_TICKS = 60;
    private boolean impactScramble() {
        return scareCenter != null && threat == null && tickCount < escapeUntil;
    }
    private static final float HIT_DAMAGE = 20f;
    private final BowlReturn bowlReturn = new BowlReturn();
    private boolean walkingHome;

    private static float impactDamage(Mob target) {
        // Only compensate the two innate armor points of ordinary zombies.
        return target.getType() == EntityType.ZOMBIE ? HIT_DAMAGE / (1f - .4f / 25f) : HIT_DAMAGE;
    }

    private boolean followingPlayer;
    private int followStall,lastFollowTick=-100;
    private Vec3 progressMark;
    private double followPace;
    double trainPace(){return followPace;}
    @Override public boolean shouldTryTeleportToOwner() {
        if(followingPlayer && followStall<50 && getOwner()!=null && distanceToSqr(getOwner())<484)return false;
        return !Homes.local(this) && !rolling() && !bowlReturn.pending() && super.shouldTryTeleportToOwner();
    }

    private void updateBowlReturn() {
        if (!bowlReturn.pending()) return;
        if(Homes.local(this)){bowlReturn.begin(false);return;}
        LivingEntity owner = getOwner();
        if (owner == null || !owner.isAlive() || unableToMoveToOwner() || !isAlive() || isNoAi()) {
            bowlReturn.begin(false);
            return;
        }
        if (remain > 0 || patLeft > 0 || impactScramble()) return;
        if (bowlReturn.tick(distanceTo(owner), hasLineOfSight(owner), walkingHome && !escaping())) {
            tryToTeleportToOwner();
            if (distanceToSqr(owner) <= 25 && hasLineOfSight(owner)) bowlReturn.begin(false);
        }
    }

    private final class BowlReturnGoal extends Goal {
        private int routeAt;
        BowlReturnGoal() { setFlags(java.util.EnumSet.of(Flag.MOVE,Flag.LOOK)); }
        @Override public boolean canUse() {
            return bowlReturn.pending() && missLandingTicks == 0 && !escaping() && !restingPet() && remain == 0
                && getOwner() != null && !unableToMoveToOwner();
        }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public void start() {
            walkingHome = true;
            routeAt = 0;
            entityData.set(ACTIVITY, FREE);
        }
        @Override public void tick() {
            LivingEntity owner = getOwner();
            if (owner == null) return;
            walkingHome = true;
            getLookControl().setLookAt(owner,35,25);
            if (tickCount >= routeAt) {
                routeAt = tickCount + 8;
                getNavigation().moveTo(owner,1.15);
            }
        }
        @Override public void stop() {
            walkingHome = false;
            getNavigation().stop();
        }
    }
    private int rollAge, nextLaunch, missLandingTicks;
    private double rollY;
    private Vec3 heading = Vec3.ZERO;
    private Player launcher;
    private boolean rolling() { return entityData.get(ROLLING); }

    void launch(Player player) {
        if (!isAlive() || rolling() || isNoAi() || isPassenger() || isVehicle() || isLeashed()
                || isInWater() || isInLava() || tickCount < nextLaunch || (remain > 0 && entityData.get(FLOOR) >= HAND_MEAL)) return;
        pauseHere();
        remain = patLeft = 0;
        entityData.set(FLOOR, 0);
        entityData.set(PATTED, false);
        setInSittingPose(false);
        heading = Vec3.directionFromRotation(0, player.getYRot());
        bowlReturn.begin(false);
        if (impactScramble()) {
            scareCenter = null;
            escapeUntil = 0;
        }
        walkingHome = false;
        launcher = player;
        rollAge = missLandingTicks = 0;
        nextLaunch = tickCount + 40;
        rollY = .29;
        setJumping(false);
        clearGrudge();
        entityData.set(ROLLING, true);
        level().broadcastEntityEvent(this,ROLL_VOICE);
        faceRoll();
        setDeltaMovement(heading.scale(.94).add(0,rollY,0));
        hurtMarked = true;
    }
    private void faceRoll() {
        float yaw = (float)Math.toDegrees(Math.atan2(-heading.x,heading.z));
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }
    @Override public boolean isEffectiveAi() {
        return super.isEffectiveAi() && !rolling();
    }
    @Override public float maxUpStep() {
        return rolling() ? 0 : super.maxUpStep();
    }
    private boolean validPin(Mob mob) {
        // All mobs, including pets and other dolls. Players are outside the Mob query.
        return mob != this && mob.isAlive() && !mob.isSpectator();
    }
    private void finishRoll(boolean impact, Mob pin) {
        entityData.set(ROLLING, false);
        Player player = launcher;
        launcher = null;
        bowlReturn.begin(isTame() && isAlive() && !isOrderedToSit() && !isPassenger());
        walkingHome = false;
        setDeltaMovement(0,Math.min(0,rollY),0);
        hurtMarked = true;
        cooldown = 100;
        nextScan = 0;
        if (!impact || !isAlive()) return;
        if (pin != null && pin.hurt(damageSources().thrown(this, player),impactDamage(pin))) {
            pin.knockback(.45,-heading.x,-heading.z);
        }
        ((ServerLevel)level()).sendParticles(ParticleTypes.POOF,getX(),getY()+.35,getZ(),6,.16,.12,.16,.025);
        playSound(net.minecraft.sounds.SoundEvents.WOOL_HIT,1f,.8f);
        hurt(damageSources().flyIntoWall(),1f);
        if (!isAlive()) return;
        frighten();
        // With no surviving target, scramble around the impact rather than chasing a dead entity.
        threat = pin != null && pin.isAlive() ? pin : null;
        scareCenter = threat == null ? position() : null;
        escapeUntil = tickCount + (threat == null ? IMPACT_SCRAMBLE_TICKS : ESCAPE_TICKS);
        nextRoute = 0;
    }
    static double rollSpeed(int tick) {
        return .94 - .033*tick;
    }
    @Override public void travel(Vec3 input) {
        if (!rolling() || level().isClientSide) {
            super.travel(input);
            return;
        }
        faceRoll();
        double speed = rollSpeed(rollAge);
        int slices = (int)Math.ceil(speed / .16);
        Vec3 part = heading.scale(speed).add(0,rollY,0).scale(1.0/slices);
        boolean grounded = false;
        for (int n=0; n<slices; n++) {
            move(MoverType.SELF,part);
            grounded |= onGround();
            if (horizontalCollision) {
                finishRoll(true,null);
                return;
            }
            Mob pin = level().getEntitiesOfClass(Mob.class,getBoundingBox(),this::validPin)
                .stream().min(java.util.Comparator.comparingDouble(m -> distanceToSqr(m))).orElse(null);
            if (pin != null) {
                finishRoll(true,pin);
                return;
            }
            if (isInWater() || isInLava() || !isAlive()) {
                finishRoll(false,null);
                return;
            }
        }
        rollY = grounded ? -.08 : Math.max(-.85,rollY-.08);
        if (++rollAge >= ROLL_TICKS) {
            finishRoll(false,null);
            // Only a full-distance miss earns a pratfall. Interrupted rolls never do.
            missLandingTicks = 20;
        }
        else setDeltaMovement(heading.scale(rollSpeed(rollAge)).add(0,rollY,0));
    }


    private int escapeUntil;
    private Entity threat;
    private int nextRoute;
    private Vec3 scareCenter;
    private int stepTicks;

    static int stepWindow(int previous, double dx, double dz) {
        double d2 = dx*dx + dz*dz;
        if (d2 > 4) return 0; // Ignore teleports.
        return d2 > .000025 ? 3 : Math.max(0, previous - 1);
    }

    static boolean localNode(double originSq, double ownerSq, double height) {
        return originSq <= 4.5 * 4.5 && ownerSq <= 9 * 9 && Math.abs(height) <= 2;
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive()) {
            Homes.alarm(this);
            level().broadcastEntityEvent(this,isTame()?HURT_VOICE:WILD_HIT);
            if (rolling()) finishRoll(false,null);
            frighten();
            nextScan = 0;
            if (source.getEntity() == null) return true;
            if (impactScramble()) scareCenter = null;
            threat = source.getEntity();
            boolean ownerScare = threat instanceof Player player && isOwnedBy(player) && !isOrderedToSit();
            if (!ownerScare) scareCenter = null;
            else if (scareCenter == null || tickCount >= escapeUntil) scareCenter = position();
            escapeUntil = tickCount + ESCAPE_TICKS;
            nextRoute = 0;
        }
        return hit;
    }

    private final class EscapeGoal extends Goal {
        EscapeGoal() { setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            return escaping() && !isPassenger() && !isOnFire() && isAlive();
        }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() {
            entityData.set(ACTIVITY, FLEEING);
            nextRoute = 0;
        }
        private boolean waitingForPath;
        private boolean nearby(Vec3 point) {
            Vec3 delta = point.subtract(scareCenter);
            if (threat == null) return delta.horizontalDistanceSqr() <= 3.6*3.6 && Math.abs(delta.y) <= 2;
            return localNode(delta.horizontalDistanceSqr(), point.distanceToSqr(threat.position()), delta.y);
        }
        private void scramble() {
            var nav = getNavigation();
            if (tickCount < nextRoute && (!nav.isDone() || waitingForPath)) return;
            waitingForPath = true;
            nextRoute = tickCount + 3;
            if (threat != null && (!threat.isAlive() || threat.level() != level() || threat.distanceToSqr(Tensura.this) > 100)) {
                escapeUntil = tickCount;
                nav.stop();
                return;
            }
            // Sample around the original impact, not each successive endpoint.
            for (int attempt = 0; attempt < 8; attempt++) {
                double angle = random.nextDouble() * Math.PI * 2;
                double radius = threat == null ? 1.7 + random.nextDouble() * 1.25 : 1.6 + random.nextDouble() * 2.1;
                Vec3 point = scareCenter.add(Math.cos(angle)*radius, 0, Math.sin(angle)*radius);
                if (point.subtract(position()).horizontalDistanceSqr() < 4 || !nearby(point)) continue;
                var dest = net.minecraft.core.BlockPos.containing(point);
                if (level().getBlockState(dest.below()).isAir()) dest = dest.below();
                if (level().getBlockState(dest).isSolidRender(level(), dest)) dest = dest.above();
                if (!nav.isStableDestination(dest) || !level().getFluidState(dest).isEmpty()) continue;
                var path = nav.createPath(dest, 0);
                if (path == null || !path.canReach() || path.getNodeCount() < 2) continue;
                boolean inside = true;
                for (int n = 1; n < path.getNodeCount(); n++) {
                    if (!nearby(Vec3.atBottomCenterOf(path.getNodePos(n)))) {
                        inside = false;
                        break;
                    }
                }
                if (inside && nav.moveTo(path, ESCAPE_SPEED)) {
                    waitingForPath = false;
                    nextRoute = tickCount + (threat == null ? 5 + random.nextInt(3) : 7 + random.nextInt(4));
                    return;
                }
            }
            nav.stop();
        }
        @Override public void tick() {
            if (entityData.get(ACTIVITY) != FLEEING) entityData.set(ACTIVITY, FLEEING);
            if (!dangers.isEmpty()) {
                fleeMonsters();
                return;
            }
            if (scareCenter != null) {
                scramble();
                return;
            }
            var nav = getNavigation();
            if (tickCount < nextRoute && !nav.isDone()) return;
            Vec3 target = null;
            if (threat != null && threat.isAlive() && threat.level() == level()) {
                target = LandRandomPos.getPosAway(Tensura.this, 12, 4, threat.position());
            }
            if (target == null || !nav.moveTo(target.x, target.y, target.z, ESCAPE_SPEED)) {
                target = LandRandomPos.getPos(Tensura.this, 9, 4);
                if (target != null) nav.moveTo(target.x, target.y, target.z, ESCAPE_SPEED);
            }
            nextRoute = tickCount + 15;
        }
        @Override public void stop() {
            getNavigation().stop();
            entityData.set(ACTIVITY, FREE);
            if (tickCount >= escapeUntil) { threat = null; scareCenter = null; }
        }
    }

    private static final int HAND_MEAL = 3, GROUND_MEAL = 4, FETCH = 4, FETCH_FOOD=5;
    private static final RawAnimation HAND_EAT = RawAnimation.begin().thenPlay("eat_hand");
    private static final RawAnimation GROUND_EAT = RawAnimation.begin().thenPlay("eat_ground");
    private static final RawAnimation DASH = RawAnimation.begin().thenLoop("snack_dash");
    private int snackDelay;
    private static final int OTHER_MEAL=5;
    private ItemStack mealItem=ItemStack.EMPTY;
    private boolean paidMeal;
    boolean otherMeal(){return entityData.get(FLOOR)==OTHER_MEAL;}
    @Override public void tame(Player player){
        super.tame(player);
        if(level() instanceof ServerLevel w && isTame()){
            TensuraFamilies.of(w).adopt(w,this);
        }
    }
    @Override public void remove(RemovalReason reason){
        if(reason.shouldDestroy() && level() instanceof ServerLevel w){Homes.release(this);TensuraFamilies.of(w).disband(getUUID());}
        super.remove(reason);
    }
    private boolean edible(ItemStack stack){
        return DollFood.safe(stack,this);
    }
    private boolean accepts(ItemStack stack){
        return stack.is(DollUniverse.CHIPS.get()) || (getHealth()<getMaxHealth() && edible(stack));
    }
    private ItemStack containerFor(ItemStack food){
        if(food.is(net.minecraft.world.item.Items.HONEY_BOTTLE))return new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE);
        if(food.is(Items.MUSHROOM_STEW) || food.is(Items.RABBIT_STEW)
            || food.is(Items.BEETROOT_SOUP) || food.is(Items.SUSPICIOUS_STEW))return new ItemStack(Items.BOWL);
        var properties=food.getFoodProperties(this);
        return properties==null?ItemStack.EMPTY:properties.usingConvertsTo().map(ItemStack::copy).orElse(ItemStack.EMPTY);
    }
    @Override public boolean isFood(ItemStack food) { return false; }
    @Override public AgeableMob getBreedOffspring(ServerLevel world, AgeableMob other) { return null; }

    private boolean ready() {
        return !rolling() && safeFloor() && !isNoAi() && remain == 0 && tickCount >= snackDelay
            && !escaping() && entityData.get(ACTIVITY) != FLEEING;
    }

    private void beginMeal(Entity source,int kind,ItemStack portion,boolean paid) {
        mealItem=portion;paidMeal=paid;
        if(!portion.is(DollUniverse.CHIPS.get()))kind=OTHER_MEAL;
        clearGrudge();
        pauseHere();
        patLeft = 0;
        entityData.set(PATTED, false);
        setInSittingPose(false);
        lookAt(source, 360, 90);
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
        getNavigation().stop();
        setSpeed(0);
        setDeltaMovement(0, getDeltaMovement().y, 0);
        walking = resting = 0;
        entityData.set(ACTIVITY, FREE);
        entityData.set(FLOOR, kind);
        remain = 89;
    }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() || !edible(stack) || (isTame() && !isOwnedBy(player)))
            return InteractionResult.PASS;
        if (!level().isClientSide && ready()) {
            boolean paid=!player.getAbilities().instabuild;
            ItemStack portion=stack.copyWithCount(1);
            if(paid)stack.shrink(1);
            if(!isTame() && portion.is(DollUniverse.CHIPS.get()))tame(player);
            beginMeal(player,HAND_MEAL,portion,paid);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private final class GroundSnackGoal extends Goal {
        private ItemEntity item;
        private int scan, end, route;
        GroundSnackGoal() { setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        private boolean valid(ItemEntity it) {
            return it != null && it.isAlive() && it.onGround() && !it.hasPickUpDelay()
                && accepts(it.getItem()) && distanceToSqr(it) <= 64
                && it.getPersistentData().getLong("DollRestUntil") <= level().getGameTime()
                && hasLineOfSight(it);
        }
        @Override public boolean canUse() {
            if (upset() || restingPet() || tickCount < scan || !ready()) return false;
            scan = tickCount + 8;
            item = null;
            for (ItemEntity it : level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(8,2,8))) {
                if (valid(it) && (item == null || distanceToSqr(it) < distanceToSqr(item))) item = it;
            }
            return item != null;
        }
        @Override public boolean canContinueToUse() {
            return !upset() && !restingPet() && remain == 0 && tickCount < end && tickCount >= escapeUntil && !isInWater() && valid(item);
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() {
            end = tickCount + 90;
            route = 0;
            entityData.set(ACTIVITY,item.getItem().is(DollUniverse.CHIPS.get())?FETCH:FETCH_FOOD);
        }
        @Override public void tick() {
            if (!valid(item) || remain > 0) return;
            getLookControl().setLookAt(item, 35, 30);
            if (distanceToSqr(item) <= .88 && ready()) {
                ItemStack rest = item.getItem().copy();
                rest.shrink(1);
                beginMeal(item,GROUND_MEAL,item.getItem().copyWithCount(1),true);
                if (rest.isEmpty()) item.discard();
                else {
                    item.setItem(rest);
                    item.getPersistentData().putLong("DollRestUntil",level().getGameTime()+110);
                }
            } else if (--route <= 0) {
                getNavigation().moveTo(item,1.55);
                route = 8;
            }
        }
        @Override public void stop() {
            getNavigation().stop();
            item = null;
            scan = tickCount + 15;
            entityData.set(ACTIVITY, FREE);
        }
    }

    private static final EntityDataAccessor<Boolean> NAPPING = SynchedEntityData.defineId(Tensura.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> PATTED = SynchedEntityData.defineId(Tensura.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation SIT = RawAnimation.begin().thenLoop("sit");
    private static final RawAnimation PILLOW_NAP = RawAnimation.begin().thenLoop("pillow_nap");
    private static final RawAnimation NAP = RawAnimation.begin().thenLoop("nap");
    private static final RawAnimation PAT = RawAnimation.begin().thenPlay("pat");
    private static final RawAnimation SEATED_PAT = RawAnimation.begin().thenPlay("seated_pat");
    private static final EntityDataAccessor<Integer> GRUDGE=SynchedEntityData.defineId(Tensura.class,EntityDataSerializers.INT);
    private static final RawAnimation GRUMPY=RawAnimation.begin().thenLoop("grumpy");
    private final TensuraTouch touches=new TensuraTouch();
    private int grudgeUntil,patLeft,quiet;
    private static final byte BELLY_PULSE=114;
    private int pulseStart=-20;
    float bellyPulse(float partial){return TensuraTouch.pulse(tickCount-pulseStart+partial);}
    int grudge(){return entityData.get(GRUDGE);}
    private void clearGrudge(){
        touches.reset();entityData.set(GRUDGE,0);
    }
    private void complain(int mood){
        entityData.set(GRUDGE,mood);
        grudgeUntil=tickCount+(mood==2?180:90);
        walking=resting=quiet=0;
    }
    private boolean restingPet() { return isOrderedToSit() || patLeft > 0; }

    private void pauseHere() {
        getNavigation().stop();
        setSpeed(0);
        walking = resting = quiet = 0;
        entityData.set(NAPPING, false);
        entityData.set(ACTIVITY, FREE);
    }
    private void updateRest() {
        boolean safe = remain == 0 && safeFloor() && !escaping()
            && entityData.get(ACTIVITY) != FLEEING;
        if (!safe) patLeft = 0;
        else if (patLeft > 0) patLeft--;
        entityData.set(PATTED, patLeft > 0);
        boolean seated = safe && (isOrderedToSit() || GoHome.atBed(this));
        setInSittingPose(seated);
        if (seated && grudge()==0 && !upset() && patLeft == 0 && (GoHome.atBed(this) || level().isNight() && level().dimensionType().hasSkyLight())) {
            if (quiet < 80) quiet++;
        } else quiet = 0;
        entityData.set(NAPPING, pillow() || quiet >= 80);
    }
    @Override public InteractionResult interactAt(Player player, Vec3 hit, InteractionHand hand) {
        if (!isOwnedBy(player) || player.isShiftKeyDown() || hand != InteractionHand.MAIN_HAND
            || !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty())
            return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (rolling() || remain > 0 || !safeFloor()) return InteractionResult.CONSUME;
        var part=TensuraTouch.part(hit.x,hit.y,hit.z,yBodyRot,isInSittingPose(),touches.repeating(tickCount) || grudge()==2 || upset());
        boolean head=part==TensuraTouch.Part.HEAD;
        if(part==TensuraTouch.Part.SIDE)return InteractionResult.PASS;
        if(part==TensuraTouch.Part.BELLY){
            if(!escaping() && !entityData.get(NAPPING) && mama()==null && playPose()==0){
                patLeft=0;entityData.set(PATTED,false);
                pauseHere();
                level().broadcastEntityEvent(this,BELLY_PULSE);
                // Extend the current expression without leaving and re-entering its voice cue.
                if(grudge()==2)grudgeUntil=tickCount+180;
                else if(upset())cryLeft=Math.max(cryLeft,160);
                else {
                    int result=touches.touch(tickCount);
                    if(result!=0)complain(result);
                }
            }
            return InteractionResult.CONSUME;
        }
        if (head && upset()) {
            scanDanger();
            if (!dangers.isEmpty()) return InteractionResult.CONSUME;
            escapeUntil = cryLeft = 0;
            calmUntil = tickCount + 45;
            threat = null;
            scareCenter = null;
            entityData.set(UPSET, false);
        } else if (escaping() || entityData.get(ACTIVITY) == FLEEING) return InteractionResult.CONSUME;
        if(head)clearGrudge();
        pauseHere();
        if (head) {
            patLeft = 30;
            level().broadcastEntityEvent(this,BELLY_PULSE);
            entityData.set(PATTED, true);
            ((ServerLevel)level()).sendParticles(ParticleTypes.HEART,getX(),getY()+(isOrderedToSit()?.81:.94),getZ(),3,.11,.04,.11,.01);
        } else {
            patLeft = 0;
            entityData.set(PATTED, false);
            setOrderedToSit(!isOrderedToSit());
            if(isOrderedToSit())level().broadcastEntityEvent(this,SIT_VOICE);
            setInSittingPose(isOrderedToSit());
        }
        return InteractionResult.CONSUME;
    }

    private int remain, cooldown = 160, walking, resting;

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(MAMA,-1);data.define(PILLOW,false);data.define(SOCIAL,0);data.define(BOUNCE_START,-1L);
        data.define(ROLLING, false);
        data.define(FLOOR, 0);
        data.define(ACTIVITY, FREE);
        data.define(UPSET, false);data.define(GRUDGE,0);
        data.define(NAPPING, false);
        data.define(PATTED, false);data.define(WATCH,false);
    }

    private static final EntityDataAccessor<Integer> SOCIAL=SynchedEntityData.defineId(Tensura.class,EntityDataSerializers.INT);
    private static final RawAnimation TRAMPOLINE=RawAnimation.begin().thenPlayAndHold("trampoline");
    int playPose(){return entityData.get(SOCIAL);}
    private static final EntityDataAccessor<Long> BOUNCE_START=SynchedEntityData.defineId(Tensura.class,EntityDataSerializers.LONG);
    void playPose(int mode){
        entityData.set(BOUNCE_START,mode==3?level().getGameTime():-1L);
        entityData.set(SOCIAL,mode);
    }
    float trampolinePulse(float partial){
        return playPose()==3?PlayArc.compression(level().getGameTime()-entityData.get(BOUNCE_START)+partial):0;
    }
    final FamilyTrail trail=new FamilyTrail();
    private long nextBall;
    private boolean tending;
    boolean tendingNest(){return tending;}
    boolean canReturnHome(){return !rolling() && !escaping() && remain==0 && mama()==null && playPose()==0;}
    @Override public boolean isCurrentlyGlowing(){return level().isClientSide && NestMenu.highlight==this || super.isCurrentlyGlowing();}
    private final class TideCare extends Goal {
        private int scan,until,age,slot;
        private boolean laying,forced;
        private Homes.Nest bed;
        private final GoHome.Route route=new GoHome.Route();
        TideCare(){setFlags(java.util.EnumSet.of(Flag.MOVE,Flag.LOOK));}
        private boolean safe(){
            return Homes.local(Tensura.this) && !Homes.recalling(Tensura.this) && !GoHome.night(Tensura.this)
                && canReturnHome() && !isOrderedToSit() && !isLeashed() && !isPassenger() && !isInWater()
                && !isOnFire() && !upset() && patLeft==0 && grudge()==0 && !familyBusy && hurtTime==0;
        }
        public boolean canUse(){
            forced=getTags().contains("tensura_ball");
            if(!onGround() || !safe() || !forced && tickCount<scan)return false;
            scan=tickCount+40;
            bed=Homes.get(Tensura.this);
            if(bed==null || !bed.tide || !bed.here(Tensura.this) || !getUUID().equals(bed.ids[0])
                || !level().hasChunkAt(bed.pos))return false;
            long now=level().getGameTime();
            slot=bed.vacancy();
            if(slot>0 && TensuraFamilies.of((ServerLevel)level()).room(bed)>0 && (forced || now>=nextBall)){
                boolean attempt=forced || nextBall!=0 && random.nextInt(20)==0;
                nextBall=now+1200;
                if(attempt){laying=true;return true;}
            }
            if(random.nextInt(15)!=0)return false;
            int start=random.nextInt(5);
            for(int k=0;k<5;k++){
                slot=1+(start+k)%5;
                if(bed.eggs[slot]>0){laying=false;return true;}
            }
            return false;
        }
        public void start(){tending=true;age=0;until=tickCount+600;route.reset();}
        public boolean requiresUpdateEveryTick(){return true;}
        public boolean canContinueToUse(){
            return tickCount<until && safe() && Homes.get(Tensura.this)==bed && bed.here(Tensura.this)
                && (laying?!bed.taken(slot):bed.eggs[slot]>0);
        }
        public void tick(){
            var w=(ServerLevel)level();
            var stand=bed.spot(getUUID());
            var pad=bed.pad(slot);
            if(!w.hasChunkAt(pad) || GoHome.unsafe(Tensura.this,stand)){until=0;return;}
            // MoveControl consumes its target every tick. Route throttles path searches internally.
            if(!onGround() || !w.getBlockState(blockPosition()).is(bed.block()) || distanceToSqr(stand)>(age==0?.25:.81)){
                route.walk(Tensura.this,stand,distanceToSqr(stand)>2.56?1.55:1.05);
                return;
            }
            getNavigation().stop();setSpeed(0);
            alignPlush((float)Math.toDegrees(Math.atan2(getX()-pad.getX()-.5,pad.getZ()+.5-getZ())));
            watchFamily(true);
            age++;
            if(laying && age==26){
                int limit=forced || random.nextInt(5)!=0?5:1;
                int made=0;
                for(int i=1;i<bed.size() && made<limit;i++){
                    if(!bed.taken(i) && CottonNest.placeBall(w,bed,i)){
                        if(made++==0)slot=i;
                        CottonNest.hearts(w,bed.pad(i),5);
                    }
                }
                if(made==0){until=0;return;}
                removeTag("tensura_ball");laying=false;nextBall=w.getGameTime()+72000;
            }
            if(!laying && (age==34 || age==53))CottonNest.hearts(w,pad,2);
            if(age>=68)until=0;
        }
        public void stop(){tending=false;watchFamily(false);getNavigation().stop();route.reset();bed=null;}
    }
    boolean napping(){return entityData.get(NAPPING);}
    boolean watching(){return entityData.get(WATCH);}
    boolean familyBusy;
    private static final EntityDataAccessor<Boolean> WATCH=SynchedEntityData.defineId(Tensura.class,EntityDataSerializers.BOOLEAN);
    private static final RawAnimation WATCHING=RawAnimation.begin().thenLoop("watch_family");
    void watchFamily(boolean flag){entityData.set(WATCH,flag);}
    boolean canPlayTag(){return !tending && !familyBusy && familyReady();}
    boolean familyReady(){
        return grudge()==0 && mama()==null && isAlive() && !isNoAi() && !rolling() && !bowlReturn.pending() && missLandingTicks==0
            && remain==0 && !escaping() && !upset() && !restingPet() && !isLeashed()
            && !isInWater() && !isOnFire() && !isInLava() && !isPassenger() && !isVehicle()
            && hurtTime==0 && entityData.get(ACTIVITY)==FREE
            && !Homes.recalling(this) && !(Homes.local(this) && GoHome.night(this)) && (Homes.local(this) || getOwner()==null || distanceToSqr(getOwner())<81);
    }

    private static final EntityDataAccessor<Integer> MAMA=SynchedEntityData.defineId(Tensura.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> PILLOW=SynchedEntityData.defineId(Tensura.class,EntityDataSerializers.BOOLEAN);
    boolean pillow(){return entityData.get(PILLOW);}
    MamaAnon mama(){
        int id=entityData.get(MAMA);
        return id>=0 && level().getEntity(id) instanceof MamaAnon m && m.withPlush(this)?m:null;
    }
    void alignPlush(float yaw){setYRot(yaw);setYBodyRot(yaw);setYHeadRot(yaw);}
    void restAfterGame(){
        long now=level().getGameTime();
        playCooldown.rest(now,getRandom().nextInt(PlayCooldown.RANGE+1));
        for(Tensura other:level().getEntitiesOfClass(Tensura.class,getBoundingBox().inflate(PlayCooldown.RANGE_BLOCKS),
                t->t!=this && distanceToSqr(t)<=PlayCooldown.RANGE_SQ)){
            other.playCooldown.pauseNearby(now);
        }
    }
    boolean areaOpen(){
        long now=level().getGameTime();
        return playCooldown.ready(now) && level().getEntitiesOfClass(BabyTensura.class,
            getBoundingBox().inflate(PlayCooldown.RANGE_BLOCKS),b->distanceToSqr(b)<=PlayCooldown.RANGE_SQ
            && (b.game!=null || b.playRest.recent(now))).isEmpty() && level().getEntitiesOfClass(Tensura.class,
            getBoundingBox().inflate(PlayCooldown.RANGE_BLOCKS),t->t!=this && distanceToSqr(t)<=PlayCooldown.RANGE_SQ
            && (t.playPose()!=0 || t.mama()!=null || t.playCooldown.recent(now))).isEmpty();
    }
    boolean inviteMama(boolean babies){
        if(!safeFloor() || !level().noCollision(this,getBoundingBox().expandTowards(0,.55,0)))return false;
        int r=PlayCooldown.RANGE_BLOCKS;
        var moms=level().getEntitiesOfClass(MamaAnon.class,getBoundingBox().inflate(r,3,r),
            m->distanceToSqr(m)<=PlayCooldown.RANGE_SQ && m.canVisit(this));
        if(moms.isEmpty() || babies && !random.nextBoolean())return false;
        moms.get(random.nextInt(moms.size())).invite(this);
        return true;
    }
    boolean freeForMama(boolean forced){
        if(mama()!=null || playPose()!=0 || !canPlayTag() || !safeFloor()
            || !level().noCollision(this,getBoundingBox().expandTowards(0,.55,0)))return false;
        return forced || areaOpen();
    }
    void reserveMama(MamaAnon m){entityData.set(MAMA,m.getId());getNavigation().stop();}
    boolean stillWithMama(MamaAnon m){
        return mama()==m && isAlive() && !isRemoved() && !isNoAi() && safeFloor() && !upset()
            && !rolling() && !escaping() && !restingPet() && !isLeashed() && remain==0
            && entityData.get(ACTIVITY)==FREE && !Homes.recalling(this) && !(Homes.local(this) && GoHome.night(this)) && (Homes.local(this) || getOwner()==null || distanceToSqr(getOwner())<81);
    }
    void releaseMama(MamaAnon m,boolean played){
        if(entityData.get(MAMA)!=m.getId())return;
        entityData.set(MAMA,-1);
        entityData.set(PILLOW,false);
        if(played){
            restAfterGame();
            if(patLeft==0 && isAlive() && !rolling() && remain==0 && !isOrderedToSit())cryAfterPlay();
        }
    }
    private final class PillowGoal extends Goal {
        private MamaAnon sleeper;
        private int next,limit;
        PillowGoal(){setFlags(java.util.EnumSet.of(Flag.MOVE,Flag.LOOK));}
        private boolean safe(){
            return isAlive() && !isNoAi() && !isVehicle() && !isPassenger() && !isLeashed()
                && !rolling() && !bowlReturn.pending() && missLandingTicks==0 && !upset()
                && !escaping() && patLeft==0 && remain==0 && !isInWater() && !isOnFire() && !isInLava()
                && playPose()==0 && entityData.get(ACTIVITY)==FREE && hurtTime==0 && level().isNight()
                && (isOrderedToSit() || getOwner()==null || distanceToSqr(getOwner())<64);
        }
        private boolean close(MamaAnon m){
            return distanceToSqr(m)<=1.21 && Math.abs(m.getY()-getY())<.36 && onGround();
        }
        public boolean canUse(){
            if(tickCount<next || mama()!=null || !safe())return false;
            next=tickCount+40;
            sleeper=level().getEntitiesOfClass(MamaAnon.class,getBoundingBox().inflate(4,1,4),
                m->m.canPillow() && !m.hasPlush() && distanceToSqr(m)<16 && hasLineOfSight(m)
                    && (!isOrderedToSit() || close(m)))
                .stream().min(java.util.Comparator.comparingDouble(m->distanceToSqr(m))).orElse(null);
            return sleeper!=null;
        }
        public void start(){
            sleeper.linkPlush(Tensura.this);reserveMama(sleeper);limit=tickCount+100;
        }
        public boolean canContinueToUse(){
            return safe() && sleeper!=null && mama()==sleeper && sleeper.canPillow() && hasLineOfSight(sleeper)
                && (pillow()?close(sleeper):tickCount<limit && (!isOrderedToSit() || close(sleeper)));
        }
        public void tick(){
            if(!close(sleeper)){
                if(getNavigation().isDone()){
                    getNavigation().moveTo(sleeper,.85);
                    if(getNavigation().isDone() && distanceToSqr(sleeper)<3 && hasLineOfSight(sleeper))
                        getMoveControl().setWantedPosition(sleeper.getX(),sleeper.getY(),sleeper.getZ(),.6);
                }
                return;
            }
            getNavigation().stop();
            if(!pillow()){
                // Bring the actual footprint and its shadow alongside the sleeping doll.
                Vec3 toward=sleeper.position().subtract(position()).multiply(1,0,1);
                double gap=toward.length()-PlushMotion.PILLOW_GAP;
                if(!isOrderedToSit() && gap>.025 && Math.abs(sleeper.getY()-getY())<.05 && tickCount<limit-12){
                    Vec3 step=toward.normalize().scale(Math.min(.085,gap));
                    var box=getBoundingBox().move(step);
                    if(level().noCollision(Tensura.this,box) && !level().noCollision(Tensura.this,box.move(0,-.04,0))){
                        move(MoverType.SELF,step.add(0,-.01,0));
                        return;
                    }
                }
                float angle=(float)Math.toDegrees(Math.atan2(sleeper.getX()-getX(),getZ()-sleeper.getZ()));
                sleeper.setYRot(angle);sleeper.setYBodyRot(angle);sleeper.setYHeadRot(angle);
                entityData.set(PILLOW,true);
            }
            alignPlush(PlushMotion.pillowYaw(sleeper.yBodyRot));
        }
        public void stop(){
            if(sleeper!=null){releaseMama(sleeper,false);sleeper.unlinkPlush(Tensura.this);}
            sleeper=null;next=tickCount+60;getNavigation().stop();
        }
    }
    static java.util.function.BiConsumer<Tensura,String> voiceHandler=(t,key)->{};
    Runnable stopVoice=()->{};
    java.util.function.BooleanSupplier voiceBusy=()->false;
    String activeVoice="",lastCue="";
    private int nextIdleVoice;
    private static final byte GREET=115, WILD_HIT=116;
    private boolean visiblePlayer;
    private int absentChecks, greetAt, greetCooldown;

    private void encounter(){
        if(isTame() || !isAlive() || isNoAi() || isSilent() || escaping() || upset()
                || rolling() || entityData.get(NAPPING) || pillow() || hurtTime>0){
            greetAt=0;
            return;
        }
        if(tickCount%10==1){
            boolean near=false;
            for(Player player:level().players()){
                if(player.isAlive() && !player.isSpectator() && !player.isInvisible()
                        && distanceToSqr(player)<=64 && hasLineOfSight(player)){
                    near=true;
                    break;
                }
            }
            if(near){
                if(!visiblePlayer && tickCount>=greetCooldown)greetAt=tickCount+2+random.nextInt(22);
                absentChecks=0;
                visiblePlayer=true;
            }else{
                greetAt=0;
                if(++absentChecks>=8)visiblePlayer=false;
            }
        }
        if(greetAt>0 && tickCount>=greetAt){
            greetAt=0;
            greetCooldown=tickCount+1200;
            level().broadcastEntityEvent(this,GREET);
        }
    }
    private static final byte MONSTER_VOICE=110, HURT_VOICE=111, SIT_VOICE=112, ROLL_VOICE=113;
    @Override public void handleEntityEvent(byte code){
        if(code==BELLY_PULSE){pulseStart=tickCount;return;}
        String cue=switch(code){
            case MONSTER_VOICE -> "flee";
            case GREET -> "encounter";
            case WILD_HIT -> "wild_hit";
            case HURT_VOICE -> "hurt";
            case SIT_VOICE -> "sit";
            case ROLL_VOICE -> "roll";
            default -> null;
        };
        if(cue==null)super.handleEntityEvent(code);
        else if(level().isClientSide && isAlive())voiceHandler.accept(this,cue);
    }
    private String voiceCue(){
        if(!isAlive())return "death";
        if(isSilent() || entityData.get(NAPPING) || pillow() || rolling())return "";
        int floor=entityData.get(FLOOR),activity=entityData.get(ACTIVITY);
        if(floor==2)return "trip";
        if(floor==OTHER_MEAL)return "eat";
        if(floor!=0 || activity==FLEEING || hurtTime>0 || entityData.get(PATTED))return "";
        MamaAnon m=mama();
        if(playPose()>=2 || m!=null && (m.fun()==MamaAnon.DRUM || m.fun()==MamaAnon.SNUGGLE))return "play";
        if(grudge()==2)return "tantrum";
        if(grudge()==1)return "belly";
        if(upset())return "sad";
        if(activity==APPROACH || activity==BEGGING)return "beg";
        if(isInSittingPose() || activity!=FREE || playPose()!=0 || m!=null || isPassenger() || isInWater())return "";
        return "idle";
    }
    private boolean wasPatted;
    boolean wildCryPending, wildReaction;
    private void updateVoice(){
        boolean patted=entityData.get(PATTED);
        if(patted && !wasPatted)TensuraPriority.comfort(this);
        wasPatted=patted;
        // Advance on the actual audio channel ending, independent of server tick rate.
        if(wildCryPending && !voiceBusy.getAsBoolean()){
            wildCryPending=false;
            if(isAlive() && !isSilent())voiceHandler.accept(this,"wild_cry");
        }
        if(!upset() && !wildCryPending && !voiceBusy.getAsBoolean())wildReaction=false;
        String cue=voiceCue();
        if(wildReaction && cue.equals("sad"))cue="";
        if(cue.equals("idle")){
            if(nextIdleVoice==0)nextIdleVoice=120+random.nextInt(121);
            if(nextIdleVoice>1)nextIdleVoice--;
            else if(!voiceBusy.getAsBoolean()){
                voiceHandler.accept(this,cue);
                nextIdleVoice=300+random.nextInt(301);
            }
        }else if(!cue.isEmpty() && !cue.equals(lastCue)){
            // Only defer sustained states while still relevant, never queue stale actions.
            if(voiceBusy.getAsBoolean() && (cue.equals("sad") || cue.equals("beg") || cue.equals("play") || cue.equals("tantrum") || cue.equals("eat") || cue.equals("belly"))){
                lastCue="";
                return;
            }
            voiceHandler.accept(this,cue);
        }
        lastCue=cue;
    }

    private boolean safeFloor() {
        return onGround() && !isInWater() && !isInLava() && !isPassenger()
            && !isVehicle() && !isOnFire() && hurtTime == 0 && isAlive();
    }

    private boolean solitarySpawn;

    @Override public SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor world,
            DifficultyInstance difficulty,MobSpawnType reason,SpawnGroupData data){
        if(reason==MobSpawnType.NATURAL || reason==MobSpawnType.CHUNK_GENERATION){
            solitarySpawn=true;
            data=new AgeableMob.AgeableMobGroupData(false);
        }
        return super.finalizeSpawn(world,difficulty,reason,data);
    }

    boolean acceptsFamily(){return !solitarySpawn || isTame();}

    static void buoyancy(Mob doll){
        if(doll.level().isClientSide || !doll.isAlive() || doll.isPassenger() || !doll.isInWater())return;
        double depth=doll.getFluidHeight(net.minecraft.tags.FluidTags.WATER);
        double excess=depth-doll.getBbHeight()*.54;
        if(excess<=0)return;
        Vec3 v=doll.getDeltaMovement();
        double lift=Math.min(.085,excess*.45);
        if(v.y<lift)doll.setDeltaMovement(v.x,Math.min(lift,v.y+.06),v.z);
    }

    @Override public void tick() {
        if (!level().isClientSide && rolling() && (isPassenger() || !isAlive() || isNoAi())) finishRoll(false,null);
        if(!level().isClientSide){Homes.check(this);Homes.respond(this);}
        if (!rolling() && !level().isClientSide && isAlive() && !isNoAi() && !isPassenger() && tickCount >= nextScan)
            scanDanger();
        double beforeX = getX(), beforeZ = getZ();
        if(!level().isClientSide && entityData.get(MAMA)>=0 && (mama()==null || !mama().isAlive() || mama().isNoAi())){
            entityData.set(MAMA,-1);entityData.set(PILLOW,false);
        }
        super.tick();
        buoyancy(this);
        if (level().isClientSide) {
            updateVoice();
            stepTicks = isPassenger() ? 0 : stepWindow(stepTicks, getX()-beforeX, getZ()-beforeZ);
            if (entityData.get(NAPPING) && tickCount % 26 == 0) {
                double angle = Math.toRadians(yBodyRot);
                Vec3 origin=position();
                level().addParticle(DollUniverse.SLEEP_Z.get(), true, origin.x+.19*Math.sin(angle),
                    getY()+.61, origin.z-.19*Math.cos(angle), .003,.009,0);
            }
            return;
        }
        encounter();
        trail.update(this,!watching() && !rolling() && !escaping() && !isPassenger() && !isOrderedToSit()
            && !isNoAi() && isAlive() && playPose()==0 && mama()==null && remain==0);
        if (rolling()) { faceRoll(); return; }
        if (missLandingTicks > 0) {
            if (!isAlive() || isPassenger() || isVehicle() || isInWater() || isInLava()
                    || isOnFire() || hurtTime > 0 || isNoAi() || escaping() || remain > 0) {
                missLandingTicks = 0;
            } else if (onGround()) {
                missLandingTicks = 0;
                startFloorAction(MISSED_TRIP);
                return;
            } else if (--missLandingTicks > 0) {
                return;
            }
        }
        if (escaping() || entityData.get(ACTIVITY) == FLEEING) frighten();
        else if (cryLeft > 0 && --cryLeft == 0) entityData.set(UPSET, false);
        updateBowlReturn();
        if(grudge()!=0 && tickCount>=grudgeUntil){
            if(grudge()==2)cryAfterPlay();
            entityData.set(GRUDGE,0);
        }
        updateRest();
        if((tending || Homes.local(this) && (GoHome.night(this) || Homes.recalling(this)) || familyBusy || playPose()!=0 || mama()!=null) && remain==0){walking=resting=0;return;}
        if (remain > 0) {
            boolean eating = entityData.get(FLOOR) >= HAND_MEAL;
            if(otherMeal() && remain>18 && remain<66 && remain%9==0 && !mealItem.isEmpty()){
                Vec3 pos=position().add(Vec3.directionFromRotation(0,yBodyRot).scale(.43));
                ((ServerLevel)level()).sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM,mealItem),
                    pos.x,getY()+.16,pos.z,4,.08,.04,.08,.01);
            }
            if (!safeFloor() || escaping() || --remain == 0) {
                if (eating) {
                    if (remain == 0) {
                        heal(mealItem.is(DollUniverse.SHRIMP.get())?2f:6f);
                        if(paidMeal){
                            ItemStack left=containerFor(mealItem);
                            if(!left.isEmpty())spawnAtLocation(left);
                        }
                        ((ServerLevel)level()).sendParticles(ParticleTypes.HEART,getX(),getY()+.93,getZ(),4,.13,.08,.13,.01);
                    } else if(paidMeal && !mealItem.isEmpty()){
                        spawnAtLocation(mealItem);
                    }
                    mealItem=ItemStack.EMPTY;paidMeal=false;
                    snackDelay = tickCount + 35;
                }
                remain = 0;
                entityData.set(FLOOR, 0);
                cooldown = 360 + random.nextInt(321);
            } else {
                getNavigation().stop();
                setSpeed(0);
            }
            return;
        }
        if (cooldown > 0) cooldown--;
        if (grudge()!=0 || upset() || restingPet() || entityData.get(ACTIVITY) != FREE || !safeFloor() || isNoAi()) {
            walking = resting = 0;
            return;
        }
        boolean moving = !getNavigation().isDone() && getDeltaMovement().horizontalDistanceSqr() > .0001;
        walking = moving ? walking + 1 : 0;
        resting = !moving && getNavigation().isDone() ? resting + 1 : 0;
        int action = 0;
        if (removeTag("tensura_flop")) action = 1;
        else if (removeTag("tensura_trip")) action = 2;
        else if (!followingPlayer && cooldown == 0 && walking >= 18 && random.nextInt(520) == 0) action = 2;
        else if (cooldown == 0 && resting >= 65 && random.nextInt(400) == 0) action = 1;
        if (action != 0) startFloorAction(action);
    }

    private void startFloorAction(int action) {
        getNavigation().stop();
        setSpeed(0);
        setDeltaMovement(0, getDeltaMovement().y, 0);
        walking = resting = 0;
        remain = action == 1 ? 95 : action == MISSED_TRIP ? 134 : 145;
        entityData.set(FLOOR, action);
    }

    private RawAnimation motion(boolean moving) {
        if(entityData.get(WATCH))return WATCHING;
        if (rolling()) return BOWL;
        if(pillow())return PILLOW_NAP;
        if(mama()!=null && mama().fun()==MamaAnon.SNUGGLE && mama().elapsed(0)>9 && mama().elapsed(0)<91)return KICK;
        if(mama()!=null && !mama().sleepingDoll())return IDLE;
        if(playPose()!=0 && entityData.get(FLOOR)==0 && entityData.get(ACTIVITY)==FREE){
            gesture=-1;
            return playPose()==3?TRAMPOLINE:moving?WALK:IDLE;
        }
        int action = entityData.get(FLOOR);
        if (action != 0) {
            gesture = -1;
            nextGesture = tickCount + 80;
            if (action == MISSED_TRIP) return BOWL_LAND;
            if (action == HAND_MEAL) return HAND_EAT;
            if (action == GROUND_MEAL || action==OTHER_MEAL) return GROUND_EAT;
            return action == 1 ? FLOP : TRIP;
        }
        int activity = entityData.get(ACTIVITY);
        if (activity != FREE) {
            gesture = -1;
            nextGesture = tickCount + 45;
            if (activity == FLEEING) return RUN;
            if (activity == FETCH || activity==FETCH_FOOD) return moving ? DASH : IDLE;
            if (activity == BEGGING) return BEG;
            return moving ? WALK : IDLE;
        }
        if (entityData.get(PATTED) || isInSittingPose() || entityData.get(NAPPING)) {
            gesture = -1;
            nextGesture = tickCount + 45;
            if (entityData.get(NAPPING)) return NAP;
            if (entityData.get(PATTED)) return isInSittingPose() ? SEATED_PAT : PAT;
            return SIT;
        }
        if (grudge()!=0 || upset() || moving || !onGround() || isInWater() || isPassenger() || hurtTime > 0 || !isAlive()) {
            gesture = -1;
            nextGesture = Math.max(nextGesture, tickCount + 35);
            return moving && !isPassenger() && !isInWater() && isAlive() ? WALK : IDLE;
        }
        if (gesture >= 0 && tickCount >= endGesture) gesture = -1;
        if (tickCount >= nextGesture) {
            gesture = gestures.nextInt(GESTURES.length);
            endGesture = tickCount + (gesture < 2 ? 45 : 37);
            nextGesture = endGesture + 100 + gestures.nextInt(121);
        }
        return gesture < 0 ? IDLE : GESTURES[gesture];
    }

    public Tensura(EntityType<? extends Tensura> type, Level level) {
        super(type, level);
    }
    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);tag.putBoolean("TensuraSolo",solitarySpawn);playCooldown.save(tag);tag.putLong("DollNextBall",nextBall);
        if (cryLeft > 0) tag.putInt("TensuraCry",cryLeft);
        if (remain > 0 && entityData.get(FLOOR) >= HAND_MEAL && !mealItem.isEmpty()){
            tag.putInt("TensuraMeal",entityData.get(FLOOR));
            tag.put("TensuraPortion",mealItem.save(registryAccess()));
            tag.putBoolean("TensuraCreativeMeal",!paidMeal);
        }
    }
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);solitarySpawn=tag.getBoolean("TensuraSolo");playCooldown.load(tag);nextBall=tag.getLong("DollNextBall");
        cryLeft = Math.clamp(tag.getInt("TensuraCry"),0,COMFORT_TICKS);
        entityData.set(UPSET,cryLeft > 0);
        int meal = tag.getInt("TensuraMeal");
        if (meal == HAND_MEAL || meal == GROUND_MEAL || meal==OTHER_MEAL) {
            mealItem=meal==OTHER_MEAL?ItemStack.parseOptional(registryAccess(),tag.getCompound("TensuraPortion")):new ItemStack(DollUniverse.CHIPS.get());
            if(mealItem.isEmpty())return;
            mealItem.setCount(1);paidMeal=!tag.getBoolean("TensuraCreativeMeal");
            remain = 89;
            entityData.set(FLOOR, meal);
        }
    }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new Goal() {
            { setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
            public boolean canUse() { return remain > 0; }
            public boolean canContinueToUse() { return remain > 0; }
        });
        goalSelector.addGoal(2, new EscapeGoal());
        goalSelector.addGoal(3, new PanicGoal(this, ESCAPE_SPEED) {
            @Override protected boolean shouldPanic() {
                // Vanilla panic must not restart a long dash after an owner scare.
                if (tickCount < calmUntil && !isOnFire()) return false;
                DamageSource source = getLastDamageSource();
                if (!isOnFire() && !isOrderedToSit() && source != null
                    && source.getEntity() instanceof Player player && isOwnedBy(player)) return false;
                return super.shouldPanic();
            }
            @Override public void start() {
                super.start();
                entityData.set(ACTIVITY, FLEEING);
            }
            @Override public void stop() {
                super.stop();
                entityData.set(ACTIVITY, FREE);
            }
        });
        goalSelector.addGoal(4, new Goal() {
            { setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
            public boolean canUse() { return (restingPet() || grudge()==1) && safeFloor() && remain == 0; }
            public boolean canContinueToUse() { return canUse(); }
            public void start() { getNavigation().stop(); }
        });
        goalSelector.addGoal(3,new GoHome(this));
        goalSelector.addGoal(3,new PillowGoal());
        goalSelector.addGoal(4,new Goal(){
            {setFlags(java.util.EnumSet.of(Flag.MOVE,Flag.LOOK));}
            public boolean canUse(){return mama()!=null && !mama().sleepingDoll() && stillWithMama(mama());}
            public void start(){getNavigation().stop();}
        });
        goalSelector.addGoal(4, new BowlReturnGoal());
        goalSelector.addGoal(5, new GroundSnackGoal());
        goalSelector.addGoal(6, new ChipsGoal());
        goalSelector.addGoal(7, new FollowOwnerGoal(this, 1.15, 4.5f, 2.6f) {
            @Override public boolean requiresUpdateEveryTick(){return true;}
            @Override public void start(){
                super.start();
                followingPlayer=true;
                if(tickCount-lastFollowTick>10){
                    progressMark=position();
                    followStall=0;
                }
            }
            @Override public void tick(){
                LivingEntity player=getOwner();
                if(player==null)return;
                lastFollowTick=tickCount;
                if(progressMark==null || distanceToSqr(progressMark)>.25){
                    progressMark=position();
                    followStall=0;
                }else followStall++;
                double gap=distanceTo(player);
                followPace=Math.min(2.28,1.15+Math.max(0,gap-3.5)*.26);
                super.tick();
                getNavigation().setSpeedModifier(followPace);
            }
            @Override public void stop(){
                followingPlayer=false;
                followPace=0;
                super.stop();
            }
            @Override public boolean canUse() { return !Homes.local(Tensura.this) && !restingPet() && remain == 0 && super.canUse(); }
            @Override public boolean canContinueToUse() { return !Homes.local(Tensura.this) && !restingPet() && remain == 0 && super.canContinueToUse(); }
        });
        goalSelector.addGoal(6, new Goal() {
            { setFlags(java.util.EnumSet.of(Flag.MOVE,Flag.LOOK)); }
            private int route;
            @Override public boolean canUse() {
                LivingEntity owner = getOwner();
                return !Homes.local(Tensura.this) && upset() && !escaping() && !restingPet() && remain == 0 && !isLeashed() && !isPassenger()
                    && owner != null && owner.isAlive() && !owner.isSpectator() && distanceToSqr(owner) < 121;
            }
            @Override public boolean canContinueToUse() { return canUse(); }
            @Override public void tick() {
                LivingEntity owner = getOwner();
                if (owner == null) return;
                getLookControl().setLookAt(owner,35,25);
                if (distanceToSqr(owner) <= 4) getNavigation().stop();
                else if (tickCount >= route) {
                    route = tickCount + 8;
                    getNavigation().moveTo(owner,1.12);
                }
            }
            @Override public void stop() { getNavigation().stop(); }
        });
        goalSelector.addGoal(7,new TideCare());
        goalSelector.addGoal(7,new FamilyPlay(this));
        goalSelector.addGoal(7,new PlushPlay(this));
        goalSelector.addGoal(8, new RandomStrollGoal(this, 0.75) {
            @Override public boolean canUse() { return !restingPet() && remain == 0 && super.canUse(); }
        });
    }

    private final class ChipsGoal extends Goal {
        private Player target;
        private int repath,waiting;
        ChipsGoal() { setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        private boolean eligible(Player player) {
            return Homes.inside(Tensura.this,player.position()) && (!isTame() || isOwnedBy(player)) && player.isAlive() && !player.isSpectator() && player.isHolding(DollUniverse.CHIPS.get())
                && distanceToSqr(player) <= 100 && hasLineOfSight(player);
        }
        @Override public boolean canUse() {
            if (upset() || restingPet() || !safeFloor() || remain > 0) return false;
            target = level().getNearestPlayer(getX(), getY(), getZ(), 10,
                entity -> entity instanceof Player player && eligible(player));
            return target != null;
        }
        @Override public boolean canContinueToUse() {
            return !upset() && !restingPet() && target != null && eligible(target) && !isInWater() && !isPassenger()
                && !isOnFire() && hurtTime == 0 && remain == 0;
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() {
            repath = waiting = 0;
            entityData.set(ACTIVITY, APPROACH);
        }
        @Override public void tick() {
            getLookControl().setLookAt(target, 30, 30);
            double radius = entityData.get(ACTIVITY) == BEGGING ? 2.65 : 2.15;
            if (distanceToSqr(target) <= radius * radius && onGround()) {
                getNavigation().stop();
                setSpeed(0);
                lookAt(target, 30, 30);
                setYBodyRot(getYRot());
                entityData.set(ACTIVITY, BEGGING);
                if(++waiting>=200 && grudge()!=2){
                    complain(2);
                    waiting=0;
                }
                repath = 0;
            } else {
                waiting=0;
                entityData.set(ACTIVITY, APPROACH);
                if (--repath <= 0) {
                    getNavigation().moveTo(target, 1.05);
                    repath = 8;
                }
            }
        }
        @Override public void stop() {
            // Putting the bag away after begging counts as a refusal, but dropping it is feeding.
            if(waiting>=20 && target!=null && target.isAlive() && distanceToSqr(target)<100
                && !target.isHolding(DollUniverse.CHIPS.get()) && entityData.get(ACTIVITY)==BEGGING
                && !upset() && grudge()==0 && !restingPet() && ready()
                && level().getEntitiesOfClass(ItemEntity.class,getBoundingBox().inflate(8,3,8),
                    it->it.isAlive() && it.getItem().is(DollUniverse.CHIPS.get())).isEmpty())cryAfterPlay();
            target = null;
            getNavigation().stop();
            entityData.set(ACTIVITY, FREE);
        }
    }
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<Tensura>(this, "eyes", 0,
            state -> {
                int activity = entityData.get(ACTIVITY);
                if (entityData.get(WATCH) || rolling() || entityData.get(FLOOR) != 0 || activity == FLEEING || entityData.get(PATTED) || entityData.get(NAPPING)) return PlayState.STOP;
                if (grudge()==2 || upset() || playPose()>=2 || (mama()!=null && (mama().fun()==MamaAnon.SNUGGLE || mama().fun()==MamaAnon.DRUM))) return state.setAndContinue(TEARS);
                if(grudge()==1)return state.setAndContinue(GRUMPY);
                return state.setAndContinue(activity == APPROACH || activity == BEGGING || activity == FETCH ? HUNGRY : BLINK);
            }));
        controllers.add(new AnimationController<Tensura>(this, "motion", 2,
            state -> {
                RawAnimation clip = motion(stepTicks > 0 || state.isMoving());
                // Avoid interpolating multiple turns backwards at touchdown.
                state.getController().transitionLength(clip == BOWL || clip == BOWL_LAND ? 0 : 2);
                return state.setAndContinue(clip);
            }));
    }

    @Override public void push(Entity other){
        if(other instanceof BabyTensura b && b.inFormation(this))return;
        super.push(other);
    }
}
