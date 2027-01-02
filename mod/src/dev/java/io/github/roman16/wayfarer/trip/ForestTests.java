package io.github.roman16.wayfarer.trip;

import static io.github.roman16.wayfarer.trip.Stage.AFTERNOON;
import static io.github.roman16.wayfarer.trip.Stage.NIGHT;
import static io.github.roman16.wayfarer.trip.Stage.count;
import static io.github.roman16.wayfarer.trip.Stage.free;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;
import static io.github.roman16.wayfarer.trip.Stage.stands;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Pretend;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.town.DiggersLampBlock;
import io.github.roman16.wayfarer.town.Drafts;
import io.github.roman16.wayfarer.town.Escape;
import io.github.roman16.wayfarer.town.Flames;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.town.Lamps;
import io.github.roman16.wayfarer.town.Town;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class ForestTests {
    private static final int EVENING = 12100;
    private static final int ENTRANCE = 56;
    private static final int ENTRANCE_ASIDE = 16;
    private static final int ENTRANCE_HALF = 40;
    private static final int LONG = 9000;
    private static final double RUN_BLOCKS_A_SECOND = 4.6;
    private static final int SHORT = 1200;
    private static final int TOWN_ABOVE = 70;
    private static final int TOWN_COVER = 28;

    private ForestTests() {}

    private static Town.Site town(Stage stage, Direction gate) {
        Town.Site site = new Town.Site(stage.middle.above(TOWN_ABOVE), gate);
        BlockPos entrance = site.middle().relative(gate, ENTRANCE).above(TOWN_COVER);
        stage.load(site.middle().relative(gate, ENTRANCE / 2));
        for (BlockPos at : BlockPos.betweenClosed(entrance.offset(-ENTRANCE_HALF, -TOWN_COVER - 2, -ENTRANCE_HALF), entrance.offset(ENTRANCE_HALF, 0, ENTRANCE_HALF))) {
            stage.level.setBlock(at, (at.getY() == entrance.getY() ? Blocks.GRASS_BLOCK : Blocks.STONE).defaultBlockState(), Works.FLAGS);
        }
        Drafts.town(stage.level, site);
        stage.forest.settle(site);
        Mine.raise(stage.level, site, entrance.relative(gate.getClockWise(), ENTRANCE_ASIDE));
        Drafts.tidy(stage.level);
        return site;
    }

    private static Map<BlockPos, Integer> reach(ServerLevel level, BlockPos from, BlockPos to) {
        Map<BlockPos, Integer> known = new HashMap<>(Map.of(from, 0));
        Deque<BlockPos> open = new ArrayDeque<>(List.of(from));
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            if (at.closerThan(to, 2.5)) {
                return known;
            }
            for (Direction way : Direction.Plane.HORIZONTAL) {
                for (int up = 1; up >= -1; up--) {
                    BlockPos next = at.relative(way).above(up);
                    boolean headroom = up <= 0 || free(level, at.above(2));
                    boolean drop = up >= 0 || free(level, at.relative(way).above());
                    if (headroom && drop && stands(level, next) && !level.getBlockState(next).is(Things.NOTHING.get()) && known.putIfAbsent(next, known.get(at) + 1) == null) {
                        open.add(next);
                    }
                }
            }
        }
        return Map.of();
    }

    private static void go(Stage stage, ServerPlayer player, BlockPos to) {
        player.teleportTo(stage.level, to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 0, 0);
    }

    private static List<ItemEntity> lying(Stage stage, Item item) {
        return stage.near(ItemEntity.class).stream().filter(entity -> entity.getItem().is(item)).toList();
    }

    private static boolean nothing(Stage stage, BlockPos at) {
        return stage.level.getBlockState(at).is(Things.NOTHING.get());
    }

    private static int light(Stage stage, BlockPos at) {
        BlockState state = stage.level.getBlockState(at);
        return state.is(Things.DIGGERS_LAMP.get()) ? state.getValue(DiggersLampBlock.LIGHT) : -1;
    }

    private static ServerPlayer takes(Stage stage, Town.Site site, String name) {
        ServerPlayer player = stage.player(name, Vec3.atBottomCenterOf(site.shard().offset(2, 0, 0)), 0);
        Shards.take(stage.level, site.shard(), player);
        return player;
    }

    private static Stage evening(GameTestHelper helper) {
        Stage stage = new Stage(helper, EVENING);
        stage.trip.evening(Trip.Evening.TALKING);
        stage.level.setBlockAndUpdate(stage.trip.begin(), Blocks.CAMPFIRE.defaultBlockState());
        Works.spawn(stage.level, Things.PERSON.get(), stage.at(0, 2), 0, person -> {
            person.who(Person.Who.WAYFARER);
            person.posture(Person.Posture.DYING);
        });
        return stage;
    }

    @GameTest(template = "empty", batch = "evening", timeoutTicks = LONG)
    public static void theManDiesInTheMiddleOfHisSentenceAndIsBuried(GameTestHelper helper) {
        Stage stage = evening(helper);
        ServerPlayer one = stage.player("Ansel", stage.at(-4, 0), 0);
        ServerPlayer two = stage.player("Berta", stage.at(-4, 2), 0);
        stage.when(() -> offered(one).size() == 2, () -> Talks.answer(two, 1));
        stage.until(() -> {
            helper.assertTrue(offered(one).contains("stranger.wayfarer.ask.night"), "the stranger asks nothing yet, the evening is " + stage.trip.evening());
            List<String> lines = heard(one);
            for (String line : List.of("wayfarer.wayfarer.smoke", "wayfarer.wayfarer.last", "wayfarer.wayfarer.stones", "wayfarer.wayfarer.lights", "stranger.wayfarer.saw", "stranger.wayfarer.dig", "stranger.wayfarer.light", "stranger.wayfarer.bridge")) {
                helper.assertTrue(lines.contains(line), line + " was not said");
                helper.assertTrue(lines.indexOf(line) == lines.lastIndexOf(line), line + " was said twice");
            }
            helper.assertTrue(lines.indexOf("wayfarer.wayfarer.lights") < lines.indexOf("stranger.wayfarer.saw"), "the stranger came before he died");
            helper.assertTrue(stage.person(Person.Who.WAYFARER) == null, "the dead man still sits there");
            helper.assertTrue(BlockPos.betweenClosedStream(stage.middle.offset(-6, 0, -6), stage.middle.offset(6, 2, 6)).anyMatch(at -> stage.level.getBlockState(at).is(Blocks.MOSSY_COBBLESTONE_SLAB)), "there is no grave");
        });
    }

    @GameTest(template = "empty", batch = "evening_away", timeoutTicks = SHORT)
    public static void whoWalksOffFindsTheGraveInTheMorning(GameTestHelper helper) {
        Stage stage = evening(helper);
        stage.player("Ansel", stage.at(100, 0), 0);
        stage.after(40, () -> stage.level.setDayTime(24000));
        stage.until(() -> {
            helper.assertTrue(stage.trip.evening() == Trip.Evening.BURIED, "the evening is " + stage.trip.evening());
            helper.assertTrue(stage.person(Person.Who.WAYFARER) == null && stage.person(Person.Who.STRANGER) == null, "somebody still sits at the fire");
        });
    }

    @GameTest(template = "empty", batch = "evening_nobody", timeoutTicks = SHORT)
    public static void theManWaitsUntilSomebodyComes(GameTestHelper helper) {
        Stage stage = evening(helper);
        stage.level.setDayTime(NIGHT);
        stage.after(200, () -> {
            helper.assertTrue(stage.trip.evening() == Trip.Evening.TALKING, "he died before anybody came: " + stage.trip.evening());
            Pretend.player(stage.level.getServer(), stage.named("Ansel"));
            helper.assertTrue(stage.level.getDayTime() < NIGHT, "the evening does not begin with the first player");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "evening_kind", timeoutTicks = SHORT)
    public static void breadDoesNotSaveTheManAndBlowsDoNotKillHim(GameTestHelper helper) {
        Stage stage = evening(helper);
        ServerPlayer player = stage.player("Ansel", stage.at(-3, 0), 0);
        Person man = stage.person(Person.Who.WAYFARER);
        man.hurt(stage.level.damageSources().playerAttack(player), 100);
        helper.assertTrue(man.isAlive() && man.getHealth() == man.getMaxHealth(), "a blow hurt the dying man");
        stage.when(() -> offered(player).size() == 2, () -> Talks.answer(player, 0));
        stage.when(() -> heard(player).contains("wayfarer.wayfarer.stones") && !Talks.about(man), () -> {
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 3));
            player.interactOn(man, InteractionHand.MAIN_HAND);
        });
        stage.until(() -> {
            helper.assertTrue(heard(player).contains("wayfarer.wayfarer.keep"), "he says nothing to the bread");
            helper.assertTrue(count(player, Items.BREAD) == 3, "he took the bread");
        });
    }

    @GameTest(template = "empty", batch = "town", timeoutTicks = LONG)
    public static void theTownLeadsDownToTheShardAndUpAgain(GameTestHelper helper) {
        for (Direction gate : Direction.Plane.HORIZONTAL) {
            Stage stage = new Stage(helper, AFTERNOON);
            Town.Site site = town(stage, gate);
            BlockPos hall = site.shard().offset(3, -2, 0);
            BlockPos door = stage.forest.home().orElseThrow().at(0, 1, 7);
            helper.assertTrue(stage.level.getBlockState(site.shard()).is(Things.FOREST_SHARD.get()), "no shard stands at " + site.shard());
            Map<BlockPos, Integer> up = reach(stage.level, hall, door);
            helper.assertFalse(up.isEmpty(), "nobody can walk from the shard to the hut, gate " + gate);
            helper.assertFalse(reach(stage.level, door, hall).isEmpty(), "nobody can walk from the hut to the shard, gate " + gate);
            int waited = 0;
            for (int floor = Town.FLOORS; floor >= 1; floor--) {
                waited += Balance.get().town().floorSeconds().get(Town.FLOORS - floor);
                int over = site.middle().getY() - Town.PITCH * (floor - 2);
                int steps = up.entrySet().stream().filter(entry -> entry.getKey().getY() > over).mapToInt(Map.Entry::getValue).min().orElse(Integer.MAX_VALUE);
                helper.assertTrue(steps < waited * RUN_BLOCKS_A_SECOND, "nobody who runs gets off floor " + floor + " in time: " + steps + " blocks in " + waited + " s");
            }
            for (BoundingBox box : stage.forest.way().orElseThrow().boxes()) {
                for (BlockPos at : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                    BlockState state = stage.level.getBlockState(at);
                    helper.assertTrue(!(state.getBlock() instanceof LanternBlock) || state.canSurvive(stage.level, at), "a lamp hangs from nothing at " + at.subtract(site.middle()).toShortString() + ", gate " + gate);
                    helper.assertFalse(state.is(Flames.BLOCKS) && state.getLightEmission(stage.level, at) > 0, "a flame burns in the town at " + at.subtract(site.middle()).toShortString());
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "flames", timeoutTicks = SHORT)
    public static void everyFlameGoesOutInTheTownAndNowhereElse(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        Town.Site site = town(stage, Direction.NORTH);
        ServerPlayer player = stage.player("Ansel", Vec3.atBottomCenterOf(site.at(0, 1, -20)), 0);
        BlockPos down = site.at(0, 1, -22);
        BlockPos camp = site.at(0, 1, -24);
        BlockPos outside = stage.middle.above();
        place(stage, player, down, Blocks.TORCH.defaultBlockState());
        place(stage, player, camp, Blocks.CAMPFIRE.defaultBlockState());
        helper.assertFalse(stage.trip.fire(player.getUUID()).filter(camp::equals).isPresent(), "a campfire in the town is a place to wake at");
        place(stage, player, outside, Blocks.TORCH.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH));
        PlayerInteractEvent.RightClickBlock strike = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, camp, new BlockHitResult(Vec3.atCenterOf(camp), Direction.UP, camp, false));
        stage.after(40, () -> {
            helper.assertTrue(stage.level.getBlockState(down).is(Things.COLD_TORCH.get()), "a torch burns in the town: " + stage.level.getBlockState(down));
            helper.assertFalse(CampfireBlock.isLitCampfire(stage.level.getBlockState(camp)), "a campfire burns in the town");
            helper.assertTrue(stage.level.getBlockState(outside).is(Blocks.TORCH), "a torch went out where it should burn");
            helper.assertTrue(Flames.cold(player), "the torch burns in the player's hand");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
            Flames.kindle(strike);
            helper.assertTrue(strike.isCanceled(), "a cold fire can be lit in the town");
            helper.assertTrue(Block.getDrops(stage.level.getBlockState(down), stage.level, down, null).stream().anyMatch(stack -> stack.is(Items.TORCH)), "a cold torch cannot be taken along again");
            helper.succeed();
        });
    }

    private static void place(Stage stage, ServerPlayer player, BlockPos at, BlockState state) {
        stage.level.setBlockAndUpdate(at, state);
        NeoForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(BlockSnapshot.create(stage.level.dimension(), stage.level, at), Blocks.STONE.defaultBlockState(), player));
    }

    @GameTest(template = "empty", batch = "lamps", timeoutTicks = SHORT)
    public static void aLampShinesBrighterNearTheShardAndCanBeCarried(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        Town.Site site = new Town.Site(stage.middle.above(TOWN_ABOVE), Direction.NORTH);
        stage.forest.settle(site);
        int near = Town.glow(site, site.shard().offset(4, 0, 0));
        int floors = Town.glow(site, site.at(14, 1, 0));
        int far = Town.glow(site, site.shard().offset(300, 0, 0));
        helper.assertTrue(near > floors && floors > far && far > 0, "a lamp shines " + near + " at the shard, " + floors + " on the first floor and " + far + " in the forest");
        helper.assertTrue(Town.glow(site, site.shard().offset(Balance.get().town().regionBlocks() + 1, 0, 0)) == 0, "a lamp burns outside the forest");
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        player.getInventory().clearContent();
        BlockPos hook = stage.middle.offset(2, 1, 0);
        stage.level.setBlockAndUpdate(hook, Things.DIGGERS_LAMP.get().defaultBlockState());
        stage.level.getBlockState(hook).useWithoutItem(stage.level, player, new BlockHitResult(Vec3.atCenterOf(hook), Direction.UP, hook, false));
        helper.assertTrue(player.getMainHandItem().is(Things.DIGGERS_LAMP_ITEM.get()) && stage.level.isEmptyBlock(hook), "the lamp did not come off its hook into the hand");
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(stage.middle), Direction.UP, stage.middle.offset(2, 0, 0), false)));
        helper.assertTrue(light(stage, hook) == Town.hung(site, hook), "a lamp hung up again shines " + light(stage, hook));
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "escape", timeoutTicks = LONG)
    public static void oneFloorAfterAnotherDisappearsUpToTheEntrance(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        Town.Site site = town(stage, Direction.NORTH);
        BlockPos head = stage.forest.head().orElseThrow();
        BlockPos upstairs = site.at(8, 6, -15);
        BlockPos forest = stage.middle.offset(0, 1, 60);
        stage.level.setBlockAndUpdate(forest, Things.DIGGERS_LAMP.get().defaultBlockState().setValue(DiggersLampBlock.LIGHT, 9));
        helper.assertTrue(light(stage, upstairs) > 0, "no lamp burns on the first floor");
        ServerPlayer player = takes(stage, site, "Ansel");
        ServerPlayer friend = stage.player("Berta", stage.at(0, 0), 0);
        helper.assertTrue(player.getMainHandItem().is(Things.FOREST_SHARD_IN_HAND.get()), "the shard is not in the hand");
        Shards.take(stage.level, site.shard(), friend);
        helper.assertTrue(count(friend, Things.FOREST_SHARD_IN_HAND.get()) == 0, "the shard was given twice");
        stage.after(100, () -> {
            helper.assertTrue(light(stage, upstairs) == 0 && light(stage, forest) == 0, "a lamp still burns: " + light(stage, upstairs) + " in the town, " + light(stage, forest) + " in the forest");
            helper.assertFalse(nothing(stage, site.at(0, -60, 0)), "the lowest floor is gone at once");
            go(stage, player, site.at(0, 1, -30));
        });
        stage.when(() -> nothing(stage, site.at(0, -49, 0)), () -> helper.assertFalse(nothing(stage, site.at(0, -36, 0)), "two floors went at once"));
        stage.when(() -> nothing(stage, site.at(0, -36, 0)), () -> {
            helper.assertFalse(nothing(stage, site.at(0, -24, 14)), "two floors went at once");
            go(stage, player, head.above(1).relative(stage.forest.home().orElseThrow().facing(), 12));
        });
        stage.until(() -> {
            helper.assertTrue(nothing(stage, head.below().relative(Direction.NORTH, 2)), "the black has not come up to the entrance");
            helper.assertFalse(nothing(stage, head.relative(Direction.NORTH, 4)), "the entrance is gone too");
            helper.assertTrue(stage.forest.gift(), "nobody got the forest's gift");
            helper.assertTrue(heard(friend).contains("voice.wayfarer.gasp"), "the friend does not hear the voice");
            helper.assertTrue(player.isAlive(), "who ran was caught");
        });
    }

    @GameTest(template = "empty", batch = "escape_still", timeoutTicks = LONG)
    public static void everythingStandsStillWhileNobodyIsDownThere(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        Town.Site site = town(stage, Direction.NORTH);
        ServerPlayer player = takes(stage, site, "Ansel");
        go(stage, player, site.at(0, 1, -30));
        stage.when(() -> nothing(stage, site.at(0, -60, 0)), () -> {
            player.getInventory().clearContent();
            go(stage, player, stage.middle.above());
            stage.after(20, () -> {
                BlockPos highest = highest(stage, site);
                stage.after(1000, () -> {
                    helper.assertTrue(highest(stage, site).equals(highest), "the black rose while nobody was there");
                    go(stage, player, site.at(0, 1, -30));
                    stage.until(() -> helper.assertTrue(nothing(stage, site.at(0, -37, 0)), "the black does not go on when somebody comes back"));
                });
            });
        });
    }

    private static BlockPos highest(Stage stage, Town.Site site) {
        BlockPos at = site.at(33, Town.PITCH, 33);
        while (at.getY() > site.box().minY() && !nothing(stage, at)) {
            at = at.below();
        }
        return at;
    }

    @GameTest(template = "empty", batch = "escape_caught", timeoutTicks = LONG)
    public static void whoIsCaughtWakesAtTheFireAndEverythingLiesAtTheEdge(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        Town.Site site = town(stage, Direction.NORTH);
        ServerPlayer player = takes(stage, site, "Ansel");
        player.getInventory().clearContent();
        player.getInventory().add(new ItemStack(Things.FOREST_SHARD_IN_HAND.get()));
        player.getInventory().add(new ItemStack(Items.DIAMOND, 5));
        List.of(DyeColor.values()).forEach(color -> player.getInventory().add(new ItemStack(DyeItem.byColor(color))));
        BlockPos pit = player.blockPosition().below();
        for (BlockPos rim : BlockPos.betweenClosed(pit.offset(-2, 0, -2), pit.offset(2, 0, 2))) {
            stage.level.setBlockAndUpdate(rim, (rim.equals(pit) ? Blocks.AIR : Blocks.STONE).defaultBlockState());
        }
        BlockPos opened = site.at(6, -62, 4);
        BlockPos unopened = site.at(6, -62, -4);
        stage.level.setBlockAndUpdate(opened, Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity) stage.level.getBlockEntity(opened)).setItem(3, new ItemStack(Items.EMERALD, 7));
        stage.level.setBlockAndUpdate(site.at(-6, -62, 4), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("sophisticatedbackpacks:backpack")).defaultBlockState());
        Zombie thief = Works.spawn(stage.level, EntityType.ZOMBIE, Vec3.atBottomCenterOf(site.at(5, -59, 0)), 0, zombie -> {
            zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            zombie.setGuaranteedDrop(EquipmentSlot.MAINHAND);
            zombie.setNoAi(true);
        });
        stage.level.setBlockAndUpdate(unopened, Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity) stage.level.getBlockEntity(unopened)).setLootTable(BuiltInLootTables.END_CITY_TREASURE, 1);
        Drafts.rest(20);
        stage.when(() -> !player.isAlive(), () -> stage.players.remove(player));
        stage.until(() -> {
            helper.assertFalse(player.isAlive(), "the black did not catch who stood still");
            helper.assertTrue(thief.isRemoved(), "a zombie stands in the black");
            for (Item item : List.of(Things.FOREST_SHARD_IN_HAND.get(), Items.CHEST, Items.DIAMOND, Items.EMERALD, Items.TOTEM_OF_UNDYING, BuiltInRegistries.ITEM.get(ResourceLocation.parse("sophisticatedbackpacks:backpack")))) {
                List<ItemEntity> lie = lying(stage, item);
                helper.assertTrue(lie.size() == 1, lie.size() + " heaps of " + item + " lie at the edge");
            }
            for (ItemEntity lies : stage.near(ItemEntity.class)) {
                helper.assertTrue(lies.getY() > site.at(0, -49, 0).getY() && !nothing(stage, lies.blockPosition()), lies.getItem() + " lies in the black at " + lies.position());
            }
            helper.assertTrue(lying(stage, Items.ELYTRA).isEmpty() && lying(stage, Items.CHEST).getFirst().getItem().getCount() == 1, "an unopened chest gave up what it held: " + stage.near(ItemEntity.class).stream().map(item -> item.getItem().toString()).toList());
            helper.assertTrue(stage.forest.shardLies(), "the black does not wait for who comes for the shard");
        });
    }

    @GameTest(template = "empty", batch = "escape_later", timeoutTicks = LONG)
    public static void whoComesBackIntoTheBlackIsCaughtToo(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        BlockPos hole = stage.middle.offset(5, 0, 0);
        for (BlockPos at : BlockPos.betweenClosed(hole.offset(-2, 0, -2), hole.offset(2, 3, 2))) {
            stage.level.setBlockAndUpdate(at, Things.NOTHING.get().defaultBlockState());
        }
        player.setGameMode(GameType.CREATIVE);
        go(stage, player, hole.above());
        stage.after(20, () -> {
            helper.assertTrue(player.isAlive(), "the black took somebody in creative mode");
            player.setGameMode(GameType.SURVIVAL);
            stage.until(() -> helper.assertFalse(player.isAlive(), "whoever stands in the black stays alive"));
        });
    }

    @GameTest(template = "empty", batch = "lifeless", timeoutTicks = SHORT)
    public static void nothingLivesBelowTheThirdFloor(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        Town.Site site = new Town.Site(stage.middle.above(TOWN_ABOVE), Direction.NORTH);
        stage.forest.settle(site);
        for (int floor = 1; floor <= Town.FLOORS; floor++) {
            Zombie zombie = EntityType.ZOMBIE.create(stage.level);
            Vec3 at = Vec3.atBottomCenterOf(site.at(8, 1 - Town.PITCH * (floor - 1), 0));
            FinalizeSpawnEvent spawn = new FinalizeSpawnEvent(zombie, stage.level, at.x, at.y, at.z, stage.level.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.NATURAL, null, null);
            zombie.setPos(at);
            NeoForge.EVENT_BUS.post(spawn);
            helper.assertTrue(spawn.isSpawnCancelled() == floor > 3, "on floor " + floor + " a zombie " + (spawn.isSpawnCancelled() ? "cannot" : "can") + " come");
        }
        helper.succeed();
    }

    private static Stage hut(GameTestHelper helper, int time) {
        Stage stage = new Stage(helper, time);
        stage.forest.settle(new Town.Site(stage.middle.below(30).north(60), Direction.SOUTH));
        Forest.Home home = new Forest.Home(stage.middle, Direction.NORTH);
        stage.forest.raiseHead(stage.middle.offset(0, 0, 40), home);
        stage.level.setBlockAndUpdate(home.lamp().relative(home.facing().getClockWise()), Blocks.OAK_LOG.defaultBlockState());
        stage.level.setBlockAndUpdate(home.lamp(), Things.DIGGERS_LAMP.get().defaultBlockState());
        Works.spawn(stage.level, Things.PERSON.get(), Vec3.atBottomCenterOf(home.at(-2, 1, 4)), 0, person -> {
            person.who(Person.Who.OLD_WOMAN);
            person.posture(Person.Posture.SITTING);
        });
        return stage;
    }

    private static ServerPlayer visitor(Stage stage) {
        Vec3 before = Vec3.atBottomCenterOf(stage.forest.home().orElseThrow().at(-2, 1, 8));
        return stage.player("Ansel", before, 0);
    }

    @GameTest(template = "empty", batch = "her_lamp", timeoutTicks = SHORT)
    public static void sheLightsHerLampInTheEvening(GameTestHelper helper) {
        Stage stage = hut(helper, AFTERNOON);
        BlockPos lamp = stage.forest.home().orElseThrow().lamp();
        stage.level.setBlockAndUpdate(lamp, stage.level.getBlockState(lamp).setValue(DiggersLampBlock.LIGHT, 9));
        stage.after(60, () -> {
            helper.assertTrue(light(stage, lamp) == 0, "her lamp burns by day");
            stage.level.setDayTime(NIGHT);
            stage.until(() -> helper.assertTrue(light(stage, lamp) > 0, "her lamp does not burn at night"));
        });
    }

    @GameTest(template = "empty", batch = "her_anger", timeoutTicks = SHORT)
    public static void sheCannotBeHurtAndIsSilentUntilTheNextDay(GameTestHelper helper) {
        Stage stage = hut(helper, AFTERNOON);
        ServerPlayer player = visitor(stage);
        Person woman = stage.person(Person.Who.OLD_WOMAN);
        woman.hurt(stage.level.damageSources().playerAttack(player), 100);
        helper.assertTrue(woman.isAlive() && woman.getHealth() == woman.getMaxHealth(), "she was hurt");
        stage.when(() -> heard(player).contains("old_woman.wayfarer.struck"), () -> stage.after(200, () -> {
            helper.assertFalse(heard(player).contains("old_woman.wayfarer.torch"), "she speaks to who struck her");
            stage.level.setDayTime(24100);
            stage.until(() -> helper.assertTrue(heard(player).contains("old_woman.wayfarer.torch"), "she never speaks again"));
        }));
    }

    @GameTest(template = "empty", batch = "her_light", timeoutTicks = LONG)
    public static void whoLeavesTheShardLeavesTheLampsBurning(GameTestHelper helper) {
        Stage stage = hut(helper, AFTERNOON);
        ServerPlayer player = visitor(stage);
        stage.when(() -> offered(player).size() == 2, () -> {
            helper.assertFalse(offered(player).contains("old_woman.wayfarer.ask.keep"), "the shard can be left before anyone has seen it");
            Talks.answer(player, 1);
        });
        stage.when(() -> heard(player).contains("old_woman.wayfarer.horse"), () -> stage.after(100, () -> {
            stage.forest.seeShard();
            player.interactOn(stage.person(Person.Who.OLD_WOMAN), InteractionHand.MAIN_HAND);
        }));
        stage.when(() -> offered(player).contains("old_woman.wayfarer.ask.keep"), () -> Talks.answer(player, offered(player).indexOf("old_woman.wayfarer.ask.keep")));
        stage.until(() -> {
            helper.assertTrue(stage.forest.shard() == Region.Shard.LEFT, "the shard is " + stage.forest.shard());
            helper.assertTrue(heard(player).contains("voice.wayfarer.left"), "the voice does not mind");
            helper.assertTrue(Beams.open(stage.level.getServer()).isEmpty(), "the beam of a shard that was left stands the next night");
            helper.assertTrue(Lamps.evening(stage.level) || !stage.forest.gift(), "a shard that was left gives something");
        });
    }

    @GameTest(template = "empty", batch = "left_at_night", timeoutTicks = SHORT)
    public static void theBeamStaysForTheNightInWhichTheShardWasLeft(GameTestHelper helper) {
        Stage stage = hut(helper, NIGHT);
        Shards.leave(stage.level.getServer(), stage.forest);
        helper.assertTrue(Beams.open(stage.level.getServer()).size() == 1, "the beam goes out in the same night");
        stage.level.setDayTime(NIGHT + 24000);
        helper.assertTrue(Beams.open(stage.level.getServer()).isEmpty(), "the beam stands the next night");
        BlockPos shard = stage.middle.offset(8, 1, 0);
        ServerPlayer player = visitor(stage);
        Shards.take(stage.level, shard, player);
        helper.assertTrue(stage.forest.shard() == Region.Shard.TAKEN && count(player, Things.FOREST_SHARD_IN_HAND.get()) == 1, "a shard that was left cannot be taken later");
        helper.succeed();
    }

    private static ServerPlayer comesUp(Stage stage) {
        ServerPlayer player = visitor(stage);
        stage.level.setDayTime(AFTERNOON);
        stage.trip.say("old_woman");
        stage.trip.say(Company.FIRST);
        stage.trip.say(Company.gift(stage.forest));
        stage.forest.take();
        stage.forest.give();
        return player;
    }

    @GameTest(template = "empty", batch = "truth", timeoutTicks = LONG)
    public static void afterTheTruthAnOrdinaryTorchBurnsFromTheNextEvening(GameTestHelper helper) {
        Stage stage = hut(helper, AFTERNOON);
        ServerPlayer player = comesUp(stage);
        BlockPos lamp = stage.forest.home().orElseThrow().lamp();
        stage.when(() -> offered(player).contains("old_woman.wayfarer.ask.truth"), () -> Talks.answer(player, 0));
        stage.when(() -> stage.forest.told() == Forest.Told.TRUTH, () -> stage.after(60, () -> {
            helper.assertFalse(stage.level.getBlockState(lamp).is(Blocks.WALL_TORCH), "the torch burns by day");
            stage.level.setDayTime(NIGHT);
            stage.when(() -> stage.level.getBlockState(lamp).is(Blocks.WALL_TORCH), () -> {
                stage.level.setDayTime(24000 + AFTERNOON);
                stage.until(() -> helper.assertFalse(stage.level.getBlockState(lamp).is(Blocks.WALL_TORCH), "the torch burns on by day"));
            });
        }));
    }

    @GameTest(template = "empty", batch = "lie", timeoutTicks = LONG)
    public static void afterTheLieSheLaysTheTableAndWaits(GameTestHelper helper) {
        Stage stage = hut(helper, AFTERNOON);
        ServerPlayer player = comesUp(stage);
        Forest.Home home = stage.forest.home().orElseThrow();
        for (int a = -1; a <= 1; a++) {
            stage.level.setBlockAndUpdate(home.at(a, 1, -1), Blocks.OAK_PLANKS.defaultBlockState());
        }
        stage.when(() -> offered(player).contains("old_woman.wayfarer.ask.lie"), () -> Talks.answer(player, 1));
        stage.until(() -> {
            helper.assertTrue(stage.level.getBlockState(home.at(1, 2, -1)).is(Things.TABLE_SETTING.get()), "the table is not laid");
            helper.assertTrue(stage.person(Person.Who.OLD_WOMAN).blockPosition().closerThan(home.at(0, 1, 0), 2), "she does not sit at the table");
        });
    }

    @GameTest(template = "empty", batch = "her_moment", timeoutTicks = LONG)
    public static void theVoiceLeavesHerAMinuteAfterHerAnswer(GameTestHelper helper) {
        Stage stage = hut(helper, AFTERNOON);
        ServerPlayer player = comesUp(stage);
        stage.level.setBlockAndUpdate(player.blockPosition().relative(Direction.EAST), Blocks.CAMPFIRE.defaultBlockState());
        stage.when(() -> offered(player).contains("old_woman.wayfarer.ask.lie"), () -> Talks.answer(player, 1));
        stage.when(() -> stage.forest.told() == Forest.Told.LIE, () -> stage.after(400, () -> {
            helper.assertFalse(heard(player).contains("voice.wayfarer.fire"), "the voice talks into her moment");
            stage.level.setDayTime(stage.forest.toldAt() + 1200);
            stage.until(() -> helper.assertTrue(heard(player).contains("voice.wayfarer.fire"), "the voice never speaks at her fire"));
        }));
    }

    @GameTest(template = "empty", batch = "horse", timeoutTicks = LONG)
    public static void theLittleHorseIsThankedForOnce(GameTestHelper helper) {
        Stage stage = hut(helper, AFTERNOON);
        ServerPlayer player = comesUp(stage);
        player.getInventory().add(new ItemStack(Things.LITTLE_HORSE_ITEM.get()));
        stage.when(() -> heard(player).contains("old_woman.wayfarer.moles"), () -> stage.after(100, () -> {
            helper.assertTrue(count(player, Things.FATHERS_PICKAXE.get()) == 1 && count(player, Things.LITTLE_HORSE_ITEM.get()) == 0, "she did not take the horse and give the pickaxe");
            helper.assertTrue(stage.level.getBlockState(Mine.sill(stage.forest.home().orElseThrow())).is(Things.LITTLE_HORSE.get()), "the horse does not stand in her window");
            player.getInventory().add(new ItemStack(Things.LITTLE_HORSE_ITEM.get()));
            stage.after(400, () -> {
                helper.assertTrue(count(player, Things.FATHERS_PICKAXE.get()) == 1, "a second horse was thanked for");
                helper.succeed();
            });
        }));
    }

    @GameTest(template = "empty", batch = "horse_struck", timeoutTicks = LONG)
    public static void aBlowBeforeTheThanksCostsNothing(GameTestHelper helper) {
        Stage stage = hut(helper, AFTERNOON);
        ServerPlayer player = comesUp(stage);
        player.getInventory().add(new ItemStack(Things.LITTLE_HORSE_ITEM.get()));
        stage.when(() -> heard(player).contains("old_woman.wayfarer.ear"), () -> {
            stage.person(Person.Who.OLD_WOMAN).hurt(stage.level.damageSources().playerAttack(player), 1);
            stage.after(200, () -> {
                helper.assertTrue(count(player, Things.LITTLE_HORSE_ITEM.get()) == 1, "the horse is gone without thanks");
                stage.level.setDayTime(24100);
                stage.until(() -> helper.assertTrue(count(player, Things.FATHERS_PICKAXE.get()) == 1, "she does not thank the next day"));
            });
        });
    }

    @GameTest(template = "empty", batch = "later", timeoutTicks = LONG)
    public static void whoTakesALeftShardLaterGetsTheGiftAndHearsOfIt(GameTestHelper helper) {
        Stage stage = hut(helper, AFTERNOON);
        ServerPlayer player = visitor(stage);
        stage.trip.say("old_woman");
        Shards.leave(stage.level.getServer(), stage.forest);
        stage.when(() -> stage.trip.said(Company.FIRST), () -> {
            player.getInventory().clearContent();
            ItemStack backpack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("sophisticatedbackpacks:backpack")));
            player.getInventory().add(new ItemStack(Things.FOREST_SHARD_IN_HAND.get()));
            helper.assertFalse(Things.FOREST_SHARD_IN_HAND.get().in(backpack), "an empty backpack counts as the shard");
            stage.forest.take();
        });
        stage.until(() -> {
            helper.assertTrue(stage.forest.gift() && heard(player).contains("gift.wayfarer.forest"), "nobody is told of the gift");
            helper.assertFalse(heard(player).contains("voice.wayfarer.gasp"), "the voice greets twice");
            helper.assertTrue(offered(player).contains("old_woman.wayfarer.ask.truth"), "she does not ask");
        });
    }

    @GameTest(template = "empty", batch = "old_question", timeoutTicks = LONG)
    public static void herOldQuestionEndsWhenAFriendTakesTheShard(GameTestHelper helper) {
        Stage stage = hut(helper, AFTERNOON);
        ServerPlayer player = visitor(stage);
        ServerPlayer friend = stage.player("Berta", stage.at(60, 0), 0);
        stage.when(() -> offered(player).size() == 2, () -> {
            Shards.take(stage.level, stage.middle.offset(60, 1, 2), friend);
            helper.assertTrue(offered(player).isEmpty(), "the shard is taken and she still offers " + offered(player));
        });
        stage.until(() -> helper.assertTrue(offered(player).contains("old_woman.wayfarer.ask.truth"), "she does not ask what became of them"));
    }

    @GameTest(template = "empty", batch = "her_lamp_taken", timeoutTicks = SHORT)
    public static void sheHangsUpAnotherLampWhenHersWasTaken(GameTestHelper helper) {
        Stage stage = hut(helper, NIGHT);
        BlockPos lamp = stage.forest.home().orElseThrow().lamp();
        stage.level.removeBlock(lamp, false);
        stage.until(() -> helper.assertTrue(light(stage, lamp) > 0, "her lamp stays gone"));
    }

    @GameTest(template = "empty", batch = "two_talks", timeoutTicks = LONG)
    public static void aQuestionStandsWhenAnotherTalkEnds(GameTestHelper helper) {
        Stage stage = hut(helper, AFTERNOON);
        ServerPlayer player = visitor(stage);
        stage.when(() -> offered(player).size() == 2, () -> Talks.start(Talk.everywhere(Voice.WAYFARER, stage.level.getServer()).say(Voice.WAYFARER, "voice.wayfarer.one")));
        stage.when(() -> heard(player).contains("voice.wayfarer.one"), () -> stage.after(200, () -> {
            helper.assertTrue(offered(player).size() == 2, "her question is gone from the screen: " + offered(player));
            Talks.answer(player, 0);
            stage.until(() -> helper.assertTrue(heard(player).contains("old_woman.wayfarer.everyone"), "her question cannot be answered any more"));
        }));
    }

    @GameTest(template = "empty", batch = "company", timeoutTicks = LONG)
    public static void theVoiceAnswersAtTheFireAndCanBeToldToBeQuiet(GameTestHelper helper) {
        Stage stage = new Stage(helper, NIGHT);
        BlockPos fire = stage.middle.above();
        BlockPos other = stage.middle.offset(60, 1, 0);
        stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        stage.level.setBlockAndUpdate(other, Blocks.CAMPFIRE.defaultBlockState());
        ServerPlayer player = stage.player("Ansel", stage.at(2, 0), 0);
        stage.after(200, () -> {
            helper.assertTrue(heard(player).isEmpty(), "the voice speaks before the first shard");
            stage.forest.take();
            stage.trip.say(Company.FIRST);
        });
        stage.when(() -> offered(player).size() == 3, () -> Talks.answer(player, 2));
        stage.when(() -> stage.trip.quiet(fire, stage.level.getGameTime()), () -> stage.after(300, () -> {
            helper.assertTrue(offered(player).isEmpty(), "the voice goes on at the same fire");
            go(stage, player, other.offset(2, 0, 0));
            stage.when(() -> offered(player).size() == 3, () -> Talks.answer(player, 1));
            stage.when(() -> offered(player).equals(List.of("voice.wayfarer.ask.dead", "voice.wayfarer.ask.quiet")), () -> Talks.answer(player, 0));
            stage.when(() -> offered(player).contains("voice.wayfarer.ask.why"), () -> Talks.answer(player, 1));
            stage.until(() -> {
                helper.assertTrue(heard(player).contains("voice.wayfarer.before") && heard(player).contains("voice.wayfarer.eyes"), "the voice did not answer");
                helper.assertTrue(heard(player).stream().filter("voice.wayfarer.fire"::equals).count() == 1, "the voice greets the fire more than once");
            });
        }));
    }

    @GameTest(template = "empty", batch = "pickaxe", timeoutTicks = SHORT)
    public static void herFathersPickaxeDigsTwoBlocksAtOnce(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.FATHERS_PICKAXE.get()));
        for (BlockPos at : BlockPos.betweenClosed(stage.middle.offset(1, 1, -2), stage.middle.offset(1, 3, 2))) {
            stage.level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
        }
        BlockPos low = stage.middle.offset(1, 1, 0);
        player.gameMode.destroyBlock(low);
        helper.assertTrue(stage.level.isEmptyBlock(low) && stage.level.isEmptyBlock(low.above()) && !stage.level.isEmptyBlock(low.above(2)), "digging at the feet does not make a way to walk through");
        player.gameMode.destroyBlock(low.north().above());
        helper.assertTrue(stage.level.isEmptyBlock(low.north()) && stage.level.isEmptyBlock(low.north().above()), "digging at the head does not make a way to walk through");
        player.setShiftKeyDown(true);
        player.gameMode.destroyBlock(low.south());
        helper.assertTrue(stage.level.isEmptyBlock(low.south()) && !stage.level.isEmptyBlock(low.south().above()), "sneaking does not dig one block alone");
        player.setShiftKeyDown(false);
        stage.level.setBlockAndUpdate(low.south(2).above(), Blocks.OBSIDIAN.defaultBlockState());
        player.gameMode.destroyBlock(low.south(2));
        helper.assertFalse(stage.level.isEmptyBlock(low.south(2).above()), "stone brings obsidian down with it");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "forest_saving")
    public static void theForestSurvivesSaving(GameTestHelper helper) {
        Stage stage = hut(helper, AFTERNOON);
        stage.forest.bringHorse();
        stage.forest.cross(77);
        stage.forest.give();
        stage.forest.leave(4);
        stage.forest.seeShard();
        stage.forest.take();
        stage.forest.tell(Forest.Told.LIE, 9);
        Escape.begin(stage.level);
        CompoundTag saved = stage.forest.save(new CompoundTag(), stage.level.registryAccess());
        CompoundTag again = Drafts.load(saved, stage.level.registryAccess()).save(new CompoundTag(), stage.level.registryAccess());
        helper.assertTrue(saved.equals(again), "saved " + saved + " and read back " + again);
        helper.succeed();
    }
}
