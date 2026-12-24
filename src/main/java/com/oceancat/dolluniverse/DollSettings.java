package com.oceancat.dolluniverse;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameRules;

final class DollSettings extends Screen {
    private final Screen previous;
    private Boolean current,grief;
    private Button toggle;
    DollSettings(Screen previous){
        super(Component.literal("Doll Universe"));
        this.previous=previous;
    }
    private static Component label(String id){return Component.translatable("dolluniverse.settings."+id);}
    @Override protected void init(){
        int x=width/2,y=height/2;
        var server=minecraft.getSingleplayerServer();
        if(server!=null){
            toggle=addRenderableWidget(Button.builder(label("loading"),b->local(!Boolean.TRUE.equals(current)))
                .bounds(x-108,y-22,216,20).build());
            local(null);
        }else if(minecraft.player!=null && minecraft.player.hasPermissions(2)){
            for(boolean enable:new boolean[]{false,true})
                addRenderableWidget(Button.builder(label(enable?"enable":"disable"),b->{
                    minecraft.player.connection.sendCommand("gamerule dollBreakBuildingBlocks "+enable);
                    minecraft.setScreen(null);
                }).bounds(x+(enable?3:-108),y-22,105,20).build());
        }
        var voice=addRenderableWidget(Button.builder(label(VoiceConfig.enabled()?"voice_on":"voice_off"),b->{
            boolean enabled=!VoiceConfig.enabled();
            VoiceConfig.SHARED.set(enabled);
            VoiceConfig.SPEC.save();
            SharedVoices.reset();
            BabyTensuraSound.reset();
            b.setMessage(label(enabled?"voice_on":"voice_off"));
        }).bounds(x-108,y+47,216,20).build());
        voice.active=VoiceConfig.SPEC.isLoaded();
        voice.setTooltip(net.minecraft.client.gui.components.Tooltip.create(label("voice_hint")));
        addRenderableWidget(Button.builder(Component.translatable("gui.done"),b->onClose()).bounds(x-75,y+73,150,20).build());
    }
    private void local(Boolean set){
        var client=minecraft;
        var server=client.getSingleplayerServer();
        toggle.active=false;
        if(server==null)return;
        server.execute(()->{
            var rules=server.getGameRules();
            if(set!=null)rules.getRule(Mischief.building).set(set,server);
            boolean value=rules.getBoolean(Mischief.building);
            boolean allowed=rules.getBoolean(GameRules.RULE_MOBGRIEFING);
            client.execute(()->{
                current=value;grief=allowed;
                toggle.setMessage(label(value?"on":"off"));toggle.active=true;
            });
        });
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        super.render(g,mx,my,partial);
        int x=width/2,y=height/2;
        g.drawCenteredString(font,title,x,y-67,0xffc4da);
        g.drawCenteredString(font,label("world"),x,y-46,0xffffff);
        if(toggle==null){
            String key=minecraft.player==null?"join":minecraft.player.hasPermissions(2)?"remote":"permission";
            if(!key.equals("remote"))g.drawCenteredString(font,label(key),x,y-16,0xffdb94);
        }
        g.drawCenteredString(font,label("safe"),x,y+6,0xd3dfed);
        g.drawCenteredString(font,label("materials"),x,y+18,0xd3dfed);
        if(Boolean.FALSE.equals(grief))g.drawCenteredString(font,label("blocked"),x,y+31,0xffbe78);
    }
    @Override public void onClose(){minecraft.setScreen(previous);}
}