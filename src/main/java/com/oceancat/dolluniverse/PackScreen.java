package com.oceancat.dolluniverse;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

final class PackScreen extends AbstractContainerScreen<Pack.Menu> {
    private Button detach;
    PackScreen(Pack.Menu menu,Inventory inv,Component title){
        super(menu,inv,title);
        imageHeight=150;
        inventoryLabelY=56;
    }
    protected void init(){
        super.init();
        detach=addRenderableWidget(Button.builder(Component.translatable("gui.dolluniverse.detach"),b->{
            if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,0);
        }).bounds(leftPos+121,topPos+3,48,13).build());
        detach.visible=menu.worn.get()!=0;
    }
    protected void renderBg(GuiGraphics g,float partial,int x,int y){
        var texture=ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
        g.blit(texture,leftPos,topPos,0,0,176,53);
        g.blit(texture,leftPos,topPos+53,0,126,176,97);
    }
    public void render(GuiGraphics g,int x,int y,float partial){
        detach.visible=menu.worn.get()!=0;
        super.render(g,x,y,partial);
        renderTooltip(g,x,y);
    }
}