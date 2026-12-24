package com.oceancat.dolluniverse;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.particles.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

@Mod(DollUniverse.MODID)
public final class DollUniverse {
    public static final String MODID = "dolluniverse";
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    public static final Supplier<EntityType<BabyAnon>> BABY = TYPES.register("baby_anon",
        () -> EntityType.Builder.<BabyAnon>of(BabyAnon::new, MobCategory.CREATURE)
        .sized(.45f,.63f).clientTrackingRange(8).build("dolluniverse:baby_anon"));

    public static final Supplier<EntityType<MamaAnon>> MAMA = TYPES.register("mama_anon",
        () -> EntityType.Builder.<MamaAnon>of(MamaAnon::new, MobCategory.CREATURE)
        .sized(.68f,1.15f).clientTrackingRange(8).build("dolluniverse:mama_anon"));
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, MODID);
    static final Supplier<SimpleParticleType> SLEEP_Z = PARTICLES.register("sleep_z", () -> new SimpleParticleType(true));
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(Registries.SOUND_EVENT,MODID);
    static final java.util.List<Supplier<SoundEvent>> CLIPS=new java.util.ArrayList<>();
    static final java.util.List<Supplier<SoundEvent>> MAMA_CLIPS=new java.util.ArrayList<>();
    static {
        for(String id:MamaVoice.KEYS){
            String name="mama_"+id;
            MAMA_CLIPS.add(SOUNDS.register(name,()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID,name))));
        }
        for (String key:VoiceBrain.KEYS)
            CLIPS.add(SOUNDS.register(key,()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID,key))));
    }
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    static Runnable openHandbook = () -> {};
    static final Supplier<Item> HANDBOOK = ITEMS.register("doll_handbook", () -> new Item(new Item.Properties().stacksTo(1)){
        @Override public net.minecraft.world.InteractionResultHolder<net.minecraft.world.item.ItemStack> use(
                net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player,
                net.minecraft.world.InteractionHand hand){
            if(level.isClientSide) openHandbook.run();
            return net.minecraft.world.InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
        }
    });
    public static final Supplier<Item> EMPTY = ITEMS.register("empty_bottle", Bottles.Empty::new);
    static final Supplier<Item> INHIBITOR=ITEMS.register("growth_inhibitor",()->new Item(new Item.Properties().stacksTo(16)));
    public static final Supplier<Item> MILK = ITEMS.register("milk_bottle", Bottles.Full::new);
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,MODID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS=DeferredRegister.create(Registries.RECIPE_SERIALIZER,MODID);
    static final Supplier<Item> BABY_EGG=ITEMS.register("baby_anon_spawn_egg", () ->
        new net.neoforged.neoforge.common.DeferredSpawnEggItem(BABY,0xA2D9F5,0xFF90AE,new Item.Properties()));
    static final Supplier<EntityType<Tensura>> TENSURA = TYPES.register("tensura",
        () -> EntityType.Builder.<Tensura>of(Tensura::new, MobCategory.CREATURE)
        .sized(.62f,.86f).clientTrackingRange(8).build("dolluniverse:tensura"));
    static final Supplier<Item> TENSURA_EGG = ITEMS.register("tensura_spawn_egg", () ->
        new net.neoforged.neoforge.common.DeferredSpawnEggItem(TENSURA,0xFFFFFF,0xFFFFFF,new Item.Properties()));
    static final Supplier<Item> MAMA_EGG=ITEMS.register("mama_anon_spawn_egg", () ->
        new net.neoforged.neoforge.common.DeferredSpawnEggItem(MAMA,0xFFB7CD,0x466955,new Item.Properties()));
    static final Supplier<EntityType<BabyTensura>> BABY_TENSURA=TYPES.register("baby_tensura",
        () -> EntityType.Builder.<BabyTensura>of(BabyTensura::new,MobCategory.CREATURE)
            .sized(.27f,.29f).clientTrackingRange(8).build("dolluniverse:baby_tensura"));
    static final Supplier<Item> LITTLE_EGG=ITEMS.register("baby_tensura_spawn_egg",()->
        new net.neoforged.neoforge.common.DeferredSpawnEggItem(BABY_TENSURA,0xffffff,0xffffff,new Item.Properties()));
    static final Supplier<Item> SHRIMP=ITEMS.register("shrimp",()->new Item(new Item.Properties().food(
        new net.minecraft.world.food.FoodProperties.Builder().nutrition(2).saturationModifier(.25f).alwaysEdible().build())){
        @Override public net.minecraft.world.item.ItemStack finishUsingItem(net.minecraft.world.item.ItemStack stack,
                net.minecraft.world.level.Level world,net.minecraft.world.entity.LivingEntity user){
            var result=super.finishUsingItem(stack,world,user);
            if(!world.isClientSide && user instanceof net.minecraft.world.entity.player.Player)user.heal(2f);
            return result;
        }
    });
    static final Supplier<Item> SHRIMP_MILK=ITEMS.register("shrimp_bottle",()->new Item(new Item.Properties().stacksTo(16)));
    static final Supplier<Item> CHIPS = ITEMS.register("chips", () -> new Item(new Item.Properties()));
    static final Supplier<Item> SANDWICH=ITEMS.register("fruit_sandwich", () ->
        new Item(new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder()
            .nutrition(6).saturationModifier(.5f).build())));
    static final Supplier<Item> BASE=ITEMS.register("broken_doll_base",()->new Item(new Item.Properties()));
    static final Supplier<Item> HAIR=ITEMS.register("pink_fur",()->new Item(new Item.Properties()));
    static final Supplier<Item> YELLOW_HAIR=ITEMS.register("yellow_fur",()->new Item(new Item.Properties()));
    static final Supplier<ShrimpTrap> TRAP=BLOCKS.register("shrimp_trap",ShrimpTrap::new);
    static final Supplier<BlockItem> TRAP_ITEM=ITEMS.register("shrimp_trap",()->new BlockItem(TRAP.get(),new Item.Properties()));
    static final Supplier<YellowFurBall> YELLOW=BLOCKS.register("yellow_furball",YellowFurBall::new);
    static final Supplier<BlockItem> YELLOW_BALL=ITEMS.register("yellow_furball",()->new BlockItem(YELLOW.get(),new Item.Properties()));
    static final Supplier<FurBall> PINK=BLOCKS.register("pink_furball",()->new FurBall(BABY));
    static final Supplier<BlockItem> BALL=ITEMS.register("pink_furball",()->new BlockItem(PINK.get(),new Item.Properties()));
    static final Supplier<SimpleCraftingRecipeSerializer<SalvageRecipe>> SALVAGE=SERIALIZERS.register(
        "salvage_doll",()->new SimpleCraftingRecipeSerializer<>(SalvageRecipe::new));
    static final Supplier<CottonNest> NEST=BLOCKS.register("cotton_nest",()->new CottonNest());
    static final Supplier<Pack.Stand> STAND=BLOCKS.register("pup_pack",Pack.Stand::new);
    static final Supplier<BlockItem> PACK=ITEMS.register("pup_pack",()->new BlockItem(STAND.get(),new Item.Properties().stacksTo(1)){
        public boolean canFitInsideContainerItems(){return false;}
    });
    static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,MODID);
    static final Supplier<net.minecraft.world.level.block.entity.BlockEntityType<Pack.Ground>> PACK_BE=BES.register("pup_pack",()->net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(Pack.Ground::new,STAND.get()).build(null));
    static final Supplier<CottonNest> TIDE=BLOCKS.register("tide_nest",()->new CottonNest(true));
    static final Supplier<Item> TIDE_ITEM=ITEMS.register("tide_nest",()->new BlockItem(TIDE.get(),new Item.Properties()));
    static final Supplier<Item> NEST_ITEM=ITEMS.register("cotton_nest",()->new BlockItem(NEST.get(),new Item.Properties()));
    static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS=DeferredRegister.create(Registries.MENU,MODID);
    static final Supplier<net.minecraft.world.inventory.MenuType<Pack.Menu>> PACK_MENU=MENUS.register("pup_pack",()->new net.minecraft.world.inventory.MenuType<>(Pack.Menu::new,net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    static final Supplier<net.minecraft.world.inventory.MenuType<NestMenu>> MENU=MENUS.register("nest",()->new net.minecraft.world.inventory.MenuType<>(NestMenu::new,net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));
    private static void creative(BuildCreativeModeTabContentsEvent e) {
        if(e.getTabKey()==CreativeModeTabs.FUNCTIONAL_BLOCKS){e.accept(NEST_ITEM.get());e.accept(TIDE_ITEM.get());e.accept(TRAP_ITEM.get());}
        if(e.getTabKey()==CreativeModeTabs.FUNCTIONAL_BLOCKS)e.accept(PACK.get());
        if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES)e.accept(HANDBOOK.get());
        if(e.getTabKey()==CreativeModeTabs.SPAWN_EGGS){
            e.accept(BABY_EGG.get());
            e.accept(MAMA_EGG.get()); e.accept(TENSURA_EGG.get());e.accept(LITTLE_EGG.get());
        }
        if(e.getTabKey()==CreativeModeTabs.INGREDIENTS){
            e.accept(BASE.get());e.accept(HAIR.get());e.accept(BALL.get());
            e.accept(YELLOW_HAIR.get());e.accept(YELLOW_BALL.get());
        }
        if (e.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            e.accept(EMPTY.get());
            e.accept(MILK.get());e.accept(SHRIMP.get());e.accept(SHRIMP_MILK.get());
            e.accept(INHIBITOR.get());
            e.accept(SANDWICH.get()); e.accept(CHIPS.get());
        }
    }

    public DollUniverse(IEventBus bus,net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT,VoiceConfig.SPEC);
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent e)->e.enqueueWork(Mischief::register));
        PARTICLES.register(bus);
        SOUNDS.register(bus);
        BLOCKS.register(bus);BES.register(bus);MENUS.register(bus);
        SERIALIZERS.register(bus);
        ITEMS.register(bus);
        bus.addListener(DollUniverse::creative);
        TYPES.register(bus);
        bus.addListener(DollUniverse::attributes);
        bus.addListener(WildFamily::placements);
    }
    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(BABY_TENSURA.get(),Mob.createMobAttributes().add(Attributes.MAX_HEALTH,12).add(Attributes.MOVEMENT_SPEED,.23).build());
        event.put(TENSURA.get(), Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED,.18).build());
        event.put(MAMA.get(), Mob.createMobAttributes().add(Attributes.ATTACK_DAMAGE,1).add(Attributes.MAX_HEALTH,20)
            .add(Attributes.MOVEMENT_SPEED,.23).build());
        event.put(BABY.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH,20)
            .add(Attributes.MOVEMENT_SPEED,.28).build());
    }
}
