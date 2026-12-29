package io.github.roman16.wayfarer;

import io.github.roman16.wayfarer.dragon.PassingDragon;
import io.github.roman16.wayfarer.dragon.Scorch;
import io.github.roman16.wayfarer.people.Knight;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Rider;
import io.github.roman16.wayfarer.town.ColdLanternBlock;
import io.github.roman16.wayfarer.town.ColdTorchBlock;
import io.github.roman16.wayfarer.town.ColdWallTorchBlock;
import io.github.roman16.wayfarer.town.DiggersLampBlock;
import io.github.roman16.wayfarer.town.FathersPickaxeItem;
import io.github.roman16.wayfarer.town.LittleHorseBlock;
import io.github.roman16.wayfarer.town.NothingBlock;
import io.github.roman16.wayfarer.town.ShardItem;
import io.github.roman16.wayfarer.town.TableSettingBlock;
import io.github.roman16.wayfarer.town.Town;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.DragonScaleItem;
import io.github.roman16.wayfarer.trip.LongswordItem;
import io.github.roman16.wayfarer.trip.ShardBlock;
import io.github.roman16.wayfarer.trip.SmallStoneBlock;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Things {
    private static final float LAMP_STRENGTH = 0.5f;
    private static final int FAR_CHUNKS = 32;
    private static final int NEAR_CHUNKS = 10;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Wayfarer.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Wayfarer.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Wayfarer.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Wayfarer.MODID);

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
    public static final DeferredBlock<ShardBlock> SHARD = BLOCKS.registerBlock("shard", ShardBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.EMERALD)
            .strength(-1, Float.MAX_VALUE).lightLevel(state -> Balance.get().town().shardLight()).noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK).sound(SoundType.AMETHYST));
    public static final DeferredItem<ShardItem> SHARD_IN_HAND = ITEMS.registerItem("shard", ShardItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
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

    private Things() {}

    static void register(IEventBus bus) {
        BLOCKS.register(bus);
        COMPONENTS.register(bus);
        ENTITIES.register(bus);
        ITEMS.register(bus);
        Town.register(bus);
        bus.addListener(Things::attributes);
        bus.addListener(Things::tabs);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(KNIGHT.get(), Knight.attributes().build());
        event.put(PERSON.get(), Person.attributes().build());
        event.put(RIDER.get(), Rider.attributes().build());
    }

    private static void tabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(LONGSWORD);
            event.accept(DRAGON_SCALE);
        } else if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(DIGGERS_LAMP_ITEM);
        } else if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(SMALL_STONE_ITEM);
        } else if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(FATHERS_PICKAXE);
        }
    }
}
