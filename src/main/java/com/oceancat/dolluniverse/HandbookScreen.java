package com.oceancat.dolluniverse;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import static com.oceancat.dolluniverse.DollUniverse.*;

final class HandbookScreen extends Screen {
    private record Entry(Item icon, String info, String recipe) {
        Entry(Item icon,String info){this(icon,info,BuiltInRegistries.ITEM.getKey(icon).getPath());}
    }
    private record Doll(Item icon,String info,String more) {}
    private final List<Doll> dolls = List.of(
        new Doll(MAMA_EGG.get(),"用水果三明治亲手喂她认主，同家的宝宝也会认主。苹果、虾米和薯片能回血。\n双手空着右键头部安慰，点身体切换坐下和跟随。\n在平原、森林、樱花林等地留意野生妈妈犬。",
            "主人可交给她剑或斧协助战斗，空手右键收回。\n给她穿背包后点背部打开。空手点尾巴让她抱起或放下宝宝。可交给她最多三瓶瓶瓶奶。\n她递出礼物时，靠近右键收下。"),
        new Doll(BABY_EGG.get(),"拿白色瓶瓶奶吸引她，右键喂奶，喝完认主。她抱着空瓶等你时，右键取回。\n主人空手摸头安慰，点身体切换坐下和跟随。让她坐下，夜里就能就地睡。",growth("瓶瓶奶")),
        new Doll(TENSURA_EGG.get(),"平原、森林、樱花林等地可遇到独行的天素罗。她能浮水，不会溺水。\n手拿薯片引她讨食，亲手喂才能认主，同家的宝宝也会认主。地上捡到的不算。\n虾米、苹果和水果三明治可回血。一直拿薯片不给，她会委屈大哭。",
            "主人双手空着右键摸头安慰，点脚或背面切换坐下和跟随。连续摸肚肚会惹哭她。\n潜行攻击野生或自己的天素罗，沿视线水平方向发射！会误伤宠物和娃娃，撞到目标或墙她也掉１点血。"),
        new Doll(LITTLE_EGG.get(),"拿黄色虾米糊糊瓶瓶奶吸引她，右键喂食认主，立即拿回空瓶。白奶不适用。\n受惊后可空手摸头安慰。平静时点身体切换坐下和跟随。赶路会滚成球，落水会浮起，不会溺水。",growth("虾米糊糊瓶瓶奶"))
    );
    private static String growth(String milk){
        return "在加载区域活动约两小时后长大。每喝完一瓶"+milk+"，成长时间缩短十分钟。\n想留住宝宝模样，可在长大前喂生长抑制液，效果永久。\n长大后保留主人和名字。";
    }
    private final List<Entry> items=List.of(
        new Entry(EMPTY.get(),"右键成年奶牛直接装奶，也能配合虾米做黄瓶。"),
        new Entry(MILK.get(),"宝宝犬的白奶。喂给妈妈犬可储备，最多三瓶。"),
        new Entry(SHRIMP_MILK.get(),"小天素罗专属。右键喂食后立刻返还空奶瓶。"),
        new Entry(INHIBITOR.get(),"宝宝娃娃通用。喝完永久停止成长，请慎用。"),
        new Entry(SANDWICH.get(),"妈妈犬最爱，亲喂认主。天素罗和玩家也能吃。"),
        new Entry(CHIPS.get(),"亲喂天素罗可认主。妈妈犬也能吃，但不会认主。"),
        new Entry(SHRIMP.get(),"在水源中放下虾笼，装满后右键收取虾米。\n玩家食用回复２点生命。妈妈犬和天素罗也能吃。想喂小天素罗，先和空奶瓶合成黄瓶。",null),
        new Entry(TRAP_ITEM.get(),"放入水源，等２～４分钟。满笼点右键收１～３只，可重复用。"),
        new Entry(BASE.get(),"娃娃死亡时掉落。可做毛球。拆解后白羊毛留在格内。","salvage_doll"),
        new Entry(HAIR.get(),"妈妈犬和宝宝犬掉落。配胚子做粉色毛球，或拆成线。","string_from_pink_fur"),
        new Entry(YELLOW_HAIR.get(),"大天素罗掉落。配胚子做黄色毛球，或拆成线。","string_from_yellow_fur"),
        new Entry(PACK.get(),"１８格。放地上或给妈妈犬穿戴。右键背包打开，可在界面卸下。"),
        new Entry(BALL.get(),"放地上约１０～２０分钟孵出宝宝犬，孵化前可挖回。"),
        new Entry(YELLOW_BALL.get(),"放地上约１０～２０分钟孵出小天素罗，也可点小窝空宝宝位。"),
        new Entry(NEST_ITEM.get(),"犬类娃娃专用。平地留３×２格。右键管理，详见娃娃第３页。"),
        new Entry(TIDE_ITEM.get(),"天素罗专用。留３×２格。右键管理，详见娃娃第３页。"),
        egg(MAMA_EGG.get(),"妈妈犬"),egg(BABY_EGG.get(),"宝宝犬"),
        egg(TENSURA_EGG.get(),"天素罗"),egg(LITTLE_EGG.get(),"天素罗宝宝"),
        new Entry(HANDBOOK.get(),"首次进入世界赠送。手持右键翻阅，点模组材料查来源。")
    );
    private static Entry egg(Item item,String name){
        return new Entry(item,"在创造模式的刷怪蛋栏获取。\n对地面右键生成"+name+"。生成后仍需喂食认主。",null);
    }
    private static final String HOME="在平地放好对应小窝，空手右键绑定３２格内自己的娃娃。可切换跟随或居家，夜间回窝。用染料换色，命名牌改名。\n白天有空位时，妈妈有机会回窝留下毛球。窝内孵出的宝宝自动认主并绑定。";
    private static final int INK=0x503744, ROSE=0xa34655, TEAL=0x236962;
    private int x,y,doll,selected,page;
    private boolean catalog;
    private ItemStack hover=ItemStack.EMPTY;
    private record Area(int x,int y,int w,int h,Runnable click){
        boolean contains(double a,double b){return a>=x&&a<x+w&&b>=y&&b<y+h;}
    }
    private final List<Area> links=new ArrayList<>();
    HandbookScreen(){super(HANDBOOK.get().getDescription());}
    @Override public boolean isPauseScreen(){return false;}
    private void box(GuiGraphics g,int u,int v,int w,int h,int color){
        g.fill(x+u,y+v,x+u+w,y+v+h,0xff000000|color);
    }
    private void label(GuiGraphics g,String s,int u,int v,int color){
        g.drawString(font,s,x+u,y+v,color,false);
    }
    private void button(GuiGraphics g,int u,int v,int w,int h,String s,boolean active,Runnable click){
        Area a=new Area(x+u,y+v,w,h,click);
        links.add(a);
        boolean over=a.contains(mouseX,mouseY);
        box(g,u,v,w,h,over?0xeab675:active?(catalog?TEAL:ROSE):0xf0dfc6);
        label(g,s,u+(w-font.width(s))/2,v+(h-8)/2,active&&!over?0xfffaf0:INK);
    }
    private int mouseX,mouseY;
    private void icon(GuiGraphics g,ItemStack stack,int u,int v){
        if(stack.isEmpty())return;
        g.renderItem(stack,x+u,y+v);
        g.renderItemDecorations(font,stack,x+u,y+v);
        if(mouseX>=x+u&&mouseX<x+u+16&&mouseY>=y+v&&mouseY<y+v+16)hover=stack;
    }
    private void paragraph(GuiGraphics g,String s,int v){
        for(var line:font.split(Component.literal(s),129)){
            g.drawString(font,line,x+164,y+v,INK,false);
            v+=11;
        }
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        renderBackground(g,mx,my,delta);
        x=(width-306)/2;y=(height-202)/2;
        links.clear();hover=ItemStack.EMPTY;mouseX=mx;mouseY=my;
        box(g,0,0,306,202,0x653847);box(g,2,2,302,197,0xab5759);
        box(g,5,5,296,191,0xd7b68e);box(g,6,5,294,188,0xfff6df);
        box(g,149,5,8,188,0xf1dec2);box(g,152,5,2,188,0xd2b697);
        for(int i=15;i<190;i+=17)box(g,148,i,10,2,0xb98266);
        button(g,14,13,61,18,"娃娃",!catalog,()->catalog=false);
        button(g,78,13,61,18,"物品",catalog,()->catalog=true);
        button(g,277,12,16,16,"×",false,this::onClose);
        box(g,163,34,130,1,0xd8b997);
        if(catalog)catalog(g);else guide(g);
        if(!hover.isEmpty())g.renderTooltip(font,hover,mx,my);
    }
    private String name(Entry e){return e.icon.getDescription().getString();}
    private String dollName(Doll e){
        String id=BuiltInRegistries.ITEM.getKey(e.icon).getPath().replace("_spawn_egg","");
        return Component.translatable("entity.dolluniverse."+id).getString();
    }
    private void guide(GuiGraphics g){
        for(int i=0;i<4;i++){
            int index=i,v=39+i*31;
            Doll e=dolls.get(i);
            button(g,14,v,125,27,"    "+dollName(e),doll==i,()->{doll=index;page=0;});
            icon(g,e.icon.getDefaultInstance(),20,v+5);
        }
        label(g,"娃娃手册  /  照料篇",17,173,ROSE);
        Doll e=dolls.get(doll);
        label(g,page==3?"家庭与设置":page==2?"小窝与孵化":dollName(e),164,17,ROSE);
        String family=doll<2?"棉花娃娃小窝有空位时，妈妈每次留下一颗粉色毛球。":"潮汐小窝有空位时，妈妈通常会补齐空位，也可能只留一颗黄毛球。";
        paragraph(g,switch(page){
            case 0 -> e.info;
            case 1 -> e.more;
            case 2 -> HOME;
            default -> family+"\n成功后约一小时才能再次产毛球。\n娃娃太吵时，在模组设置打开「多只娃娃共享语音」，让她们共用语音冷却。";
        },43);
        button(g,164,169,35,17,"<",false,()->turn(-1));
        label(g,(page+1)+" / 4",216,173,ROSE);
        button(g,257,169,35,17,">",false,()->turn(1));
    }
    private void catalog(GuiGraphics g){
        for(int i=0;i<items.size();i++){
            int u=15+i%4*32,v=37+i/4*26,index=i;
            button(g,u,v,28,24,"",selected==i,()->selected=index);
            icon(g,items.get(i).icon.getDefaultInstance(),u+6,v+4);
        }
        label(g,"悬停查看 · 点击查阅",16,174,TEAL);
        Entry e=items.get(selected);
        icon(g,e.icon.getDefaultInstance(),163,12);
        String title=name(e);
        label(g,font.plainSubstrByWidth(title,94),181,17,TEAL);
        paragraph(g,e.info,42);
        if(e.recipe==null||minecraft.level==null)return;
        var key=ResourceLocation.fromNamespaceAndPath(MODID,e.recipe);
        var holder=minecraft.level.getRecipeManager().byKey(key);
        if(holder.isEmpty()){label(g,"当前世界无此配方",164,108,ROSE);return;}
        var recipe=holder.get().value();
        boolean salvage=e.icon==BASE.get();
        boolean shaped=recipe instanceof ShapedRecipe;
        int columns=recipe instanceof ShapedRecipe s?s.getWidth():3;
        label(g,shaped?"工作台 · 按图摆放":e.recipe.startsWith("string_")||salvage?"拆解 · 任意位置":"合成 · 任意位置",164,97,TEAL);
        var inputs=recipe.getIngredients();
        int cycle=(int)(net.minecraft.Util.getMillis()/1500);
        for(int i=0;i<9;i++){
            int u=164+i%3*21,v=111+i/3*21;
            box(g,u,v,20,20,0xd5bb99);
            box(g,u+1,v+1,18,18,0xf6e7cf);
            int slot=i/3*columns+i%3;
            if(i%3>=columns||slot>=inputs.size())continue;
            var choices=inputs.get(slot).getItems();
            if(choices.length==0)continue;
            ItemStack stack=choices[Math.floorMod(cycle,choices.length)];
            icon(g,stack,u+2,v+2);
            for(int k=0;k<items.size();k++)if(stack.is(items.get(k).icon)){
                int dest=k;
                links.add(new Area(x+u,y+v,20,20,()->selected=dest));
                break;
            }
        }
        label(g,"→",232,137,TEAL);
        box(g,249,130,salvage?44:22,22,0xbadbc9);
        icon(g,recipe.getResultItem(minecraft.level.registryAccess()),252,133);
        if(salvage)icon(g,Items.WHITE_WOOL.getDefaultInstance(),273,133);
        if(inputs.stream().anyMatch(t->t.getItems().length>1))label(g,"轮换图标均可选用",164,178,TEAL);
    }
    private void turn(int d){
        if(catalog)selected=Math.floorMod(selected+d,items.size());
        else page=Math.floorMod(page+d,4);
    }
    @Override public boolean mouseScrolled(double a,double b,double dx,double dy){
        if(dy!=0)turn(dy>0?-1:1);
        return true;
    }
    @Override public boolean mouseClicked(double a,double b,int key){
        if(key==0)for(Area link:links)if(link.contains(a,b)){link.click.run();return true;}
        return super.mouseClicked(a,b,key);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==262||key==263){turn(key==262?1:-1);return true;}
        return super.keyPressed(key,scan,mods);
    }
}
