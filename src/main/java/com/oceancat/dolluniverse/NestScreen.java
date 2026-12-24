package com.oceancat.dolluniverse;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;

final class NestScreen extends AbstractContainerScreen<NestMenu>{

    int hit=-1;
    // Never rotate or wake the real baby just to draw the roster.
    private BabyAnon portrait;
    private BabyAnon babyPortrait(){
        if(portrait==null){
            portrait=DollUniverse.BABY.get().create(minecraft.level);
            if(portrait!=null){
                portrait.setInSittingPose(true);
                portrait.setYRot(0);portrait.setYBodyRot(0);portrait.setYHeadRot(0);
                portrait.yBodyRotO=portrait.yHeadRotO=portrait.yRotO=0;
            }
        }
        return portrait;
    }
    NestScreen(NestMenu m,Inventory i,Component title){super(m,i,title);imageWidth=256;imageHeight=224;}
    void light(Entity e){
        NestMenu.highlight=e;
    }
    public void removed(){light(null);super.removed();}
    void button(GuiGraphics g,int x,int y,int w,String label,int code,int mx,int my){
        boolean over=mx>=x && mx<x+w && my>=y && my<y+16;
        if(over && code>=0)hit=code;
        g.fill(x,y,x+w,y+16,0xffb38a91);
        g.fill(x+1,y+1,x+w-1,y+14,code<0?0xffddd4cf:over?0xffffbbcb:0xffffe1e5);
        g.drawString(font,label,x+(w-font.width(label))/2,y+4,0xff562f43,false);
    }
    protected void renderLabels(GuiGraphics g,int x,int y){}
    protected void renderBg(GuiGraphics g,float f,int mx,int my){
        boolean tide=menu.rows.getItem(10).is(DollUniverse.TIDE_ITEM.get());
        int lower=tide?22:0;
        int x=leftPos,y=topPos;hit=-1;Entity target=null;
        g.fill(x,y,x+256,y+224,tide?0xff427d8c:0xff966379);g.fill(x+2,y+2,x+254,y+222,tide?0xffeffaf6:0xfffff3ec);
        g.drawString(font,font.plainSubstrByWidth(title.getString(),133),x+7,y+8,0xff60394a,false);
        button(g,x+140,y+4,54,"\u5168\u5458\u5c45\u5bb6",16,mx,my);button(g,x+196,y+4,54,"\u5168\u5458\u8ddf\u968f",17,mx,my);
        g.drawString(font,"\u9644\u8fd1\u7684\u5a03\u5a03 \u00b7 32\u683c",x+8,y+117+lower,0xff60394a,false);
        button(g,x+167,y+113+lower,18,"<",18,mx,my);button(g,x+232,y+113+lower,18,">",19,mx,my);
        g.drawString(font,menu.rows.getItem(10).getHoverName(),x+192,y+117+lower,0xff65394c,false);
        for(int i=0;i<(tide?9:10);i++){
            if(!tide && i>=4 && i<6)continue;
            int r=y+(i<6?23+i*(tide?18:22):132+lower+(i-6)*22);
            int height=tide && i<6?18:21;
            boolean over=mx>x && mx<x+255 && my>=r && my<r+height;
            g.fill(x+5,r,x+251,r+height,tide?(over?0xffb5e5ed:0xffd6efec):over?0xffffdce2:0xffffeae6);
            var stack=menu.rows.getItem(i);
            if(stack.isEmpty()){
                if(i<6)g.drawString(font,tide?(i==0?"空位 · 天素罗":"空位 · 天素罗宝宝"):i==0?"\u7a7a\u4f4d \u00b7 \u5988\u5988\u72ac":"\u7a7a\u4f4d \u00b7 \u5b9d\u5b9d\u72ac",x+12,r+6,0xff976e77,false);
                continue;
            }
            var t=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
            if(over)target=minecraft.level.getEntity(t.getInt("entity"));
            Entity preview=stack.is(DollUniverse.BABY_EGG.get())?babyPortrait():minecraft.level.getEntity(t.getInt("entity"));
            if(preview instanceof net.minecraft.world.entity.LivingEntity doll){
                net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventoryFollowsMouse(
                    g,x+5,r,x+27,r+height,doll instanceof MamaAnon?14:doll instanceof Tensura?17:doll instanceof BabyTensura?44:25,0f,x+16,r+10,doll);
            }else g.renderItem(stack,x+8,r+2);
            int traits=t.getInt("traits");
            g.drawString(font,font.plainSubstrByWidth(stack.getHoverName().getString(),76),x+28,r+(traits==0?6:1),0xff482937,false);
            if(traits!=0){
                String kind=tide?"宝宝":(traits&2)!=0?"\u722c\u884c":"\u7ad9\u7acb";
                if((traits&4)!=0)kind+=" \u00b7 \u957f\u4e0d\u5927";
                g.drawString(font,kind,x+28,r+(tide?9:11),(traits&4)!=0?0xff994161:0xff795565,false);
            }
            g.drawString(font,font.plainSubstrByWidth(t.getString("status"),i<6?70:96),x+105,r+6,0xff785363,false);
            if(t.getBoolean("egg")){
                g.drawString(font,"\u624b\u52a8\u6316\u53d6",x+192,r+6,0xff976e77,false);
            }else if(i<6){
                button(g,x+176,r+2,35,t.getBoolean("follow")?"\u5c45\u5bb6":"\u8ddf\u968f",i,mx,my);
                button(g,x+213,r+2,35,"\u89e3\u7ed1",6+i,mx,my);
            }else button(g,x+206,r+2,42,t.getBoolean("full")?"\u5df2\u6ee1":t.getBoolean("bound")?"\u8f6c\u79fb":"\u7ed1\u5b9a",t.getBoolean("full")?-1:i+6,mx,my);
        }
        light(target);
    }
    public boolean mouseClicked(double x,double y,int b){
        if(b==0 && hit>=0){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,hit);hit=-1;}
        return true;
    }
}