package com.oceancat.dolluniverse;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@EventBusSubscriber(modid = DollUniverse.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public class Client {
    @SubscribeEvent
    public static void menus(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent e){e.register(DollUniverse.MENU.get(),NestScreen::new);e.register(DollUniverse.PACK_MENU.get(),PackScreen::new);}
    @SubscribeEvent
    public static void settings(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event){
        DollUniverse.openHandbook = () -> net.minecraft.client.Minecraft.getInstance().setScreen(new HandbookScreen());
        net.neoforged.fml.ModList.get().getModContainerById(DollUniverse.MODID).orElseThrow()
            .registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                (container,parent)->new DollSettings(parent));
    }
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(DollUniverse.BABY_TENSURA.get(),LittleRenderer::new);
        event.registerEntityRenderer(DollUniverse.TENSURA.get(), TensuraRenderer::new);
        event.registerEntityRenderer(DollUniverse.MAMA.get(), MamaRenderer::new);
        Tensura.voiceHandler=TensuraSound::replace;
        BabyAnon.voiceHandler=PetVoice::replace;
        MamaAnon.voiceHandler=MotherSound::replace;
        event.registerEntityRenderer(DollUniverse.BABY.get(), ctx ->
            new PetRenderer(ctx));
    }
    @SubscribeEvent
    public static void particles(net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(DollUniverse.SLEEP_Z.get(), sprites ->
            (type,level,x,y,z,vx,vy,vz) -> new SleepZ(level,x,y,z,vx,vy,vz,sprites));
    }
    static final class SleepZ extends net.minecraft.client.particle.TextureSheetParticle {
        SleepZ(net.minecraft.client.multiplayer.ClientLevel level,double x,double y,double z,
               double vx,double vy,double vz,net.minecraft.client.particle.SpriteSet sprites) {
            super(level,x,y,z);
            pickSprite(sprites);
            lifetime=43;
            hasPhysics=false;
            xd=vx;yd=vy;zd=vz;
            quadSize=.055f;
        }
        @Override public net.minecraft.client.particle.ParticleRenderType getRenderType() {
            return net.minecraft.client.particle.ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
        @Override protected int getLightColor(float partial){return 0xF000F0;}
        @Override public void tick() {
            xo=x;yo=y;zo=z;
            if (++age>=lifetime) {remove();return;}
            float t=(float)age/lifetime;
            double sway=1+.65*Math.sin(7*t);
            setPos(x+xd*sway,y+yd,z+zd*sway);
            quadSize=.055f+.04f*t;
            alpha=Math.min(1,(1-t)*4);
        }
    }
    // Capture animated points before the shared GeckoLib model is reused for another mother.
    private record RidePoint(int mother,int seat,int tick,net.minecraft.world.phys.Vec3 point){}
    private static final java.util.Map<BabyAnon,RidePoint> ridePoints=new java.util.WeakHashMap<>();
    private static void bindRide(MamaAnon m,int seat,software.bernie.geckolib.cache.object.GeoBone bone,
                                 float y,float z,float heightOffset){
        if(m.getPassengers().size()<=seat || !(m.getPassengers().get(seat) instanceof BabyAnon baby))return;
        var chain=new java.util.ArrayDeque<software.bernie.geckolib.cache.object.GeoBone>();
        for(var part=bone;part!=null;part=part.getParent())chain.push(part);
        var pose=new com.mojang.blaze3d.vertex.PoseStack();
        while(!chain.isEmpty())software.bernie.geckolib.util.RenderUtil.prepMatrixForBone(pose,chain.pop());
        var v=pose.last().pose().transformPosition(new org.joml.Vector3f(0,y/16,z/16)).mul(.48f);
        ridePoints.put(baby,new RidePoint(m.getId(),seat,m.tickCount,
            new net.minecraft.world.phys.Vec3(v.x,v.y+heightOffset,v.z)));
    }

    static abstract class PatRenderer<T extends net.minecraft.world.entity.LivingEntity & software.bernie.geckolib.animatable.GeoEntity>
            extends GeoEntityRenderer<T>{
        PatRenderer(net.minecraft.client.renderer.entity.EntityRendererProvider.Context ctx,GeoModel<T> model){super(ctx,model);}
        @Override public void scaleModelForRender(float width,float height,com.mojang.blaze3d.vertex.PoseStack pose,
                T pet,software.bernie.geckolib.cache.object.BakedGeoModel model,boolean reRender,float partial,int light,int overlay){
            super.scaleModelForRender(width,height,pose,pet,model,reRender,partial,light,overlay);
            if(reRender)return;
            int start=pet instanceof BabyAnon b?b.patStart:pet instanceof MamaAnon m?m.patStart:((BabyTensura)pet).patStart;
            float pulse=TensuraTouch.pulse(pet.tickCount-start+partial);
            if(pulse!=0)pose.scale(1+.55f*pulse,1-pulse,1+.4f*pulse);
        }
    }
    static final class LittleRenderer extends PatRenderer<BabyTensura>{
        @Override public net.minecraft.world.phys.Vec3 getRenderOffset(BabyTensura t,float partial){
            var base=super.getRenderOffset(t,partial);
            if(t.heldBy()<0)return base;
            var dog=t.level().getEntity(t.heldBy());
            if(!(dog instanceof net.minecraft.world.entity.LivingEntity d) || !d.isAlive() || d.distanceToSqr(t)>9)return base;
            float age=Math.max(0,t.liftAge(partial));
            boolean cascade=d instanceof MamaAnon;
            float duration=cascade?LittlePlay.CASCADE:LittlePlay.HUG;
            double blend=net.minecraft.util.Mth.clamp(Math.min(age,duration-age)/8,0,1);
            blend=blend*blend*(3-2*blend);
            double x,y,z;
            if(cascade){
                // A throw every eight ticks. Each ball spends four ticks in the catching hand.
                double phase=(age+t.slot()*16)%48;
                int side=phase<24?1:-1;
                double beat=phase%24;
                if(beat<4){
                    double u=beat/4;
                    x=side*(.35-.24*u);
                    y=.59-.055*Math.sin(Math.PI*u);z=.51;
                }else{
                    double u=(beat-4)/20;
                    x=side*(.11-.46*u);
                    y=.59+3.76*u*(1-u);z=.51+.13*Math.sin(2*Math.PI*u);
                }
            }else{
                x=.04*Math.sin(age*.24);y=.115+.018*Math.cos(age*.48);z=.29;
            }
            var f=net.minecraft.world.phys.Vec3.directionFromRotation(0,net.minecraft.util.Mth.rotLerp(partial,d.yBodyRotO,d.yBodyRot));
            var pos=d.getPosition(partial).add(f.scale(z)).add(f.z*x,y,-f.x*x);
            return base.add(pos.subtract(t.getPosition(partial)).scale(blend));
        }
        LittleRenderer(net.minecraft.client.renderer.entity.EntityRendererProvider.Context context){
            super(context,new GeoModel<BabyTensura>(){
                private ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath(DollUniverse.MODID,path);}
                @Override public void setCustomAnimations(BabyTensura t,long id,software.bernie.geckolib.animation.AnimationState<BabyTensura> state){
                    getBone("bottle").ifPresent(b->{
                        b.setHidden(!t.showingBottle());
                        b.setRotX(1.16f+.055f*(float)Math.sin((t.tickCount+state.getPartialTick())*.64));
                    });
                }
                public ResourceLocation getModelResource(BabyTensura t){return id("geo/baby_tensura.geo.json");}
                public ResourceLocation getTextureResource(BabyTensura t){return id("textures/entity/baby_tensura.png");}
                public ResourceLocation getAnimationResource(BabyTensura t){return id("animations/baby_tensura.animation.json");}
            });
            withScale(.55f);shadowRadius=.13f;
        }
    }
    static final class TensuraRenderer extends GeoEntityRenderer<Tensura> {
        @Override public net.minecraft.world.phys.Vec3 getRenderOffset(Tensura t,float partial){
            var base=super.getRenderOffset(t,partial);
            MamaAnon m=t.mama();
            if(m==null || m.distanceToSqr(t)>2)return base;
            float age=m.elapsed(partial);
            float yaw=net.minecraft.util.Mth.rotLerp(partial,m.yBodyRotO,m.yBodyRot);
            var front=net.minecraft.world.phys.Vec3.directionFromRotation(0,yaw);
            double lift,reach,blend;
            if(t.pillow()){
                lift=0;reach=PlushMotion.PILLOW_GAP;blend=1;
            }else if(m.fun()==MamaAnon.SNUGGLE){
                blend=PlushMotion.lift(age);lift=.34+.018*Math.sin(age*.25);reach=PlushMotion.HUG_GAP;
            }else if(m.fun()==MamaAnon.DRUM){
                blend=PlushMotion.smooth(Math.min(age,PlushMotion.INTRO+MamaVoice.LENGTH[MamaVoice.PLAY]-age)/7);
                lift=.29*PlushMotion.jump(age);reach=PlushMotion.PRESS_GAP;
            }else return base;
            var delta=m.getPosition(partial).add(front.scale(reach)).subtract(t.getPosition(partial));
            if(t.pillow() && !t.isOrderedToSit())blend=Math.min(1,.035/Math.max(.001,delta.horizontalDistance()));
            return base.add(delta.x*blend,(t.pillow()?0:delta.y+lift)*blend,delta.z*blend);
        }
        TensuraRenderer(net.minecraft.client.renderer.entity.EntityRendererProvider.Context context) {
            super(context, new TensuraModel());
            withScale(.55f);
            shadowRadius = .26f;
        }
    }
    static final class TensuraModel extends GeoModel<Tensura> {
        @Override public void setCustomAnimations(Tensura t,long id,software.bernie.geckolib.animation.AnimationState<Tensura> state){
            MamaAnon m=t.mama();
            float age=m!=null && m.fun()==MamaAnon.DRUM?m.elapsed(state.getPartialTick()):0;
            getBone("packet").ifPresent(b->b.setHidden(t.otherMeal()));
            getBone("crumbs").ifPresent(b->b.setHidden(t.otherMeal()));
            float squeeze=PlushMotion.press(age),spring=PlushMotion.jump(age);
            float pulse=t.bellyPulse(state.getPartialTick());
            float bounce=t.trampolinePulse(state.getPartialTick());
            getBone("elastic").ifPresent(b->{
                b.setScaleY(1-bounce);
                b.setScaleX(1+.48f*bounce);
                b.setScaleZ(1+.33f*bounce);
            });
            getBone("root").ifPresent(b->{
                b.setScaleY(1-.32f*squeeze+.07f*spring-pulse);
                b.setScaleX(1+.19f*squeeze-.03f*spring+.55f*pulse);
                b.setScaleZ(1+.13f*squeeze-.03f*spring+.4f*pulse);
            });
        }
        private ResourceLocation id(String name) { return ResourceLocation.fromNamespaceAndPath("dolluniverse", name); }
        public ResourceLocation getModelResource(Tensura t) { return id("geo/tensura.geo.json"); }
        public ResourceLocation getTextureResource(Tensura t) { return id("textures/entity/tensura.png"); }
        public ResourceLocation getAnimationResource(Tensura t) { return id("animations/tensura.animation.json"); }
    }
    static class PetRenderer extends PatRenderer<BabyAnon> {
        @Override public net.minecraft.world.phys.Vec3 getRenderOffset(BabyAnon baby,float partial){
            var base=super.getRenderOffset(baby,partial).add(baby.bounceOffset(partial));
            if(baby.getVehicle() instanceof MamaAnon mother){
                var anchor=ridePoints.get(baby);
                if(anchor!=null && anchor.mother()==mother.getId() && anchor.seat()==baby.seat()
                        && Math.abs(mother.tickCount-anchor.tick())<=1){
                    float yaw=net.minecraft.util.Mth.rotLerp(partial,mother.yBodyRotO,mother.yBodyRot);
                    var shift=anchor.point().yRot((180-yaw)*net.minecraft.util.Mth.DEG_TO_RAD);
                    return base.add(mother.getPosition(partial).add(shift).subtract(baby.getPosition(partial)));
                }
            }
            MamaAnon m=baby.lifter();
            if(m==null)return base;
            double t=m.liftAmount(partial);
            var delta=m.position().subtract(baby.position());
            double r=delta.horizontalDistance();
            double k=r>.01?(r-.59)/r:0;
            return base.add(delta.x*k*t,(.86+delta.y)*t,delta.z*k*t);
        }
        PetRenderer(net.minecraft.client.renderer.entity.EntityRendererProvider.Context ctx) {
            super(ctx,new Model());
            withScale(.32f);shadowRadius=.18f;
            addRenderLayer(new software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer<BabyAnon>(this) {
                @Override protected net.minecraft.world.item.ItemStack getStackForBone(
                        software.bernie.geckolib.cache.object.GeoBone bone,BabyAnon pet) {
                    return pet.playing() && (pet.crawler() ? "toy_center" : "toy_grip").equals(bone.getName()) ? pet.toyStack() : null;
                }
                @Override protected void renderStackForBone(com.mojang.blaze3d.vertex.PoseStack pose,
                        software.bernie.geckolib.cache.object.GeoBone bone,net.minecraft.world.item.ItemStack stack,
                        BabyAnon pet,net.minecraft.client.renderer.MultiBufferSource buffers,float partial,int light,int overlay) {
                    var model=net.minecraft.client.Minecraft.getInstance().getItemRenderer()
                        .getModel(stack,pet.level(),pet,pet.getId());
                    var grip=model.isGui3d() || model.isCustomRenderer() ? ToyGrip.CENTER
                        : ToyGrip.forSprite(model.getParticleIcon().contents());
                    pose.pushPose();
                    if (pet.crawler()) {
                        if (grip.longShape()) pose.mulPose(com.mojang.math.Axis.ZP.rotation(-grip.angle()));
                        float size = grip.longShape() ? .49f : .37f;
                        pose.scale(size,size,size);
                        super.renderStackForBone(pose,bone,stack,pet,buffers,partial,light,overlay);
                        pose.popPose();
                        return;
                    }
                    var arm=bone.getParent();
                    if(arm!=null) pose.mulPose(new org.joml.Quaternionf().rotationZYX(
                        arm.getRotZ(),arm.getRotY(),arm.getRotX()).conjugate());
                    float sweep=(float)Math.sin((pet.tickCount+partial)*.54);
                    pose.mulPose(com.mojang.math.Axis.YP.rotation(.28f+.14f*sweep));
                    if(grip.longShape()){
                        pose.mulPose(com.mojang.math.Axis.ZP.rotation(.08f+.23f*sweep-grip.angle()));
                        pose.scale(.51f,.51f,.51f);
                        pose.translate(-grip.x(),-grip.y(),0);
                    } else {
                        pose.translate(.075f,0,0);
                        pose.mulPose(com.mojang.math.Axis.ZP.rotation(.22f*sweep));
                        pose.scale(.39f,.39f,.39f);
                    }
                    super.renderStackForBone(pose,bone,stack,pet,buffers,partial,light,overlay);
                    pose.popPose();
                }
                @Override protected net.minecraft.world.item.ItemDisplayContext getTransformTypeForStack(
                        software.bernie.geckolib.cache.object.GeoBone bone,net.minecraft.world.item.ItemStack stack,BabyAnon pet) {
                    return net.minecraft.world.item.ItemDisplayContext.NONE;
                }
            });
        }
    }
    static class Model extends GeoModel<BabyAnon> {
        private ResourceLocation path(String path) {
            return ResourceLocation.fromNamespaceAndPath(DollUniverse.MODID, path);
        }
        public ResourceLocation getModelResource(BabyAnon pet) {return path("geo/baby_anon.geo.json");}
        public ResourceLocation getTextureResource(BabyAnon pet) {return path("textures/entity/baby_anon"+pet.expression()+".png");}
        @Override public void setCustomAnimations(BabyAnon pet, long id, software.bernie.geckolib.animation.AnimationState<BabyAnon> state) {
            float solo=pet.soloAge(state.getPartialTick());
            boolean chase=solo>=0 && pet.crawler();
            double strength=chase?FamilyMotion.chase(solo):0;
            double breath=chase?FamilyMotion.pant(solo):0;
            getBone("solo_turn").ifPresent(b->{
                double angle=chase?FamilyMotion.turns(solo)*Math.PI*2:0;
                double hop=pet.bounceAge(state.getPartialTick());
                  double lift=PlayArc.lift(hop);
                  double squash=hop>=23 && hop<PlayArc.OFF-8?Math.max(0,1-lift*4):0;
                  b.setScaleY((float)(1-.12*squash+.08*lift));
                  b.setScaleX((float)(1+.07*squash));
                  b.setRotZ((float)(.21*lift*Math.sin((hop-14)*Math.PI/10)));
                  b.setRotY((float)angle);
                b.setPosX((float)(-6*strength*Math.cos(angle)));
                b.setPosZ((float)(-6*strength*Math.sin(angle)));
                b.setPosY((float)(breath*.18*Math.sin(solo*.42)));
            });
            String face = pet.expression();
            for (String side : new String[]{"l","r"}) {
                getBone("pad_"+side).ifPresent(b -> b.setHidden(pet.crawler()));
                getBone("plain_"+side).ifPresent(b -> b.setHidden(!pet.crawler()));
            }
            getBone("pout").ifPresent(b -> b.setHidden(!pet.crawler() || pet.playing() || !(face.isEmpty() || face.equals("_blink"))));
            boolean drink = pet.milkState()==BabyAnon.DRINK;
            float sip = (float)Math.sin((pet.tickCount+state.getPartialTick())*.42);
            getBone("milk_full").ifPresent(b -> {
                b.setHidden(!drink);
                b.setRotX(.24f + sip*.052f);
            });
            getBone("milk_empty").ifPresent(b -> {
                b.setHidden(pet.milkState()!=BabyAnon.WAIT);
                b.setRotX(.05f);
                b.setPosY(-2.35f);
            });
            getBone("head").ifPresent(b -> {
                if(solo>=0){
                    if(chase){
                        b.setRotY((float)(strength*1.05));
                        b.setRotX((float)(-.18*strength+breath*(-.13+.045*Math.sin(solo*.42))));
                    }
                    return;
                }
                if(pet.seat()==1)return;
                if(pet.seat()==2){b.setRotY(0);b.setRotX(-.32f);return;}
                if (pet.playing() && pet.crawler()) {
                    float phase=(pet.tickCount+state.getPartialTick())*.24f;
                    b.setRotX(-.10f+.025f*(float)Math.cos(phase*2));
                    b.setRotY(.065f*(float)Math.sin(phase));
                    return;
                }
                if (pet.playing()) {
                    float phase=(pet.tickCount+state.getPartialTick())*.35f;
                    b.setRotX(-.07f+.05f*(float)Math.sin(phase));
                    b.setRotY(.27f+.09f*(float)Math.cos(phase));
                    return;
                }
                if (pet.napping()) {
                    float phase=(pet.tickCount+state.getPartialTick())*.072f;
                    b.setRotX(-.008f+.008f*(float)Math.sin(phase));
                    b.setRotY(pet.crawler()?.38f:.015f);
                    return;
                }
                if (drink) {
                    b.setRotX(.035f+.018f*sip);
                    b.setRotY(0);
                    return;
                }
                float t = state.getPartialTick();
                b.setRotX((float)Math.toRadians(net.minecraft.util.Mth.lerp(t,pet.lastPitch,pet.pitchLook)));
                float shake = 0;
                if (pet.crawling() && pet.milkState()==BabyAnon.ASK) {
                    float phase = (pet.tickCount+t)*.31f + pet.getId();
                    shake = .25f*(float)Math.sin(phase);
                    b.setRotZ(.075f*(float)Math.sin(phase+.6f));
                }
                if (pet.patTicks > 0 && pet.tearTicks == 0) {
                    double progress = (32 - pet.patTicks + t) / 32.0;
                    shake = (float)(Math.sin(Math.PI * progress) * Math.sin(4 * Math.PI * progress) * .18);
                }
                b.setRotY((float)Math.toRadians(net.minecraft.util.Mth.lerp(t,pet.lastYaw,pet.yawLook)) + shake);
            });
            if(pet.huggingLittle()){
                float sway=.16f*(float)Math.sin((pet.tickCount+state.getPartialTick())*.24);
                getBone("head").ifPresent(b->{b.setRotX(-.19f);b.setRotY(sway);b.setRotZ(sway*.65f);});
                for(int sign:new int[]{-1,1})getBone(sign==1?"arm_r":"arm_l").ifPresent(b->{
                    b.setRotX(1.37f+sway*sign);b.setRotY(sign*.22f);b.setRotZ(0);b.setPosZ(-5);
                });
            }
        }
        public ResourceLocation getAnimationResource(BabyAnon pet) {return path("animations/baby_anon.animation.json");}
    }

    static final class MamaRenderer extends PatRenderer<MamaAnon> {
        MamaRenderer(net.minecraft.client.renderer.entity.EntityRendererProvider.Context ctx) {
            super(ctx,new MamaModel());
            withScale(.48f);
            shadowRadius=.32f;
            addRenderLayer(new software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer<MamaAnon>(this) {
                @Override protected net.minecraft.world.item.ItemStack getStackForBone(
                        software.bernie.geckolib.cache.object.GeoBone bone,MamaAnon m){
                    if("pack_anchor".equals(bone.getName()) && m.hasPack())return DollUniverse.PACK.get().getDefaultInstance();
                    if("weapon_grip".equals(bone.getName()) && m.showWeapon())return m.getMainHandItem();
                    if("food_grip".equals(bone.getName()) && !m.treasure().isEmpty() && !m.eatingDoll())return m.treasure();
                    return "food_grip".equals(bone.getName()) && m.eatingDoll() && !m.sandwichMeal() && m.hurtTime==0
                        ? m.meal() : null;
                }
                @Override protected void renderStackForBone(com.mojang.blaze3d.vertex.PoseStack pose,
                        software.bernie.geckolib.cache.object.GeoBone bone,net.minecraft.world.item.ItemStack stack,
                        MamaAnon m,net.minecraft.client.renderer.MultiBufferSource buffers,float partial,int light,int overlay){
                    if("pack_anchor".equals(bone.getName())){
                        pose.pushPose();
                        pose.scale(.84f,.61f,.68f);
                        pose.translate(0,1/16f,0);
                        super.renderStackForBone(pose,bone,stack,m,buffers,partial,light,overlay);
                        pose.popPose();
                        return;
                    }
                    pose.pushPose();
                    if("weapon_grip".equals(bone.getName())){
                        var model=net.minecraft.client.Minecraft.getInstance().getItemRenderer().getModel(stack,m.level(),m,m.getId());
                        float t=m.slashTime(partial);
                        pose.mulPose(com.mojang.math.Axis.XP.rotation(BladePose.wrist(t)));
                        if(model.isGui3d() || model.isCustomRenderer()){
                            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90));
                            pose.scale(.85f,.85f,.85f);
                        }else{
                            var grip=ToyGrip.forSprite(model.getParticleIcon().contents());
                            if(stack.getItem() instanceof net.minecraft.world.item.SwordItem ||
                               stack.getItem() instanceof net.minecraft.world.item.AxeItem || !grip.longShape())
                                grip=new ToyGrip(true,.7853982f,-.28f,-.28f);
                            pose.mulPose(com.mojang.math.Axis.YP.rotation(1.23f));
                            pose.mulPose(com.mojang.math.Axis.ZP.rotation(-grip.angle()));
                            pose.scale(.79f,.79f,.79f);
                            pose.translate(-grip.x(),-grip.y(),0);
                        }
                    }else if(!m.treasure().isEmpty() && !m.eatingDoll()){
                        var model=net.minecraft.client.Minecraft.getInstance().getItemRenderer().getModel(stack,m.level(),m,m.getId());
                        var grip=model.isGui3d() || model.isCustomRenderer()?ToyGrip.CENTER:ToyGrip.forSprite(model.getParticleIcon().contents());
                        float sway=m.fun()==MamaAnon.TOY?(float)Math.sin(m.elapsed(partial)*.32):0;
                        pose.mulPose(com.mojang.math.Axis.ZP.rotation(.17f*sway-(grip.longShape()?grip.angle():0)));
                        float size=grip.longShape()?.44f:.38f;
                        pose.scale(size,size,size);
                    }else pose.scale(.52f,.52f,.52f);
                    super.renderStackForBone(pose,bone,stack,m,buffers,partial,light,overlay);
                    pose.popPose();
                }
                @Override protected net.minecraft.world.item.ItemDisplayContext getTransformTypeForStack(
                        software.bernie.geckolib.cache.object.GeoBone bone,net.minecraft.world.item.ItemStack stack,MamaAnon m){
                    if("weapon_grip".equals(bone.getName())){
                        var model=net.minecraft.client.Minecraft.getInstance().getItemRenderer().getModel(stack,m.level(),m,m.getId());
                        if(model.isGui3d() || model.isCustomRenderer())return net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
                    }
                    return net.minecraft.world.item.ItemDisplayContext.NONE;
                }
            });
        }
    }
    static final class MamaModel extends GeoModel<MamaAnon> {
        private static ResourceLocation asset(String path) {
            return ResourceLocation.fromNamespaceAndPath(DollUniverse.MODID,path);
        }
        public ResourceLocation getModelResource(MamaAnon m){return asset("geo/mama_anon.geo.json");}
        public ResourceLocation getTextureResource(MamaAnon m){return asset("textures/entity/mama_anon"+m.face()+".png");}
        public ResourceLocation getAnimationResource(MamaAnon m){return asset("animations/mama_anon.animation.json");}
        @Override public void setCustomAnimations(MamaAnon m,long id,software.bernie.geckolib.animation.AnimationState<MamaAnon> state){
            // Refresh on every render, including the early returns for held babies and weapons.
            getBone("eyelids").ifPresent(b -> {
                boolean closed=!m.sleepingDoll() && m.closed();
                b.setHidden(!closed);
                b.setPosZ(closed ? -.23f : 0f);
            });
            getBone("sandwich").ifPresent(part -> part.setHidden(!m.sandwichMeal() || m.hurtTime>0 || m.cryingFace()));
            if(!m.sleepingDoll() && !m.eatingDoll()) getBone("head").ifPresent(h -> {
                float t=state.getPartialTick();
                h.setRotX((float)Math.toRadians(net.minecraft.util.Mth.lerp(t,m.prevPitch,m.pitchLook)));
                float yaw=(float)Math.toRadians(net.minecraft.util.Mth.lerp(t,m.prevYaw,m.yawLook));
                if (m.patTicks>0) {
                    double progress=(32-m.patTicks+t)/32.0;
                    yaw+=.16f*(float)(Math.sin(Math.PI*progress)*Math.sin(4*Math.PI*progress));
                }
                h.setRotY(yaw);
            });
            if(m.carePose()==1 || m.carePose()==3){
                float wave=(float)Math.sin((m.tickCount+state.getPartialTick())*.52);
                boolean low=m.carePose()==3;
                getBone("arm_r").ifPresent(arm->{
                    arm.setRotX((low?1.15f:1.56f)+wave*.12f);
                    arm.setRotY(.48f);
                    arm.setRotZ(0);
                });
            }
            if(m.carryingBaby()){
                getBone("tail_tip").ifPresent(b->bindRide(m,2,b,3.45f,22.4f,0));
                getBone("head").ifPresent(b->bindRide(m,1,b,38,0,-.006f));
            }
            if(m.showWeapon()){
                float t=m.slashTime(state.getPartialTick());
                getBone("arm_r").ifPresent(b->{
                    b.setRotX(BladePose.arm(t));b.setRotY(BladePose.across(t));b.setRotZ(-.055f);b.setPosZ(0);
                });
                if(t<12)getBone("arm_l").ifPresent(b->{
                    b.setRotX(-.46f*BladePose.cut(t));b.setRotZ(-.12f*BladePose.cut(t));
                });
                return;
            }
            if(m.carryingBaby()){
                for(int side:new int[]{-1,1})getBone(side==1?"arm_r":"arm_l").ifPresent(b->{
                    b.setRotX(1.20f);b.setRotY(side*.29f);b.setRotZ(0);b.setPosZ(-3.6f);
                });
                return;
            }
            if(m.holdingPillow()){
                getBone("arm_r").ifPresent(b->{b.setRotX(1.52f);b.setRotY(.35f);b.setPosZ(-1.7f);});
                getBone("arm_l").ifPresent(b->{b.setRotX(1.36f);b.setRotY(-.32f);b.setPosZ(-1.4f);});
            }
            int action=m.fun();
            if(action!=MamaAnon.LIFT && !m.seated() && !m.eatingDoll() && !m.sleepingDoll()){
                for(String name:new String[]{"arm_l","arm_r"})getBone(name).ifPresent(b->b.setPosZ(0));
            }
            if(action!=0 && m.carePose()==0 && !m.sleepingDoll() && !m.eatingDoll()){
                float age=m.elapsed(state.getPartialTick());
                float sway=(float)Math.sin(age*.32);
                boolean carry=(action==MamaAnon.PRANK && !m.treasure().isEmpty()) || action==MamaAnon.TOY || action==MamaAnon.GIFT || action==MamaAnon.OFFER;
                if(action==MamaAnon.JUGGLE){
                    getBone("head").ifPresent(b->{b.setRotY(.17f*(float)Math.sin(age*Math.PI/8));b.setRotX(.22f);});
                    for(int sign:new int[]{1,-1}){
                        double beat=(age+(sign==1?0:8))%16;
                        float scoop=(float)(beat<4?beat/4:1-(beat-4)/12);
                        float pitch=(float)(beat<4?1.54-.23*Math.sin(Math.PI*beat/4):1.54+.52*Math.sin(Math.PI*(beat-4)/12));
                        getBone(sign==1?"arm_r":"arm_l").ifPresent(b->{
                            b.setRotX(pitch);b.setRotY(sign*(-.61f+.87f*scoop));b.setRotZ(0);b.setPosZ(-8.2f);
                        });
                    }
                }else if(action==MamaAnon.SNUGGLE){
                    float up=PlushMotion.lift(age);
                    for(int side:new int[]{-1,1}){
                        getBone(side==1?"arm_r":"arm_l").ifPresent(b->{
                            b.setRotX(.73f+up*1.05f);b.setRotY(side*.24f);b.setRotZ(0);
                            b.setPosZ(-6.8f*up);
                        });
                    }
                }else if(action==MamaAnon.DRUM){
                    float press=PlushMotion.press(age),jump=PlushMotion.jump(age);
                    getBone("arm_r").ifPresent(b->{
                        b.setRotX(2.48f-.96f*press+.24f*jump);
                        b.setRotY(.46f);b.setRotZ(0);b.setPosZ(-7.5f);
                    });
                }else if(carry || action==MamaAnon.LIFT){
                    float high=m.liftAmount(state.getPartialTick());
                    float angle=carry?(action==MamaAnon.OFFER?1.48f:1.15f):.48f+high*1.83f;
                    float swing=action==MamaAnon.TOY?sway*.18f:0;
                    for(int side:new int[]{-1,1}){
                        getBone(side==1?"arm_r":"arm_l").ifPresent(b->{
                            b.setRotX(angle+swing*side);b.setRotY(side*(carry?.64f:.36f));b.setRotZ(0);
                            b.setPosZ(carry?0:-2.3f*high);
                        });
                    }
                    if(carry)getBone("food_grip").ifPresent(b->{
                        b.setPosX(swing*5);b.setPosY(action==MamaAnon.OFFER?-1.8f:-3.5f);
                        b.setPosZ(action==MamaAnon.OFFER?-1.7f:1.0f);
                    });
                }else if(action==MamaAnon.NURSE){
                    float ease=(float)Math.clamp(Math.min(age,68-age)/10f,0f,1f);
                    float pet=(float)Math.sin(age*.34f);
                    getBone("arm_r").ifPresent(b->{
                        b.setRotX(ease*(1.06f+.15f*pet));b.setRotY(ease*.46f);b.setRotZ(0);
                    });
                    getBone("arm_l").ifPresent(b->{
                        b.setRotX(ease*(.89f-.08f*pet));b.setRotY(-ease*.4f);b.setRotZ(0);
                    });
                }else if(action==MamaAnon.PET){
                    getBone("arm_r").ifPresent(b->{
                        b.setRotX((m.funChild()!=null && m.funChild().crawling()?1.15f:1.56f)+.12f*(float)Math.sin(age*.52));
                        b.setRotY(.48f);b.setRotZ(0);
                    });
                }else if(action==MamaAnon.GROOM){
                    float ease=(float)Math.clamp(Math.min(age,72-age)/12f,0f,1f);
                    float brush=(float)Math.sin(age*.34);
                    getBone("tail").ifPresent(b->{b.setRotY(-ease*(1.34f+.09f*brush));b.setRotX(-.14f*ease);});
                    getBone("tail_mid").ifPresent(b->b.setRotY(-.66f*ease));
                    getBone("tail_tip").ifPresent(b->b.setRotX(-.35f*ease));
                    getBone("arm_l").ifPresent(b->{b.setRotX(ease*(-.52f+.36f*brush));b.setRotZ(-.62f*ease);});
                }
            }
        }
    }
}
