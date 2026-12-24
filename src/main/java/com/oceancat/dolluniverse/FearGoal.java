package com.oceancat.dolluniverse;

import java.util.*;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.phys.Vec3;

// Server-owned state. A nearby threat refreshes the recovery window.
final class FearGoal extends Goal {
    static final int CALM=0, FLEE=1, UPSET=2;
    private final TamableAnimal pet;
    private final EntityDataAccessor<Integer> key;
    private List<? extends LivingEntity> threats=List.of();
    private int scan, nextPath, left;
    private int panicUntil;
    private Vec3 from;
    private boolean storm;
    private boolean resumeSit;
    // A second bolt arrives while the temporary standing pose is active.
    void rememberSit(){resumeSit |= pet.isOrderedToSit();}
    void cancelSitRestore(){resumeSit=false;}
    boolean panicking(){return pet.tickCount<panicUntil;}
    boolean frightenedByThunder(){return storm;}
    void panic(int ticks,Vec3 attacker,boolean thunder){
        if(thunder)Homes.alarm(pet);
        storm|=thunder;
        from=thunder?null:attacker;
        panicUntil=pet.tickCount+ticks;
        scan=panicUntil;left=1200;nextPath=0;
        threats=List.of();set(FLEE);
        pet.getNavigation().stop();
    }
    private void scatter(LivingEntity owner){
        if(pet.tickCount<nextPath)return;
        nextPath=pet.tickCount+12+pet.getRandom().nextInt(9);
        Vec3 here=pet.position();
        Vec3 escape=from==null?null:here.subtract(from).multiply(1,0,1).normalize();
        Vec3 dest=LandRandomPos.getPos(pet,6,2,pos->{
            Vec3 v=Vec3.atBottomCenterOf(pos);
            double delta=v.distanceTo(here);
            if(delta<1.5 || !pet.level().getFluidState(pos).isEmpty())return Double.NEGATIVE_INFINITY;
            if(owner!=null && v.distanceTo(owner.position())>Math.max(10,here.distanceTo(owner.position())))
                return Double.NEGATIVE_INFINITY;
            if(escape!=null && escape.lengthSqr()>.01){
                double gain=v.subtract(here).dot(escape);
                if(gain<.2)return Double.NEGATIVE_INFINITY;
                return gain*2+delta;
            }
            return delta+pet.getRandom().nextDouble()*4;
        });
        if(dest==null || !pet.getNavigation().moveTo(dest.x,dest.y,dest.z,1.37))nextPath=pet.tickCount+3;
    }
    FearGoal(TamableAnimal pet, EntityDataAccessor<Integer> key){
        this.pet=pet;
        this.key=key;
        setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));
    }
    private int state(){return pet.getEntityData().get(key);}
    private void set(int v){
        if(v!=state()){
            pet.getEntityData().set(key,v);
            nextPath=0;
            if(!pet.isOrderedToSit())pet.getNavigation().stop();
        }
    }
    void save(CompoundTag tag){if(resumeSit)tag.putBoolean("DollResumeSit",true);if(storm)tag.putBoolean("DollThunder",true);if(left>0)tag.putInt("DollFright",left);}
    void load(CompoundTag tag){
        left=Math.clamp(tag.getInt("DollFright"),0,1200);
        resumeSit=tag.getBoolean("DollResumeSit");
        storm=left>0 && tag.getBoolean("DollThunder");
        scan=0;
        set(left>0?UPSET:CALM);
    }
    void brave(){
        storm=false;resumeSit=false;panicUntil=0;from=null;
        left=scan=nextPath=0;threats=List.of();set(CALM);
    }
    void worryForFamily(){
        if(state()==CALM){left=1200;scan=0;set(UPSET);}
    }
    void shaken(LivingEntity attacker){
        left=1200;scan=pet.tickCount+60;
        threats=attacker!=null && attacker!=pet.getOwner()?List.of(attacker):List.of();
        set(threats.isEmpty()?UPSET:FLEE);
    }
    void comfort(){
        if(state()==UPSET){storm=false;left=0;set(CALM);}
    }
    private boolean hostile(Mob m){return hostileTo(pet,m);}
    static boolean hostileTo(TamableAnimal pet,Mob m){
        if(!m.isAlive() || m==pet || m.distanceToSqr(pet)>64)return false;
        if(m.getTarget()==pet || (m.getTarget()!=null && m.getTarget()==pet.getOwner()))return true;
        if(m instanceof Slime s && s.isTiny() && !(s instanceof MagmaCube))return false;
        if(m instanceof NeutralMob && m.getTarget()==null)return false;
        return m instanceof Enemy && !m.isInvisible() && pet.hasLineOfSight(m);
    }
    boolean fleeingThreat(){
        return state()==FLEE && !panicking() && !threats.isEmpty();
    }
    boolean dangerNow(){
        return !pet.level().getEntitiesOfClass(Mob.class,pet.getBoundingBox().inflate(8),this::hostile).isEmpty();
    }
    void sense(){
        if(panicking())return;
        if(panicUntil!=0){
            panicUntil=0;from=null;scan=0;
            pet.getNavigation().stop();
            if(!pet.isTame() && !storm){left=0;set(CALM);}
        }
        if(pet.tickCount>=scan){
            scan=pet.tickCount+8;
            threats=pet.level().getEntitiesOfClass(Mob.class,pet.getBoundingBox().inflate(8),this::hostile);
            if(!threats.isEmpty()){
                if(state()!=FLEE || !Homes.recalling(pet) || pet.tickCount%80<8)Homes.alarm(pet);
                if(pet instanceof BabyAnon baby && (state()!=FLEE || pet.tickCount%20<8))
                    baby.warnMother(threats.getFirst().position());
                left=1200;
                set(FLEE);
            }else if(state()==FLEE)set(UPSET);
        }
        if(resumeSit && state()!=FLEE && !pet.isPassenger() && (!Homes.recalling(pet)||Homes.arrived(pet))){
            resumeSit=false;
            Homes.sit(pet,true);
        }
        if(state()==UPSET && !(pet instanceof MamaAnon m && m.needsComfort) && --left<=0){
            storm=false;set(CALM);
        }
    }
    private LivingEntity owner(){
        LivingEntity o=pet.getOwner();
        return o!=null && o.isAlive() && !o.isSpectator() ? o:null;
    }
    @Override public boolean canUse(){
        return state()!=CALM && !pet.isOrderedToSit() && !pet.isPassenger() && !pet.isLeashed()
            && !(pet instanceof BabyAnon b && b.holding()) && !(pet instanceof MamaAnon m && m.eatingDoll());
    }
    @Override public boolean canContinueToUse(){return canUse();}
    @Override public boolean requiresUpdateEveryTick(){return true;}
    @Override public void start(){pet.getNavigation().stop();nextPath=0;homeRoute.reset();}
    @Override public void stop(){retryComfort=0;comfortTarget=null;pet.getNavigation().stop();}
    private double clearance(Vec3 point){
        double min=256;
        for(LivingEntity m:threats)min=Math.min(min,point.distanceToSqr(m.position()));
        return Math.sqrt(min);
    }
    private MamaAnon mother(LivingEntity owner){
        if(!(pet instanceof BabyAnon))return null;
        MamaAnon best=null;
        double range=64;
        for(MamaAnon m:pet.level().getEntitiesOfClass(MamaAnon.class,pet.getBoundingBox().inflate(8))){
            if(!m.isAlive() || m.isOrderedToSit() || m.eatingDoll() || m.isPassenger()
                || !Objects.equals(pet.getOwnerUUID(),m.getOwnerUUID()) || !pet.hasLineOfSight(m)
                || (owner!=null && owner.distanceToSqr(m)>100))continue;
            double dist=pet.distanceToSqr(m);
            if(dist<64 && ((BabyAnon)pet).bondedTo(m) && clearance(m.position())>=clearance(pet.position())-.25)return m;
            if(dist<range && clearance(m.position())>=clearance(pet.position())-.25){
                best=m;range=dist;
            }
        }
        return best;
    }
    private MamaAnon comfortTarget;
    private int retryComfort;
    private boolean stayWithMother(BabyAnon baby){
        if(baby.withMom()){
            pet.getNavigation().stop();
            return true;
        }
        if(pet.tickCount<retryComfort)return false;
        MamaAnon mom=baby.comfortMother();
        if(mom!=comfortTarget){
            pet.getNavigation().stop();
            nextPath=0;
            comfortTarget=mom;
        }
        if(mom==null)return false;
        pet.getLookControl().setLookAt(mom,35,25);
        if(pet.distanceToSqr(mom)<=1.44 && pet.hasLineOfSight(mom)){
            pet.getNavigation().stop();
            nextPath=0;
            return true;
        }
        if(pet.tickCount<nextPath)return true;
        var path=pet.getNavigation().createPath(mom,1);
        if(path==null || !path.canReach() || !pet.getNavigation().moveTo(path,1.12)){
            retryComfort=pet.tickCount+20;
            comfortTarget=null;
            nextPath=0;
            return false;
        }
        nextPath=pet.tickCount+6;
        return true;
    }
    private void home(LivingEntity o,double speed){
        pet.getLookControl().setLookAt(o,35,25);
        if(pet.distanceToSqr(o)<=4){pet.getNavigation().stop();return;}
        if(pet.tickCount<nextPath)return;
        nextPath=pet.tickCount+10;
        if(pet.shouldTryTeleportToOwner())pet.tryToTeleportToOwner();
        else pet.getNavigation().moveTo(o,speed);
    }
    private final GoHome.Route homeRoute=new GoHome.Route();
    @Override public void tick(){
        if(pet.isOrderedToSit())return;
        if(resumeSit && panicking()){scatter(null);return;}
        LivingEntity o=Homes.local(pet)?null:owner();
        if(Homes.local(pet)){
            var n=Homes.get(pet);
            Vec3 v=n.spot(pet.getUUID());
            if(n.here(pet) && pet.level().hasChunkAt(n.pos) && !GoHome.unsafe(pet,v)
                && (threats.isEmpty() || clearance(v)>5 && clearance(pet.position().lerp(v,.5))>=Math.min(4,clearance(pet.position())))){
                if(pet.distanceToSqr(v)<.15){pet.getNavigation().stop();homeRoute.reset();}
                else if(pet.tickCount>=nextPath){nextPath=pet.tickCount+(pet.distanceToSqr(v)<2.56?3:10);homeRoute.walk(pet,v,1.35);}
                return;
            }
        }
        if(state()!=UPSET)comfortTarget=null;
        if(panicking()){scatter(o);return;}
        if(state()==UPSET){
            if(pet instanceof BabyAnon b && stayWithMother(b))return;
            if(o!=null)home(o,1.12);
            else pet.getNavigation().stop();
            return;
        }
        if(o!=null && pet.distanceToSqr(o)>100){home(o,1.28);return;}
        if(pet.tickCount<nextPath)return;
        nextPath=pet.tickCount+8;
        MamaAnon mom=mother(o);
        double here=clearance(pet.position());
        if(mom!=null && pet.distanceToSqr(mom)>4 && clearance(mom.position())>=here+.25
            && clearance(pet.position().lerp(mom.position(),.5))>=here-.1
            && pet.getNavigation().moveTo(mom,1.32))return;
        Vec3 dest=LandRandomPos.getPos(pet,6,2,pos->{
            Vec3 v=Vec3.atBottomCenterOf(pos);
            double safe=clearance(v);
            double dist=o==null?0:o.position().distanceTo(v);
            if(dist>10 || safe<here+.15 || clearance(pet.position().lerp(v,.5))<here-.35)
                return Double.NEGATIVE_INFINITY;
            return safe*2.5 - (o==null?0:Math.abs(dist-4)*.85)
                - (mom==null?0:mom.position().distanceTo(v)*1.25);
        });
        if(dest!=null)pet.getNavigation().moveTo(dest.x,dest.y,dest.z,1.32);
    }
}