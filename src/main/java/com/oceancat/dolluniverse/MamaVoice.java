package com.oceancat.dolluniverse;

import net.minecraft.world.entity.player.Player;

final class MamaVoice {
    static final String[] KEYS={"bark","kids1","kids2","idle1","idle2","ask","wild","tame","sandwich","food","cry","laugh","fear","sad","question","comfort","feed","gift","play","proud","warning","sorry","giggle"};
    static final int[] LENGTH={14,56,41,38,58,50,53,62,58,46,126,39,41,38,51,28,54,65,159,62,68,62,159};
    static final int BARK=0, ASK=5, WILD=6, TAME=7, SANDWICH=8, FOOD=9, CRY=10, LAUGH=11, FEAR=12, SAD=13, QUESTION=14, COMFORT=15, FEED=16, GIFT=17, PLAY=18, PROUD=19, WARNING=20, SORRY=21, GIGGLE=22, STOP=-1;
    static final byte THUNDER_CRY=-111;
    static final int BASE=-100;
    private final MamaAnon pet;
    private int active=STOP,until,next,groupQuiet,last=-1,askAt,askCooldown,greetAt,greetCooldown,sadAt;
    private boolean wasLow,concerned;
    // Re-arm only after uninterrupted safety, even if following leads back into range.
    private static final int SAFE_TICKS=15*20;
    private int safeTicks=SAFE_TICKS;
    private boolean asking,visible;
    private int absent, careUntil, questionAt;
    private boolean answered;
    boolean canSpeakCare(){return !apologizing() && !crying() && pet.tickCount>=careUntil;}
    private int nextComfortVoice;
    int comfort(){
        careUntil=pet.tickCount+Math.max(32,LENGTH[COMFORT]+8);
        // Sliding cooldown only for the voice. Each sibling still gets a full pat.
        if(!pet.isSilent()){
            if(pet.tickCount>=nextComfortVoice)speak(COMFORT);
            nextComfortVoice=pet.tickCount+20*20;
        }
        return careUntil;
    }
    void leisure(int clip){
        if(!pet.isSilent() && !crying())speak(clip);
    }
    void endLeisure(){
        if(active==PLAY || active==GIFT)stop();
    }
    void feed(){
        careUntil=pet.tickCount+LENGTH[FEED]+4;
        if(!pet.isSilent())speak(FEED);
    }
    MamaVoice(MamaAnon pet){this.pet=pet;}
    private int roll(int n){return pet.getRandom().nextInt(n);}
    private void send(int id){
        pet.level().broadcastEntityEvent(pet,(byte)(BASE+id));
    }
    private void stop(){
        if(active!=STOP)send(STOP);
        active=STOP;
    }
    private void speak(int id){speak(id,false);}
    private void speak(int id,boolean thunder){
        active=id;until=pet.tickCount+LENGTH[id];
        next=pet.tickCount+900+roll(901);
        if(thunder)pet.level().broadcastEntityEvent(pet,THUNDER_CRY);
        else send(id);
        for(MamaAnon other:pet.level().getEntitiesOfClass(MamaAnon.class,pet.getBoundingBox().inflate(16))){
            if(other==pet || other.distanceToSqr(pet)>256)continue;
            MamaVoice v=other.voice;
            v.groupQuiet=Math.max(v.groupQuiet,other.tickCount+LENGTH[id]+70+roll(90));
        }
    }
    boolean crying(){return active==CRY && pet.tickCount<until;}
    private boolean repent;
    boolean apologizing(){return repent || active==SORRY && pet.tickCount<until;}
    void punished(){repent=true;}
    void endPrank(){if(active==GIGGLE || active==WARNING || active==PLAY)stop();}
    void proud(){
        repent=false;careUntil=questionAt=0;answered=false;
        if(pet.isSilent())stop();else speak(PROUD);
    }
    void thunder(){
        repent=false;careUntil=0;
        if(!pet.isSilent() && pet.isAlive())speak(CRY,true);
    }
    void hurt(){
        if(!pet.isSilent() && pet.isAlive())speak(CRY);
    }
    void pat(){
        if(!apologizing() && canSpeakCare() && !pet.isSilent() && pet.mood()!=FearGoal.FLEE)speak(LAUGH);
    }
    void meal(boolean tamed,boolean sandwich){
        greetAt=askAt=0;
        if(apologizing() || !canSpeakCare() || pet.isSilent() || !pet.isAlive())return;
        if(tamed)speak(TAME);
        else if(pet.mood()==0 && pet.hurtTime==0)speak(sandwich?SANDWICH:FOOD);
    }
    private void encounter(int now){
        if(pet.isTame()){greetAt=0;return;}
        if(now%10!=1)return;
        boolean near=false;
        for(Player p:pet.level().players()){
            if(p.isAlive() && !p.isSpectator() && !p.isInvisible() && pet.distanceToSqr(p)<=64 && pet.hasLineOfSight(p)){near=true;break;}
        }
        if(near){
            if(!visible && now>=greetCooldown)greetAt=now+2+roll(22);
            absent=0;visible=true;
        }else{
            greetAt=0;
            if(++absent>=8)visible=false;
        }
    }
    static int pick(boolean kids,int last,int choice){
        int size=kids?5:3;
        int candidate=choice%size;
        int id=!kids && candidate>0?candidate+2:candidate;
        if(id!=last)return id;
        candidate=(candidate+1)%size;
        return !kids && candidate>0?candidate+2:candidate;
    }
    void tick(){
        int now=pet.tickCount;
        if(next==0)next=now+350+roll(850);
        if(now>=until)active=STOP;
        boolean danger=pet.mood()==FearGoal.FLEE;
        // Only consume the call when it plays. Thunder and damage panic
        // share FLEE with enemies but are not requests for help.
        boolean threat=danger && pet.fleeingThreat();
        if(threat && safeTicks<SAFE_TICKS)safeTicks=0;
        else if(!danger && safeTicks<SAFE_TICKS)++safeTicks;
        if(pet.isSilent() || !pet.isAlive() || pet.sleepingDoll() || pet.isNoAi()){
            stop();asking=false;askAt=greetAt=0;return;
        }
        boolean low=pet.getHealth()<pet.getMaxHealth()*.5f;
        if(low && !wasLow)sadAt=now+12+roll(31);
        wasLow=low;
        if(!low && active==SAD)stop();
        if(crying() || active==PROUD || active==SORRY || pet.mischief())return;
        if(repent){repent=false;speak(SORRY);return;}
        if(threat && pet.isTame() && safeTicks==SAFE_TICKS){
            speak(FEAR);
            safeTicks=0;
        }
        if(danger){asking=false;askAt=greetAt=0;return;}
        if(now%4==0 || now>=next || active==SAD || (low && now>=sadAt))concerned=pet.nearbyCry();
        boolean upset=pet.mood()==FearGoal.UPSET;
        if(upset || concerned){
            if(active==SAD)stop();
            if(low)sadAt=Math.max(sadAt,now+200);
        }
        if(!concerned){answered=false;questionAt=0;}
        if(now<careUntil || active==PLAY || active==GIFT)return;
        if(concerned && !answered){
            if(questionAt==0)questionAt=now+4+roll(13);
            if(now>=questionAt && !pet.eatingDoll() && pet.patTicks==0 && pet.carePose()==0
                && (active<=ASK || active==SAD)){
                answered=true;
                speak(QUESTION);
                careUntil=until+4;
                return;
            }
        }
        if((upset || low || concerned) && active>=1 && active<=4)stop();
        if(upset || concerned){
            asking=false;askAt=greetAt=0;
            if(active==BARK || active==ASK)stop();
            return;
        }
        if(low && active==STOP && now>=sadAt && !pet.begging() && !pet.eatingDoll()
            && pet.patTicks==0 && pet.carePose()==0){
            speak(SAD);sadAt=now+900+roll(901);return;
        }
        encounter(now);
        boolean want=pet.begging();
        if(want && !asking)askAt=Math.max(now+3+roll(18),askCooldown);
        asking=want;
        if(!want){askAt=0;if(active==ASK)stop();}
        if(pet.eatingDoll() || pet.carePose()!=0 || pet.patTicks>0)return;
        if(active!=STOP && active>4)return;
        if(greetAt>0 && now>=greetAt){
            greetAt=0;greetCooldown=now+1200;speak(WILD);return;
        }
        if(want && askAt>0 && now>=askAt){
            askAt=0;askCooldown=now+300;speak(ASK);return;
        }
        if(active!=STOP || now<next || now<groupQuiet || greetAt>0 || askAt>0)return;
        if(low){
            if(roll(2)==0)speak(BARK);
            else next=now+900+roll(901);
            return;
        }
        boolean kids=false;
        for(BabyAnon b:pet.level().getEntitiesOfClass(BabyAnon.class,pet.getBoundingBox().inflate(10))){
            if(b.isAlive() && pet.distanceToSqr(b)<=100){
                if(b.isCrying()){next=now+160;return;}
                kids=true;
            }
        }
        last=pick(kids,last,roll(kids?5:3));
        speak(last);
    }
}
