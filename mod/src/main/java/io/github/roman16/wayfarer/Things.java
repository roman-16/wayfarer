package io.github.roman16.wayfarer;

import com.mojang.serialization.MapCodec;
import io.github.roman16.wayfarer.burned.FryingPanBlock;
import io.github.roman16.wayfarer.burned.GreatBell;
import io.github.roman16.wayfarer.burned.Luring;
import io.github.roman16.wayfarer.castle.CrownBlock;
import io.github.roman16.wayfarer.castle.CrownItem;
import io.github.roman16.wayfarer.castle.Duelist;
import io.github.roman16.wayfarer.castle.LordsCrownItem;
import io.github.roman16.wayfarer.coast.Bertha;
import io.github.roman16.wayfarer.coast.HerRodItem;
import io.github.roman16.wayfarer.coast.NetBlock;
import io.github.roman16.wayfarer.coast.Tide;
import io.github.roman16.wayfarer.desert.DrumBlock;
import io.github.roman16.wayfarer.desert.Inside;
import io.github.roman16.wayfarer.desert.Rocks;
import io.github.roman16.wayfarer.desert.SandWorm;
import io.github.roman16.wayfarer.desert.Wound;
import io.github.roman16.wayfarer.dragon.FlownDragon;
import io.github.roman16.wayfarer.dragon.NearDragon;
import io.github.roman16.wayfarer.dragon.PassingDragon;
import io.github.roman16.wayfarer.dragon.Scorch;
import io.github.roman16.wayfarer.end.LastDragon;
import io.github.roman16.wayfarer.end.Reflection;
import io.github.roman16.wayfarer.gift.CallBellItem;
import io.github.roman16.wayfarer.jungle.Price;
import io.github.roman16.wayfarer.jungle.Rope;
import io.github.roman16.wayfarer.jungle.RopeItem;
import io.github.roman16.wayfarer.jungle.RopeRingBlock;
import io.github.roman16.wayfarer.mountain.Librarian;
import io.github.roman16.wayfarer.mountain.TelescopeBlock;
import io.github.roman16.wayfarer.mountain.WindFlagBlock;
import io.github.roman16.wayfarer.people.Knight;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Rider;
import io.github.roman16.wayfarer.region.ShardBlock;
import io.github.roman16.wayfarer.region.ShardItem;
import io.github.roman16.wayfarer.snow.NoteBlock;
import io.github.roman16.wayfarer.snow.Thaw;
import io.github.roman16.wayfarer.town.ColdLanternBlock;
import io.github.roman16.wayfarer.town.ColdTorchBlock;
import io.github.roman16.wayfarer.town.ColdWallTorchBlock;
import io.github.roman16.wayfarer.town.DiggersLampBlock;
import io.github.roman16.wayfarer.town.FathersPickaxeItem;
import io.github.roman16.wayfarer.town.LittleHorseBlock;
import io.github.roman16.wayfarer.town.NothingBlock;
import io.github.roman16.wayfarer.town.TableSettingBlock;
import io.github.roman16.wayfarer.town.Town;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.CountingListItem;
import io.github.roman16.wayfarer.trip.DragonScaleItem;
import io.github.roman16.wayfarer.trip.EggBlock;
import io.github.roman16.wayfarer.trip.HalfStoneBlock;
import io.github.roman16.wayfarer.trip.LongswordItem;
import io.github.roman16.wayfarer.trip.OldEggBlock;
import io.github.roman16.wayfarer.trip.RuneStoneBlock;
import io.github.roman16.wayfarer.trip.Shards;
import io.github.roman16.wayfarer.trip.SmallStoneBlock;
import io.github.roman16.wayfarer.trip.TautRopeBlock;
import io.github.roman16.wayfarer.walk.BoarKing;
import io.github.roman16.wayfarer.walk.DragonMaskItem;
import io.github.roman16.wayfarer.walk.DrownedKing;
import io.github.roman16.wayfarer.walk.GiantsHammerItem;
import io.github.roman16.wayfarer.walk.HarpoonItem;
import io.github.roman16.wayfarer.walk.HerBowItem;
import io.github.roman16.wayfarer.walk.Hook;
import io.github.roman16.wayfarer.walk.KnifeTipItem;
import io.github.roman16.wayfarer.walk.LostHorse;
import io.github.roman16.wayfarer.walk.MusicBoxItem;
import io.github.roman16.wayfarer.walk.OldLanceItem;
import io.github.roman16.wayfarer.walk.OldWolf;
import io.github.roman16.wayfarer.walk.Raven;
import io.github.roman16.wayfarer.walk.RemedyItem;
import io.github.roman16.wayfarer.walk.RemedyRecipe;
import io.github.roman16.wayfarer.walk.RidersCoatItem;
import io.github.roman16.wayfarer.walk.ScratchedStoneBlock;
import io.github.roman16.wayfarer.walk.SealItem;
import io.github.roman16.wayfarer.walk.ShellBowlItem;
import io.github.roman16.wayfarer.walk.ShortBladeItem;
import io.github.roman16.wayfarer.walk.Sister;
import io.github.roman16.wayfarer.walk.StillShieldItem;
import io.github.roman16.wayfarer.walk.StoneGiant;
import io.github.roman16.wayfarer.walk.TreeArcher;
import io.github.roman16.wayfarer.walk.WendsCloakItem;
import io.github.roman16.wayfarer.walk.WolfFangItem;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.DeferredSoundType;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Things {
    private static final int RUNE_LIGHT = 4;
    private static final float EGG_STRENGTH = 3;
    private static final float LAMP_STRENGTH = 0.5f;
    private static final int COAT_DEFENCE = 4;
    private static final int COAT_ENCHANTMENT = 9;
    private static final int CLOAK_DEFENCE = 3;
    private static final int FAR_CHUNKS = 32;
    private static final float FIREWEED_SECONDS = 5;
    private static final int NEAR_CHUNKS = 10;
    private static final int VEIN_LIGHT = 12;
    private static final SoundType SILENT = new DeferredSoundType(0, 1, () -> SoundEvents.STONE_BREAK, () -> SoundEvents.STONE_STEP, () -> SoundEvents.STONE_PLACE, () -> SoundEvents.STONE_HIT, () -> SoundEvents.STONE_FALL);

    private static final DeferredRegister<ArmorMaterial> ARMOR = DeferredRegister.create(Registries.ARMOR_MATERIAL, Wayfarer.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Wayfarer.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Wayfarer.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Wayfarer.MODID);
    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS = DeferredRegister.create(Registries.CHUNK_GENERATOR, Wayfarer.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Wayfarer.MODID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Wayfarer.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wayfarer.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPES = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Wayfarer.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Wayfarer.MODID);

    public static final ResourceKey<DamageType> WORM_THROW = ResourceKey.create(Registries.DAMAGE_TYPE, Wayfarer.id("worm"));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Compasses.Bearing>> BEARING = COMPONENTS.registerComponentType("bearing",
            builder -> builder.persistent(Compasses.Bearing.CODEC).networkSynchronized(Compasses.Bearing.STREAM_CODEC));
    public static final DeferredBlock<DoorBlock> BLUE_DOOR = BLOCKS.registerBlock("blue_door", properties -> new DoorBlock(BlockSetType.SPRUCE, properties),
            BlockBehaviour.Properties.ofFullCopy(Blocks.SPRUCE_DOOR).mapColor(MapColor.COLOR_BLUE));
    public static final DeferredBlock<ColdLanternBlock> COLD_LANTERN = BLOCKS.registerBlock("cold_lantern", ColdLanternBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.LANTERN).lightLevel(state -> 0));
    public static final DeferredBlock<ColdTorchBlock> COLD_TORCH = BLOCKS.registerBlock("cold_torch", ColdTorchBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.TORCH).lightLevel(state -> 0));
    public static final DeferredBlock<ColdWallTorchBlock> COLD_WALL_TORCH = BLOCKS.registerBlock("cold_wall_torch", ColdWallTorchBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.WALL_TORCH).lightLevel(state -> 0));
    public static final DeferredBlock<DiggersLampBlock> DIGGERS_LAMP = BLOCKS.registerBlock("diggers_lamp", DiggersLampBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).forceSolidOn().strength(LAMP_STRENGTH).sound(SoundType.LANTERN).lightLevel(state -> state.getValue(DiggersLampBlock.LIGHT)).noOcclusion()
                    .pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> DIGGERS_LAMP_ITEM = ITEMS.registerSimpleBlockItem(DIGGERS_LAMP);
    public static final DeferredItem<DragonScaleItem> DRAGON_SCALE = ITEMS.registerItem("dragon_scale", DragonScaleItem::new);
    public static final DeferredItem<FathersPickaxeItem> FATHERS_PICKAXE = ITEMS.registerItem("fathers_pickaxe", FathersPickaxeItem::new);
    public static final DeferredBlock<LittleHorseBlock> LITTLE_HORSE = BLOCKS.registerBlock("little_horse", LittleHorseBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(LAMP_STRENGTH).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> LITTLE_HORSE_ITEM = ITEMS.registerSimpleBlockItem(LITTLE_HORSE, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<LongswordItem> LONGSWORD = ITEMS.registerItem("longsword", LongswordItem::new);
    public static final DeferredBlock<NothingBlock> NOTHING = BLOCKS.registerBlock("nothing", NothingBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1, Float.MAX_VALUE).noCollission().noLootTable().pushReaction(PushReaction.BLOCK)
                    .isValidSpawn((state, level, at, type) -> false).isViewBlocking((state, level, at) -> true));
    public static final DeferredBlock<ShardBlock> DESERT_SHARD = BLOCKS.registerBlock("desert_shard", properties -> new ShardBlock(properties, () -> Balance.get().beam().desertColour(), Wound::pull), shard());
    public static final DeferredItem<ShardItem> DESERT_SHARD_IN_HAND = ITEMS.registerItem("desert_shard", ShardItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredBlock<ShardBlock> COAST_SHARD = BLOCKS.registerBlock("coast_shard", properties -> new ShardBlock(properties, () -> Balance.get().beam().coastColour(), Tide::touch), shard());
    public static final DeferredItem<ShardItem> COAST_SHARD_IN_HAND = ITEMS.registerItem("coast_shard", ShardItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredBlock<ShardBlock> FOREST_SHARD = BLOCKS.registerBlock("forest_shard", properties -> new ShardBlock(properties, () -> Balance.get().beam().forestColour(), Shards::take), shard());
    public static final DeferredItem<ShardItem> FOREST_SHARD_IN_HAND = ITEMS.registerItem("forest_shard", ShardItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredBlock<SmallStoneBlock> SMALL_STONE = BLOCKS.registerBlock("small_stone", SmallStoneBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).instabreak().sound(SoundType.STONE).noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> SMALL_STONE_ITEM = ITEMS.registerSimpleBlockItem(SMALL_STONE);
    public static final DeferredBlock<TableSettingBlock> TABLE_SETTING = BLOCKS.registerBlock("table_setting", TableSettingBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instabreak().noCollission().noLootTable().sound(SoundType.WOOD).pushReaction(PushReaction.DESTROY));
    public static final DeferredHolder<EntityType<?>, EntityType<Knight>> KNIGHT = ENTITIES.register("knight",
            () -> EntityType.Builder.of(Knight::new, MobCategory.MISC).sized(0.7f, 2).eyeHeight(1.74f).clientTrackingRange(NEAR_CHUNKS).build("knight"));
    public static final DeferredHolder<EntityType<?>, EntityType<PassingDragon>> PASSING_DRAGON = ENTITIES.register("passing_dragon",
            () -> EntityType.Builder.of(PassingDragon::new, MobCategory.MISC).sized(12, 6).fireImmune().noSave().noSummon().clientTrackingRange(FAR_CHUNKS).updateInterval(1)
                    .build("passing_dragon"));
    public static final DeferredHolder<EntityType<?>, EntityType<Person>> PERSON = ENTITIES.register("person",
            () -> EntityType.Builder.of(Person::new, MobCategory.MISC).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(NEAR_CHUNKS).build("person"));
    public static final DeferredHolder<EntityType<?>, EntityType<Rider>> RIDER = ENTITIES.register("rider",
            () -> EntityType.Builder.of(Rider::new, MobCategory.MISC).sized(0.6f, 1.8f).eyeHeight(1.62f).ridingOffset(-0.6f).clientTrackingRange(NEAR_CHUNKS).build("rider"));
    public static final DeferredHolder<EntityType<?>, EntityType<Scorch>> SCORCH = ENTITIES.register("scorch",
            () -> EntityType.Builder.of(Scorch::new, MobCategory.MISC).sized(1, 1).fireImmune().noSave().noSummon().clientTrackingRange(NEAR_CHUNKS).build("scorch"));

    public static final DeferredBlock<ShardBlock> BURNED_TOWN_SHARD = BLOCKS.registerBlock("burned_town_shard", properties -> new ShardBlock(properties, () -> Balance.get().beam().burnedTownColour(), Luring::touch), shard());
    public static final DeferredItem<ShardItem> BURNED_TOWN_SHARD_IN_HAND = ITEMS.registerItem("burned_town_shard", ShardItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<CallBellItem> CALL_BELL = ITEMS.registerItem("call_bell", CallBellItem::new);
    public static final DeferredItem<CountingListItem> COUNTING_LIST = ITEMS.registerItem("counting_list", CountingListItem::new);
    public static final DeferredBlock<FlowerBlock> FIREWEED = BLOCKS.registerBlock("fireweed", properties -> new FlowerBlock(MobEffects.FIRE_RESISTANCE, FIREWEED_SECONDS, properties), BlockBehaviour.Properties.ofFullCopy(Blocks.ALLIUM));
    public static final DeferredItem<BlockItem> FIREWEED_ITEM = ITEMS.registerSimpleBlockItem(FIREWEED);
    public static final DeferredBlock<FryingPanBlock> FRYING_PAN = BLOCKS.registerBlock("frying_pan", FryingPanBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(LAMP_STRENGTH).sound(SoundType.LANTERN).noOcclusion().noCollission().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> FRYING_PAN_ITEM = ITEMS.registerSimpleBlockItem(FRYING_PAN);
    public static final DeferredHolder<EntityType<?>, EntityType<GreatBell>> GREAT_BELL = ENTITIES.register("great_bell",
            () -> EntityType.Builder.<GreatBell>of(GreatBell::new, MobCategory.MISC).sized(2.8f, 3).fireImmune().noSave().clientTrackingRange(NEAR_CHUNKS).build("great_bell"));
    public static final DeferredBlock<ScratchedStoneBlock> HEIGHT_MARK = BLOCKS.registerBlock("height_mark", ScratchedStoneBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.STONE));
    public static final DeferredItem<BlockItem> HEIGHT_MARK_ITEM = ITEMS.registerSimpleBlockItem(HEIGHT_MARK);
    public static final DeferredHolder<EntityType<?>, EntityType<FlownDragon>> FLOWN_DRAGON = ENTITIES.register("flown_dragon",
            () -> EntityType.Builder.<FlownDragon>of(FlownDragon::new, MobCategory.MISC).sized(5, 4).fireImmune().noSave().noSummon().clientTrackingRange(FAR_CHUNKS).updateInterval(1).build("flown_dragon"));
    public static final DeferredHolder<EntityType<?>, EntityType<LastDragon>> LAST_DRAGON = ENTITIES.register("last_dragon",
            () -> EntityType.Builder.of(LastDragon::new, MobCategory.MISC).sized(7, 4).eyeHeight(2.5f).fireImmune().noSave().noSummon().clientTrackingRange(FAR_CHUNKS).updateInterval(1).build("last_dragon"));
    public static final DeferredHolder<EntityType<?>, EntityType<Reflection>> REFLECTION = ENTITIES.register("reflection",
            () -> EntityType.Builder.of(Reflection::new, MobCategory.MISC).sized(0.6f, 1.8f).eyeHeight(1.62f).noSave().noSummon().clientTrackingRange(NEAR_CHUNKS).updateInterval(1).build("reflection"));
    public static final DeferredItem<StillShieldItem> STILL_SHIELD = ITEMS.registerItem("still_shield", StillShieldItem::new);
    public static final DeferredHolder<EntityType<?>, EntityType<NearDragon>> NEAR_DRAGON = ENTITIES.register("near_dragon",
            () -> EntityType.Builder.<NearDragon>of(NearDragon::new, MobCategory.MISC).sized(5, 4).fireImmune().noSave().noSummon().clientTrackingRange(FAR_CHUNKS).updateInterval(1).build("near_dragon"));
    public static final DeferredBlock<OldEggBlock> OLD_EGG = BLOCKS.registerBlock("old_egg", OldEggBlock::new, eggshell());
    public static final DeferredItem<BlockItem> OLD_EGG_ITEM = ITEMS.registerSimpleBlockItem(OLD_EGG);
    public static final DeferredBlock<EggBlock> OPEN_EGG = BLOCKS.registerBlock("open_egg", EggBlock::new, eggshell());
    public static final DeferredItem<BlockItem> OPEN_EGG_ITEM = ITEMS.registerSimpleBlockItem(OPEN_EGG);
    public static final DeferredItem<ShellBowlItem> SHELL_BOWL = ITEMS.registerItem("shell_bowl", ShellBowlItem::new);
    public static final DeferredItem<ShortBladeItem> SHORT_BLADE = ITEMS.registerItem("short_blade", ShortBladeItem::new);
    public static final DeferredHolder<EntityType<?>, EntityType<Duelist>> DUELIST = ENTITIES.register("duelist",
            () -> EntityType.Builder.of(Duelist::new, MobCategory.MISC).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(NEAR_CHUNKS).updateInterval(1).build("duelist"));
    public static final DeferredHolder<EntityType<?>, EntityType<Sister>> SISTER = ENTITIES.register("sister",
            () -> EntityType.Builder.of(Sister::new, MobCategory.MISC).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(NEAR_CHUNKS).updateInterval(1).build("sister"));
    public static final DeferredBlock<TautRopeBlock> TAUT_ROPE = BLOCKS.registerBlock("taut_rope", TautRopeBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(-1, Float.MAX_VALUE).noCollission().noOcclusion().noLootTable().sound(SoundType.WOOL).pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<LordsCrownItem> CASTLE_SHARD_IN_HAND = ITEMS.registerItem("castle_shard", LordsCrownItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredBlock<CrownBlock> TIN_CROWN = BLOCKS.registerBlock("tin_crown", CrownBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(LAMP_STRENGTH).sound(SoundType.LANTERN).noOcclusion().noCollission().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<CrownItem> TIN_CROWN_ITEM = ITEMS.registerItem("tin_crown", properties -> new CrownItem(TIN_CROWN.get(), properties.stacksTo(1)));
    public static final DeferredBlock<HalfStoneBlock> BEAM_GLASS = BLOCKS.registerBlock("beam_glass", HalfStoneBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.NONE).instabreak().sound(SoundType.GLASS).noCollission().noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> BEAM_GLASS_ITEM = ITEMS.registerItem("beam_glass", properties -> new BlockItem(BEAM_GLASS.get(), properties) {
        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.wayfarer.beam_glass.rain").withStyle(ChatFormatting.GRAY));
        }
    }, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<RemedyItem> REMEDY = ITEMS.registerItem("remedy", RemedyItem::new);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<RemedyRecipe>> REMEDY_RECIPE = RECIPES.register("remedy", () -> new SimpleCraftingRecipeSerializer<>(RemedyRecipe::new));
    public static final DeferredBlock<RuneStoneBlock> RUNE_STONE = BLOCKS.registerBlock("rune_stone", RuneStoneBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.STONE).lightLevel(state -> state.getValue(RuneStoneBlock.LIT) ? RUNE_LIGHT : 0));
    public static final DeferredItem<BlockItem> RUNE_STONE_ITEM = ITEMS.registerSimpleBlockItem(RUNE_STONE);
    public static final DeferredBlock<Block> WORN_STONE = BLOCKS.registerBlock("worn_stone", Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.STONE));
    public static final DeferredItem<BlockItem> WORN_STONE_ITEM = ITEMS.registerSimpleBlockItem(WORN_STONE);
    public static final DeferredItem<DragonMaskItem> DRAGON_MASK = ITEMS.registerItem("dragon_mask", DragonMaskItem::new);
    public static final DeferredBlock<DrumBlock> DRUM = BLOCKS.registerBlock("drum", DrumBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instabreak().sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> DRUM_ITEM = ITEMS.registerItem("drum", properties -> new BlockItem(DRUM.get(), properties) {
        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.wayfarer.drum.beats").withStyle(ChatFormatting.GRAY));
        }
    }, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredBlock<Block> FLESH = BLOCKS.registerSimpleBlock("flesh", flesh());
    public static final DeferredBlock<Block> FLESH_PALE = BLOCKS.registerSimpleBlock("flesh_pale", flesh());
    public static final DeferredBlock<Block> FLESH_VEINED = BLOCKS.registerSimpleBlock("flesh_veined", flesh().lightLevel(state -> VEIN_LIGHT));
    public static final DeferredBlock<NetBlock> NET = BLOCKS.registerBlock("net", NetBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instabreak().noCollission().noOcclusion().sound(SoundType.WOOL).ignitedByLava().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> NET_ITEM = ITEMS.registerSimpleBlockItem(NET);
    public static final DeferredHolder<EntityType<?>, EntityType<Bertha>> BERTHA = ENTITIES.register("bertha",
            () -> EntityType.Builder.of(Bertha::new, MobCategory.MISC).sized(1.1f, 0.7f).eyeHeight(0.4f).clientTrackingRange(NEAR_CHUNKS).build("bertha"));
    public static final DeferredItem<MobBucketItem> BERTHA_BUCKET = ITEMS.registerItem("bertha_bucket", properties -> new MobBucketItem(BERTHA.get(), Fluids.WATER, SoundEvents.BUCKET_EMPTY_FISH, properties),
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<HerRodItem> HER_ROD = ITEMS.registerItem("her_rod", HerRodItem::new);
    public static final DeferredHolder<EntityType<?>, EntityType<DrownedKing>> DROWNED_KING = ENTITIES.register("drowned_king",
            () -> EntityType.Builder.of(DrownedKing::new, MobCategory.MISC).sized(0.8f, 2.3f).eyeHeight(2.05f).clientTrackingRange(NEAR_CHUNKS).updateInterval(1).build("drowned_king"));
    public static final DeferredBlock<HalfStoneBlock> HALF_STONE = BLOCKS.registerBlock("half_stone", HalfStoneBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).instabreak().sound(SILENT).noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> HALF_STONE_ITEM = ITEMS.registerItem("half_stone", properties -> new BlockItem(HALF_STONE.get(), properties) {
        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.wayfarer.half_stone.silent").withStyle(ChatFormatting.GRAY));
        }
    }, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<HarpoonItem> HARPOON = ITEMS.registerItem("harpoon", HarpoonItem::new);
    public static final DeferredHolder<EntityType<?>, EntityType<Hook>> HOOK = ENTITIES.register("hook",
            () -> EntityType.Builder.<Hook>of(Hook::new, MobCategory.MISC).sized(0.4f, 0.4f).noSave().noSummon().clientTrackingRange(NEAR_CHUNKS).updateInterval(1).build("hook"));
    public static final DeferredHolder<EntityType<?>, EntityType<LostHorse>> LOST_HORSE = ENTITIES.register("lost_horse",
            () -> EntityType.Builder.of(LostHorse::new, MobCategory.MISC).sized(1.3965f, 1.6f).eyeHeight(1.52f).passengerAttachments(1.44375f).clientTrackingRange(NEAR_CHUNKS).build("lost_horse"));
    public static final DeferredItem<WolfFangItem> WOLF_FANG = ITEMS.registerItem("wolf_fang", WolfFangItem::new);
    public static final DeferredHolder<EntityType<?>, EntityType<OldWolf>> OLD_WOLF = ENTITIES.register("old_wolf",
            () -> EntityType.Builder.of(OldWolf::new, MobCategory.MISC).sized(1, 1.4f).eyeHeight(1.15f).clientTrackingRange(NEAR_CHUNKS).build("old_wolf"));
    public static final DeferredHolder<EntityType<?>, EntityType<Raven>> RAVEN = ENTITIES.register("raven",
            () -> EntityType.Builder.of(Raven::new, MobCategory.MISC).sized(0.5f, 0.6f).eyeHeight(0.5f).clientTrackingRange(NEAR_CHUNKS).build("raven"));
    public static final DeferredHolder<EntityType<?>, EntityType<SandWorm>> SAND_WORM = ENTITIES.register("sand_worm",
            () -> EntityType.Builder.of(SandWorm::new, MobCategory.MISC).sized(1, 1).fireImmune().noSave().noSummon().clientTrackingRange(FAR_CHUNKS).updateInterval(1).build("sand_worm"));
    public static final DeferredBlock<Block> FESTIVAL_DRUM = BLOCKS.registerSimpleBlock("festival_drum", BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(LAMP_STRENGTH).sound(SoundType.WOOD).noOcclusion().ignitedByLava());
    public static final DeferredItem<BlockItem> FESTIVAL_DRUM_ITEM = ITEMS.registerSimpleBlockItem(FESTIVAL_DRUM);
    public static final DeferredBlock<ShardBlock> JUNGLE_SHARD = BLOCKS.registerBlock("jungle_shard", properties -> new ShardBlock(properties, () -> Balance.get().beam().jungleColour(), Price::touch), shard());
    public static final DeferredItem<ShardItem> JUNGLE_SHARD_IN_HAND = ITEMS.registerItem("jungle_shard", ShardItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredBlock<CarpetBlock> PETALS = BLOCKS.registerBlock("petals", CarpetBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PINK).instabreak().noCollission().noLootTable().sound(SoundType.PINK_PETALS).pushReaction(PushReaction.DESTROY));
    public static final DeferredHolder<EntityType<?>, EntityType<Rope>> ROPE = ENTITIES.register("rope",
            () -> EntityType.Builder.<Rope>of(Rope::new, MobCategory.MISC).sized(0.2f, 0.2f).noSave().noSummon().clientTrackingRange(NEAR_CHUNKS).build("rope"));
    public static final DeferredItem<RopeItem> ROPE_IN_HAND = ITEMS.registerItem("rope", RopeItem::new);
    public static final DeferredBlock<RopeRingBlock> ROPE_RING = BLOCKS.registerBlock("rope_ring", RopeRingBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(LAMP_STRENGTH).noCollission().sound(SoundType.WOOD).noOcclusion().ignitedByLava());
    public static final DeferredItem<BlockItem> ROPE_RING_ITEM = ITEMS.registerSimpleBlockItem(ROPE_RING);
    public static final DeferredBlock<NetBlock> SNARE = BLOCKS.registerBlock("snare", NetBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instabreak().noCollission().noOcclusion().sound(SoundType.WOOL).ignitedByLava().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> SNARE_ITEM = ITEMS.registerSimpleBlockItem(SNARE);
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> RIDERS_CLOTH = ARMOR.register("rider", () -> new ArmorMaterial(Map.of(ArmorItem.Type.CHESTPLATE, COAT_DEFENCE), COAT_ENCHANTMENT, SoundEvents.ARMOR_EQUIP_LEATHER,
            () -> Ingredient.of(Items.LEATHER), List.of(new ArmorMaterial.Layer(Wayfarer.id("rider"))), 0, 0));
    public static final DeferredItem<RidersCoatItem> RIDERS_COAT = ITEMS.registerItem("riders_coat", RidersCoatItem::new);
    public static final DeferredItem<HerBowItem> HER_BOW = ITEMS.registerItem("her_bow", HerBowItem::new);
    public static final DeferredItem<MusicBoxItem> MUSIC_BOX = ITEMS.registerItem("music_box", MusicBoxItem::new);
    public static final DeferredHolder<EntityType<?>, EntityType<TreeArcher>> TREE_ARCHER = ENTITIES.register("tree_archer",
            () -> EntityType.Builder.of(TreeArcher::new, MobCategory.MISC).sized(0.6f, 1.8f).eyeHeight(1.62f).clientTrackingRange(NEAR_CHUNKS).updateInterval(1).build("tree_archer"));
    public static final DeferredItem<GiantsHammerItem> GIANTS_HAMMER = ITEMS.registerItem("giants_hammer", GiantsHammerItem::new);
    public static final DeferredItem<Item> HER_BOOK = ITEMS.registerItem("her_book", properties -> new Item(properties) {
        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.wayfarer.her_book.read").withStyle(ChatFormatting.GRAY));
        }
    }, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredBlock<ShardBlock> MOUNTAINS_SHARD = BLOCKS.registerBlock("mountains_shard", properties -> new ShardBlock(properties, () -> Balance.get().beam().mountainsColour(), Librarian::touch), shard());
    public static final DeferredItem<ShardItem> MOUNTAINS_SHARD_IN_HAND = ITEMS.registerItem("mountains_shard", ShardItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredBlock<ShardBlock> SNOW_SHARD = BLOCKS.registerBlock("snow_shard", properties -> new ShardBlock(properties, () -> Balance.get().beam().snowColour(), Thaw::touch), shard());
    public static final DeferredItem<ShardItem> SNOW_SHARD_IN_HAND = ITEMS.registerItem("snow_shard", ShardItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredBlock<NoteBlock> NOTE = BLOCKS.registerBlock("note", NoteBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.SAND).instabreak().noCollission().noLootTable().sound(SoundType.CHERRY_WOOD).pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<ScratchedStoneBlock> SCRATCHED_STONE = BLOCKS.registerBlock("scratched_stone", ScratchedStoneBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.STONE));
    public static final DeferredItem<BlockItem> SCRATCHED_STONE_ITEM = ITEMS.registerSimpleBlockItem(SCRATCHED_STONE);
    public static final DeferredItem<SealItem> SEAL = ITEMS.registerItem("seal", SealItem::new);
    public static final DeferredHolder<EntityType<?>, EntityType<StoneGiant>> STONE_GIANT = ENTITIES.register("stone_giant",
            () -> EntityType.Builder.of(StoneGiant::new, MobCategory.MISC).sized(3.4f, 8.6f).eyeHeight(7.4f).fireImmune().clientTrackingRange(NEAR_CHUNKS).updateInterval(1).build("stone_giant"));
    public static final DeferredHolder<EntityType<?>, EntityType<BoarKing>> BOAR_KING = ENTITIES.register("boar_king",
            () -> EntityType.Builder.of(BoarKing::new, MobCategory.MISC).sized(1.9f, 2.3f).eyeHeight(1.5f).clientTrackingRange(NEAR_CHUNKS).updateInterval(1).build("boar_king"));
    public static final DeferredItem<KnifeTipItem> KNIFE_TIP = ITEMS.registerItem("knife_tip", KnifeTipItem::new);
    public static final DeferredItem<OldLanceItem> OLD_LANCE = ITEMS.registerItem("old_lance", OldLanceItem::new);
    public static final DeferredBlock<TelescopeBlock> TELESCOPE = BLOCKS.registerBlock("telescope", TelescopeBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(LAMP_STRENGTH).sound(SoundType.COPPER).noOcclusion());
    public static final DeferredItem<BlockItem> TELESCOPE_ITEM = ITEMS.registerSimpleBlockItem(TELESCOPE);
    public static final DeferredItem<WendsCloakItem> WENDS_CLOAK = ITEMS.registerItem("wends_cloak", WendsCloakItem::new);
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> WENDS_CLOTH = ARMOR.register("wend", () -> new ArmorMaterial(Map.of(ArmorItem.Type.CHESTPLATE, CLOAK_DEFENCE), COAT_ENCHANTMENT, SoundEvents.ARMOR_EQUIP_LEATHER,
            () -> Ingredient.of(Items.LEATHER), List.of(new ArmorMaterial.Layer(Wayfarer.id("wend"))), 0, 0));
    public static final DeferredBlock<WindFlagBlock> WIND_FLAG = BLOCKS.registerBlock("wind_flag", WindFlagBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(LAMP_STRENGTH).noCollission().noOcclusion().sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WindFlagBlock.Cloth>> WIND_FLAG_CLOTH = BLOCK_ENTITIES.register("wind_flag", () -> new BlockEntityType<>(WindFlagBlock.Cloth::new, Set.of(WIND_FLAG.get()), null));
    public static final DeferredItem<BlockItem> WIND_FLAG_ITEM = ITEMS.registerSimpleBlockItem(WIND_FLAG);
    public static final DeferredHolder<SoundEvent, SoundEvent> BOAR_CHARGES = sound("boar_charges");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOAR_FALLS = sound("boar_falls");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOAR_GALLOPS = sound("boar_gallops");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOAR_GRUNTS = sound("boar_grunts");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOAR_HITS = sound("boar_hits");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOAR_HURTS = sound("boar_hurts");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOAR_SHRUGS = sound("boar_shrugs");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOAR_SNORTS = sound("boar_snorts");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOAR_TUGS = sound("boar_tugs");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOW_CREAKS = sound("bow_creaks");
    public static final DeferredHolder<SoundEvent, SoundEvent> CLAPS = sound("claps");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROWD_CHEERS = sound("crowd_cheers");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROWD_LAUGHS = sound("crowd_laughs");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROWD_SINGS = sound("crowd_sings");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROWD_WHISTLES = sound("crowd_whistles");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRUM_BEATS = sound("drum_beats");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_FALLS = sound("giant_falls");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_HITS = sound("giant_hits");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_HURTS = sound("giant_hurts");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_LIFTS = sound("giant_lifts");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_SCRATCHED = sound("giant_scratched");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_STEPS = sound("giant_steps");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_WAKES = sound("giant_wakes");
    public static final DeferredHolder<SoundEvent, SoundEvent> HEADS_WAKE = sound("heads_wake");
    public static final DeferredHolder<SoundEvent, SoundEvent> HEAD_BLOWS = sound("head_blows");
    public static final DeferredHolder<SoundEvent, SoundEvent> HEAD_SPITS = sound("head_spits");
    public static final DeferredHolder<SoundEvent, SoundEvent> KING_FALLS = sound("king_falls");
    public static final DeferredHolder<SoundEvent, SoundEvent> KING_RISES = sound("king_rises");
    public static final DeferredHolder<SoundEvent, SoundEvent> MASK_ROARS = sound("mask_roars");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_BOX_PLAYS = sound("music_box_plays");
    public static final DeferredHolder<SoundEvent, SoundEvent> RAVEN_CAWS = sound("raven_caws");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_CREAKS = sound("sea_creaks");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_FALLS = sound("sea_falls");
    public static final DeferredHolder<SoundEvent, SoundEvent> SINGERS_HIGH = sound("singers_high");
    public static final DeferredHolder<SoundEvent, SoundEvent> SINGERS_LOW = sound("singers_low");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLAB_CRACKS = sound("slab_cracks");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLAB_FALLS = sound("slab_falls");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIDES = sound("slides");
    public static final DeferredHolder<SoundEvent, SoundEvent> WIND_BLOWS = sound("wind_blows");
    public static final DeferredHolder<SoundEvent, SoundEvent> WIND_RISES = sound("wind_rises");
    public static final DeferredHolder<SoundEvent, SoundEvent> WOLF_GROWLS = sound("wolf_growls");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORM_BREATHES_IN = sound("worm_breathes_in");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORM_BREATHES_OUT = sound("worm_breathes_out");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORM_BURSTS = sound("worm_bursts");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORM_COUGHS = sound("worm_coughs");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORM_CRIES = sound("worm_cries");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORM_FLINCHES = sound("worm_flinches");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORM_HEART = sound("worm_heart");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORM_RUMBLES = sound("worm_rumbles");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORM_SLEEPS = sound("worm_sleeps");
    public static final DeferredHolder<SoundEvent, SoundEvent> WORM_SWALLOWS = sound("worm_swallows");

    static {
        FEATURES.register("desert_rocks", Rocks::new);
        GENERATORS.register("worm", () -> Inside.CODEC);
    }

    private Things() {}

    private static BlockBehaviour.Properties flesh() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.CRIMSON_NYLIUM).strength(-1, Float.MAX_VALUE).noLootTable().sound(SoundType.SLIME_BLOCK).pushReaction(PushReaction.BLOCK)
                .isValidSpawn((state, level, at, type) -> false);
    }

    private static BlockBehaviour.Properties eggshell() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(EGG_STRENGTH).noLootTable().noOcclusion().sound(SoundType.BASALT).pushReaction(PushReaction.BLOCK);
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, SoundEvent::createVariableRangeEvent);
    }

    private static BlockBehaviour.Properties shard() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.DIAMOND).strength(-1, Float.MAX_VALUE).lightLevel(state -> Balance.get().town().shardLight()).noOcclusion().noLootTable()
                .pushReaction(PushReaction.BLOCK).sound(SoundType.AMETHYST);
    }

    static void register(IEventBus bus) {
        ARMOR.register(bus);
        BLOCKS.register(bus);
        BLOCK_ENTITIES.register(bus);
        COMPONENTS.register(bus);
        ENTITIES.register(bus);
        FEATURES.register(bus);
        GENERATORS.register(bus);
        ITEMS.register(bus);
        RECIPES.register(bus);
        SOUNDS.register(bus);
        Town.register(bus);
        bus.addListener(Things::attributes);
        bus.addListener(Things::tabs);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(BERTHA.get(), Bertha.attributes().build());
        event.put(BOAR_KING.get(), BoarKing.attributes().build());
        event.put(DROWNED_KING.get(), DrownedKing.attributes().build());
        event.put(DUELIST.get(), Duelist.attributes().build());
        event.put(KNIGHT.get(), Knight.attributes().build());
        event.put(LOST_HORSE.get(), Horse.createBaseHorseAttributes().build());
        event.put(LAST_DRAGON.get(), LastDragon.attributes().build());
        event.put(OLD_WOLF.get(), OldWolf.attributes().build());
        event.put(PERSON.get(), Person.attributes().build());
        event.put(RAVEN.get(), Raven.attributes().build());
        event.put(REFLECTION.get(), Reflection.attributes().build());
        event.put(RIDER.get(), Rider.attributes().build());
        event.put(SISTER.get(), Sister.attributes().build());
        event.put(STONE_GIANT.get(), StoneGiant.attributes().build());
        event.put(TREE_ARCHER.get(), TreeArcher.attributes().build());
    }

    private static void tabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(LONGSWORD);
            event.accept(DRAGON_SCALE);
            event.accept(STILL_SHIELD);
            event.accept(WOLF_FANG);
            event.accept(HARPOON);
            event.accept(HALF_STONE_ITEM);
            event.accept(HER_BOW);
            event.accept(GIANTS_HAMMER);
            event.accept(OLD_LANCE);
            event.accept(KNIFE_TIP);
            event.accept(SHORT_BLADE);
            event.accept(RIDERS_COAT);
            event.accept(WENDS_CLOAK);
        } else if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(DIGGERS_LAMP_ITEM);
            event.accept(FESTIVAL_DRUM_ITEM);
            event.accept(FRYING_PAN_ITEM);
            event.accept(NET_ITEM);
            event.accept(ROPE_RING_ITEM);
            event.accept(SNARE_ITEM);
            event.accept(TELESCOPE_ITEM);
            event.accept(TIN_CROWN_ITEM);
            event.accept(WIND_FLAG_ITEM);
        } else if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(SMALL_STONE_ITEM);
            event.accept(SCRATCHED_STONE_ITEM);
            event.accept(HEIGHT_MARK_ITEM);
            event.accept(FIREWEED_ITEM);
            event.accept(OLD_EGG_ITEM);
            event.accept(RUNE_STONE_ITEM);
            event.accept(WORN_STONE_ITEM);
            event.accept(OPEN_EGG_ITEM);
        } else if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(FATHERS_PICKAXE);
            event.accept(DRAGON_MASK);
            event.accept(DRUM_ITEM);
            event.accept(BERTHA_BUCKET);
            event.accept(BEAM_GLASS_ITEM);
            event.accept(HER_ROD);
            event.accept(HER_BOOK);
            event.accept(MUSIC_BOX);
            event.accept(SEAL);
            event.accept(CALL_BELL);
            event.accept(COUNTING_LIST);
            event.accept(REMEDY);
            event.accept(SHELL_BOWL);
            event.accept(ROPE_IN_HAND);
        }
    }
}
