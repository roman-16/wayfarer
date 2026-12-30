package io.github.roman16.wayfarer.desert;

import static io.github.roman16.wayfarer.trip.Stage.AFTERNOON;
import static io.github.roman16.wayfarer.trip.Stage.count;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.region.DesertClimate;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Stage;
import io.github.roman16.wayfarer.trip.Works;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class DesertTests {
    private static final int FIELD = 24;
    private static final int LONG = 6000;
    private static final int SHORT = 1200;
    private static final double STRIDE = 0.2;

    private DesertTests() {}

    private static Stage sands(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        for (BlockPos at : BlockPos.betweenClosed(stage.middle.offset(-FIELD, -2, -FIELD), stage.middle.offset(FIELD, 0, FIELD))) {
            stage.level.setBlock(at, Blocks.RED_SAND.defaultBlockState(), Works.FLAGS);
        }
        stage.desert.settle(stage.middle);
        stage.desert.loseGoat();
        stage.desert.camp(stage.middle.offset(300, 1, 0));
        return stage;
    }

    private static void step(ServerPlayer player, boolean running) {
        player.setSprinting(running);
        player.serverLevel().gameEvent(GameEvent.STEP, player.position(), GameEvent.Context.of(player, player.getBlockStateOn()));
    }

    private static void away(Stage stage, int blocks) {
        stage.desert.moveTo(stage.middle.getX() + blocks, stage.middle.getZ());
    }

    @GameTest(template = "empty", batch = "worm_throws", timeoutTicks = SHORT)
    public static void theWormThrowsWhoRunsAndTheFallCostsNothingMore(GameTestHelper helper) {
        Stage stage = sands(helper);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        AtomicInteger ticks = new AtomicInteger();
        stage.each(() -> {
            if (ticks.incrementAndGet() > 60 && player.getHealth() == player.getMaxHealth()) {
                double angle = ticks.get() * 0.1;
                player.setPos(stage.at(Math.cos(angle) * 2, Math.sin(angle) * 2));
                step(player, true);
            }
        });
        stage.when(() -> player.getHealth() < player.getMaxHealth(), () -> {
            helper.assertTrue(player.getHealth() == player.getMaxHealth() / 2, "after " + player.getLastDamageSource() + " " + player.getHealth() + " health are left, not half");
            player.causeFallDamage(20, 1, player.damageSources().fall());
            helper.assertTrue(player.getHealth() == player.getMaxHealth() / 2, "the fall after the throw hurts");
            helper.assertFalse(player.level().dimension() == Inside.LEVEL, "who runs is swallowed");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "worm_swallows", timeoutTicks = SHORT)
    public static void theWormSwallowsWhoeverStandsStillTogether(GameTestHelper helper) {
        Stage stage = sands(helper);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        ServerPlayer friend = stage.player("Berta", stage.at(1, 1), 0);
        ServerPlayer far = stage.player("Cilli", stage.at(20, 0), 0);
        stage.after(60, () -> step(player, true));
        stage.until(() -> {
            helper.assertTrue(player.level().dimension() == Inside.LEVEL && friend.level().dimension() == Inside.LEVEL, "who stood still together is not inside");
            helper.assertTrue(player.getHealth() == player.getMaxHealth(), "being swallowed hurts");
            helper.assertFalse(far.level().dimension() == Inside.LEVEL, "who stood 20 blocks off is swallowed too");
        });
    }

    @GameTest(template = "empty", batch = "worm_hears", timeoutTicks = LONG)
    public static void theWormHearsRunningFarWalkingNearAndNeitherSneakingNorRock(GameTestHelper helper) {
        Stage stage = sands(helper);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        BlockPos rock = stage.middle.offset(10, 0, 0);
        stage.level.setBlockAndUpdate(rock, Blocks.TERRACOTTA.defaultBlockState());
        stage.after(60, () -> {
            away(stage, 100);
            step(player, false);
            helper.assertTrue(Worm.does() == Worm.Does.WANDERS, "it hears walking from 100 blocks");
            away(stage, 16);
            player.setShiftKeyDown(true);
            step(player, false);
            helper.assertTrue(Worm.does() == Worm.Does.WANDERS, "it hears sneaking");
            player.setShiftKeyDown(false);
            player.setPos(Vec3.atBottomCenterOf(rock.above()));
            player.setOnGround(true);
            step(player, true);
            helper.assertTrue(Worm.does() == Worm.Does.WANDERS, "it hears running on rock");
            player.setPos(stage.at(0, 0));
            player.setOnGround(true);
            step(player, false);
            helper.assertTrue(Worm.does() == Worm.Does.COMES, "it does not hear walking from 16 blocks");
            Worm.stopped(null);
            stage.after(60, () -> {
                away(stage, 150);
                step(player, true);
                helper.assertTrue(Worm.does() == Worm.Does.COMES, "it does not hear running from 150 blocks");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "worm_drum", timeoutTicks = LONG)
    public static void theDrumDrawsTheWormFromARunnerAndIsNotLost(GameTestHelper helper) {
        Stage stage = sands(helper);
        ServerPlayer player = stage.player("Ansel", stage.at(-16, 0), 0);
        BlockPos drum = stage.middle.offset(12, 1, 0);
        away(stage, -80);
        stage.after(60, () -> {
            stage.level.setBlockAndUpdate(drum, Things.DRUM.get().defaultBlockState().setValue(DrumBlock.BEAT, 0));
            stage.after(20, () -> step(player, true));
        });
        stage.when(() -> Worm.does() == Worm.Does.BURSTS, () -> {
            helper.assertTrue(Math.hypot(stage.desert.x() - drum.getX(), stage.desert.z() - drum.getZ()) < 4, "it bursts out at " + stage.desert.x() + ", not at the drum");
            stage.after(100, () -> {
                helper.assertTrue(stage.near(ItemEntity.class).stream().anyMatch(item -> item.getItem().is(Things.DRUM.get().asItem())), "the drum is gone");
                helper.assertTrue(player.getHealth() == player.getMaxHealth(), "the runner was thrown although the drum beat");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "worm_built", timeoutTicks = SHORT)
    public static void theWormBreaksNothingThatWasBuilt(GameTestHelper helper) {
        Stage stage = sands(helper);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        BlockPos plank = stage.middle.offset(2, 0, 0);
        stage.level.setBlockAndUpdate(plank, Blocks.OAK_PLANKS.defaultBlockState());
        stage.level.setBlockAndUpdate(plank.above(), Blocks.CHEST.defaultBlockState());
        stage.after(60, () -> step(player, true));
        stage.when(() -> player.level().dimension() == Inside.LEVEL, () -> {
            helper.assertTrue(stage.level.getBlockState(plank).is(Blocks.OAK_PLANKS) && stage.level.getBlockState(plank.above()).is(Blocks.CHEST), "the floor or the chest is gone");
            helper.assertFalse(stage.level.getBlockState(stage.middle).is(Blocks.RED_SAND), "there is no crater at all");
            helper.succeed();
        });
    }

    private static ServerPlayer inside(Stage stage, BlockPos at) {
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        ServerLevel inside = Belly.level(stage.level.getServer()).orElseThrow();
        inside.getChunk(at);
        player.changeDimension(new DimensionTransition(inside, Vec3.atBottomCenterOf(at), Vec3.ZERO, 0, 0, DimensionTransition.DO_NOTHING));
        return player;
    }

    @GameTest(template = "empty", batch = "breath", timeoutTicks = SHORT)
    public static void theBreathThrowsBackWhoeverStandsInTheOpen(GameTestHelper helper) {
        Stage stage = sands(helper);
        int x = 72;
        BlockPos open = new BlockPos(x, Inside.floor(x, (int) Inside.middleZ(x)) + 1, (int) Inside.middleZ(x));
        ServerPlayer player = inside(stage, open);
        ServerLevel inside = player.serverLevel();
        BlockPos shelter = open.offset(2, 1, 0);
        inside.setBlockAndUpdate(shelter, Blocks.AIR.defaultBlockState());
        stage.when(() -> Breath.phase(inside.getGameTime(), x) == Breath.Phase.OUT && Breath.swell(inside.getGameTime(), x) > 0.5, () -> {
            player.setPos(Vec3.atBottomCenterOf(open));
            helper.assertTrue(Breath.push(inside, player) < 0, "the breath out does not push back");
            inside.setBlockAndUpdate(shelter, Blocks.BONE_BLOCK.defaultBlockState());
            helper.assertTrue(Breath.push(inside, player) == 0, "a rib gives no shelter");
            inside.setBlockAndUpdate(shelter, Blocks.AIR.defaultBlockState());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "breath_throat", timeoutTicks = SHORT)
    public static void theBreathNeverDrawsBackWhoeverHasReachedTheThroat(GameTestHelper helper) {
        Stage stage = sands(helper);
        ServerPlayer player = inside(stage, Inside.arrival());
        ServerLevel inside = player.serverLevel();
        stage.when(() -> Breath.phase(inside.getGameTime(), 2) == Breath.Phase.IN && Breath.swell(inside.getGameTime(), 2) > 0.5, () -> {
            player.setPos(2, Inside.floor(2, 0) + 1, 0);
            helper.assertTrue(Breath.push(inside, player) == 0, "breathing in draws the player away from the way out");
            player.setPos(30, Inside.floor(30, 0) + 1, 0);
            helper.assertTrue(Breath.push(inside, player) > 0, "breathing in helps nobody further in");
            helper.succeed();
        });
    }

    private static void pull(Stage stage, ServerPlayer player, int times) {
        ServerLevel inside = player.serverLevel();
        for (int each = 0; each < times; each++) {
            stage.after(1 + each * 60, () -> Wound.pull(inside, Inside.shard(), player));
        }
    }

    @GameTest(template = "empty", batch = "wound", timeoutTicks = LONG)
    public static void theThirdPullTakesTheShardAndEverythingComesOut(GameTestHelper helper) {
        Stage stage = sands(helper);
        ServerPlayer player = inside(stage, Inside.shard().west(3));
        ServerLevel inside = player.serverLevel();
        inside.setBlockAndUpdate(Inside.shard(), Things.DESERT_SHARD.get().defaultBlockState());
        ServerPlayer friend = stage.player("Berta", stage.at(4, 4), 0);
        ItemEntity lost = new ItemEntity(inside, player.getX(), player.getY(), player.getZ(), new ItemStack(Items.DIAMOND));
        lost.setNeverPickUp();
        inside.addFreshEntity(lost);
        pull(stage, player, 2);
        stage.after(110, () -> {
            helper.assertTrue(stage.desert.shard() == Region.Shard.OPEN && count(player, Things.DESERT_SHARD_IN_HAND.get()) == 0, "two pulls are enough");
            pull(stage, player, 1);
        });
        stage.until(() -> {
            helper.assertTrue(count(player, Things.DESERT_SHARD_IN_HAND.get()) == 1, "the shard is not in the player's hand");
            helper.assertTrue(player.level() == stage.level, "the worm does not spit the player out");
            helper.assertTrue(stage.desert.gift() && stage.desert.bed().isPresent(), "the worm does not lie down");
            helper.assertTrue(heard(friend).contains("gift.wayfarer.desert"), "the team does not hear of the gift");
            helper.assertTrue(count(player, Items.DIAMOND) + stage.near(ItemEntity.class).stream().filter(item -> item.getItem().is(Items.DIAMOND)).count() == 1, "what lay inside is lost");
        });
    }

    @GameTest(template = "empty", batch = "belly_way_out", timeoutTicks = SHORT)
    public static void theThroatAlwaysLetsYouOutAndPearlsDoNot(GameTestHelper helper) {
        Stage stage = sands(helper);
        ServerPlayer player = inside(stage, Inside.arrival());
        EntityTeleportEvent.EnderPearl pearl = new EntityTeleportEvent.EnderPearl(player, 0, 0, 0, null, 0, null);
        Belly.escape(pearl);
        helper.assertTrue(pearl.isCanceled(), "an ender pearl works inside");
        stage.each(() -> {
            if (Belly.inside(player)) {
                player.setPos(2, Inside.floor(2, 0) + 1, 0);
            }
        });
        stage.when(() -> player.level() == stage.level, () -> stage.after(60, () -> {
            helper.assertTrue(player.isAlive(), "being coughed up kills");
            away(stage, 10);
            step(player, true);
            helper.assertTrue(Worm.does() == Worm.Does.WANDERS, "the worm turns on whom it has just coughed up");
            helper.succeed();
        }));
    }

    @GameTest(template = "empty", batch = "belly_asleep", timeoutTicks = SHORT)
    public static void whoComesBackInsideASleepingWormIsLetOut(GameTestHelper helper) {
        Stage stage = sands(helper);
        stage.desert.take();
        stage.desert.lieDown(new Desert.Bed(stage.middle.above(), 0));
        stage.desert.give();
        ServerPlayer player = inside(stage, Inside.arrival());
        stage.until(() -> helper.assertTrue(player.level() == stage.level, "the player stays in a worm that sleeps"));
    }

    @GameTest(template = "empty", batch = "desert_left", timeoutTicks = LONG)
    public static void whoLeavesTheShardLeavesTheFatherToo(GameTestHelper helper) {
        Stage stage = sands(helper);
        stage.trip.say("girl");
        ServerPlayer player = inside(stage, Inside.wagon().offset(1, 2, 0));
        stage.when(() -> offered(player).contains("father.wayfarer.ask.exit"), () -> {
            helper.assertFalse(offered(player).contains("father.wayfarer.ask.keep"), "the shard can be left before it was seen");
            Talks.answer(player, offered(player).indexOf("father.wayfarer.ask.exit"));
            stage.desert.seeShard();
        });
        stage.when(() -> heard(player).contains("father.wayfarer.exit"), () -> stage.after(200, () -> stage.near(player.serverLevel(), Person.class, player.position()).stream()
                .filter(person -> person.who() == Person.Who.FATHER).findFirst().ifPresent(father -> Singers.greet(father, player))));
        stage.when(() -> offered(player).contains("father.wayfarer.ask.keep"), () -> Talks.answer(player, offered(player).indexOf("father.wayfarer.ask.keep")));
        stage.until(() -> {
            helper.assertTrue(stage.desert.shard() == Region.Shard.LEFT, "the shard is not left");
            helper.assertTrue(stage.near(player.serverLevel(), Person.class, player.position()).stream().anyMatch(person -> person.who() == Person.Who.FATHER), "the father is gone");
            helper.assertTrue(heard(player).contains("father.wayfarer.stay"), "he does not say that he stays");
        });
    }

    @GameTest(template = "empty", batch = "camp", timeoutTicks = SHORT)
    public static void theCampLeavesOnlyAColdFireBehind(GameTestHelper helper) {
        Stage stage = sands(helper);
        AABB around = new AABB(stage.middle).inflate(16, 10, 16);
        Map<BlockPos, BlockState> before = new HashMap<>();
        BlockPos.betweenClosedStream(around).forEach(at -> before.put(at.immutable(), stage.level.getBlockState(at)));
        Camp.pitch(stage.level, stage.desert, stage.middle);
        BlockPos camp = stage.desert.camp().orElseThrow();
        helper.assertTrue(Camp.singer(stage.level, camp, Person.Who.GIRL).isPresent() && stage.near(Camel.class).size() == 2, "the camp has no girl or no camels");
        stage.after(20, () -> {
            Camp.leave(stage.level, camp);
            helper.assertTrue(stage.near(Person.class).isEmpty() && stage.near(Camel.class).isEmpty(), "somebody stays behind");
            List<BlockPos> left = before.keySet().stream().filter(at -> !stage.level.getBlockState(at).equals(before.get(at)))
                    .filter(at -> !stage.level.getBlockState(at).is(Blocks.CAMPFIRE) && !stage.level.getBlockState(at).is(Blocks.RED_CARPET) && !stage.level.getBlockState(at).is(Blocks.SMOOTH_SANDSTONE)).toList();
            helper.assertTrue(left.isEmpty(), "the camp leaves " + left.stream().map(at -> stage.level.getBlockState(at).getBlock().toString()).distinct().toList());
            Camp.pitch(stage.level, stage.desert, stage.middle);
            helper.assertTrue(stage.desert.camp().filter(camp::equals).isPresent(), "a camp that comes back stands on top of its old fire");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "camp_built", timeoutTicks = SHORT)
    public static void campAndVillageLeaveWhatPlayersBuiltAlone(GameTestHelper helper) {
        Stage stage = sands(helper);
        BlockPos fire = stage.middle.above();
        helper.assertTrue(Camp.plan(Pitch.level(stage.level, fire.getY()), fire).free(), "a camp does not fit on bare sand");
        List<BlockPos> chests = BlockPos.betweenClosedStream(fire.offset(-48, 0, -48), fire.offset(48, 0, 48)).filter(at -> at.getX() % 4 == 0 && at.getZ() % 4 == 0).map(BlockPos::immutable).toList();
        chests.forEach(at -> stage.level.setBlockAndUpdate(at, Blocks.CHEST.defaultBlockState()));
        helper.assertFalse(Camp.plan(Pitch.level(stage.level, fire.getY()), fire).free(), "a camp is pitched over chests");
        stage.desert.take();
        stage.desert.lieDown(new Desert.Bed(fire, 0));
        helper.assertFalse(Village.grow(stage.level, stage.desert, fire, 2), "the village grows where no place is free");
        helper.assertTrue(chests.stream().allMatch(at -> stage.level.getBlockState(at).is(Blocks.CHEST)), "a chest is gone");
        chests.forEach(at -> stage.level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState()));
        helper.assertTrue(Village.grow(stage.level, stage.desert, fire, 2), "the village does not grow on free sand");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "camp_near", timeoutTicks = LONG)
    public static void theCampStaysWhileSomebodyIsNear(GameTestHelper helper) {
        Stage stage = sands(helper);
        Camp.pitch(stage.level, stage.desert, stage.middle);
        BlockPos camp = stage.desert.camp().orElseThrow();
        stage.player("Ansel", stage.at(12, 0), 0);
        away(stage, 700);
        stage.after(400, () -> {
            helper.assertTrue(stage.desert.camp().filter(camp::equals).isPresent(), "the camp moved before the player's eyes");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "gift_desert", timeoutTicks = SHORT)
    public static void withTheGiftRunningCostsNoFood(GameTestHelper helper) {
        Stage stage = sands(helper);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        player.setSprinting(true);
        player.causeFoodExhaustion(1);
        float before = player.getFoodData().getExhaustionLevel();
        helper.assertTrue(before > 0, "running costs no food without the gift");
        stage.desert.give();
        player.causeFoodExhaustion(1);
        helper.assertTrue(player.getFoodData().getExhaustionLevel() == before, "running costs food with the gift");
        player.setSprinting(false);
        player.causeFoodExhaustion(1);
        helper.assertTrue(player.getFoodData().getExhaustionLevel() > before, "nothing costs food any more");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "desert_saved")
    public static void theDesertIsReadBackAsItWasSaved(GameTestHelper helper) {
        Stage stage = sands(helper);
        stage.desert.lieDown(new Desert.Bed(stage.middle, 45));
        stage.desert.meetFather();
        stage.desert.plot(stage.middle.east());
        stage.desert.pull();
        stage.desert.grow(3);
        CompoundTag saved = stage.desert.save(new CompoundTag(), stage.level.registryAccess());
        CompoundTag again = Desert.load(saved, stage.level.registryAccess()).save(new CompoundTag(), stage.level.registryAccess());
        helper.assertTrue(saved.equals(again), "read back as " + again + ", saved as " + saved);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everySeedHasItsDesertAtTheSamePlaceEveryTime(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        NoiseGeneratorSettings settings = registries.registryOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        Balance.Desert balance = Balance.get().desert();
        for (long seed : new long[] {1, 2, 3}) {
            RandomState state = RandomState.create(settings, registries.lookupOrThrow(Registries.NOISE), seed);
            BlockPos middle = DesertClimate.place(state).orElseThrow();
            BlockPos again = DesertClimate.place(RandomState.create(settings, registries.lookupOrThrow(Registries.NOISE), seed)).orElseThrow();
            helper.assertTrue(middle.equals(again), "seed " + seed + " lays its desert at " + middle + " and then at " + again);
            double out = Math.hypot(middle.getX(), middle.getZ());
            helper.assertTrue(out > balance.nearestBlocks() - 2 && out < balance.farthestBlocks() + 2, "seed " + seed + " lays its desert " + out + " blocks out");
            float heat = Climate.unquantizeCoord(state.sampler().sample(QuartPos.fromBlock(middle.getX()), 16, QuartPos.fromBlock(middle.getZ())).temperature());
            helper.assertTrue(heat > 0.55, "seed " + seed + " has a desert of " + heat + " heat");
        }
        helper.succeed();
    }
}
