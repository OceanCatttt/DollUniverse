package com.oceancat.dolluniverse;

import java.util.Random;

final class VoiceBrain {
    static final int STOP=8, CRY=3, GIGGLE=4, ASK=5, PLAY=6, SAD=7;
    static final String[] KEYS={"anon_1","anon_2","anon_4","anon_cry","milk_giggle","ask_milk","toy_laugh","anon_sad"};
    private static final int[] LENGTH={20,15,36,115,29,20,153,55};
    // Start tick is consumed by dailyTick before the sound begins. Allow a short tail.
    boolean laughing(int now){return active==PLAY && now<until;}
    static int toyTicks(){return LENGTH[PLAY]+4;}
    private final Random rng;
    private int askAt;
    static int faceTicks(int id){return id==CRY ? LENGTH[CRY]+2 : 0;}
    boolean crying(int now){return pendingCry || (active==CRY && now<until);}
    int next,quiet,reply=-1;
    private int active=STOP,until,last=-1;
    private boolean wasDrinking, wasPlaying, entered, pendingPat, pendingCry;
    VoiceBrain(Random r){rng=r;next=interval();}
    private int interval(){return 900+rng.nextInt(901);}
    void pat(){pat(true);}
    void pat(boolean audible){pendingCry=false;pendingPat|=audible;}
    private int cryDelay;
    int tone=3;
    static float pitch(int tone){return .97f+.01f*tone;}
    static int duration(int tone){return (int)Math.ceil(115.0/pitch(tone));}
    static int stagger(Random r,int occupied){
        if(occupied==0)return 0;
        int start=r.nextInt(15);
        for(int i=0;i<15;i++){
            int slot=2+(start+i)%15;
            if((occupied & (1<<slot))==0)return slot;
        }
        return 2+start;
    }
    void hurt(){hurt(0,3);}
    void hurt(int delay,int note){pendingCry=true;cryDelay=delay;tone=note;}
    interface Output {
        void send(int id);
        void nearby(boolean allowReply);
    }
    void heard(int now,int delay,boolean answer){
        quiet=Math.max(quiet,now+delay);
        reply=answer ? now+20+rng.nextInt(41) : -1;
    }
    private void start(int now,int id,Output out){
        active=id;
        until=now+(id==CRY ? duration(tone) : LENGTH[id]);
        out.send(id);
    }
    private void silence(Output out){
        if(active!=STOP)out.send(STOP);
        active=STOP;
    }
    void tick(int now,boolean asleep,boolean asking,boolean drinking,boolean waiting,
              boolean playing,boolean sad,boolean suppressed,Output out) {
        boolean drinkStart=drinking&&!wasDrinking,playStart=playing&&!wasPlaying;
        wasDrinking=drinking;wasPlaying=playing;
        boolean pat=pendingPat,cry=pendingCry;
        pendingPat=false;
        if(now>=until)active=STOP;
        if(!asking)entered=false;
        boolean answer=reply==now;
        if(cry){
            if(suppressed){pendingCry=false;silence(out);return;}
            if(cryDelay>0){cryDelay--;active=STOP;return;}
            pendingCry=false;
            start(now,CRY,out);return;
        }
        if(asleep||suppressed){silence(out);return;}
        if(drinkStart||pat){start(now,GIGGLE,out);return;}
        if(active==CRY)return;
        if(active==ASK&&!asking || active==PLAY&&!playing) silence(out);
        if(asking){
            if(!entered){
                entered=true;
                silence(out);
                askAt=now+rng.nextInt(20);
            }
            if(now>=askAt){
                start(now,ASK,out);
                askAt=until+3+rng.nextInt(20);
            }
            return;
        }
        if(drinking||waiting)return;
        if(playing){
            if(playStart) start(now,PLAY,out);
            return;
        }
        if(active!=STOP || !(answer || now>=next && now>=quiet))return;
        int id=SAD;
        if(!sad){
            id=rng.nextInt(last<0?3:2);
            if(last>=0 && id>=last)id++;
            last=id;
        }
        next=now+interval();
        start(now,id,out);
        out.nearby(!answer && rng.nextInt(5)==0);
    }
}
