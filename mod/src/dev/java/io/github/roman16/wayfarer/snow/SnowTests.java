package io.github.roman16.wayfarer.snow;

import static io.github.roman16.wayfarer.trip.Stage.count;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;

import io.github.roman16.wayfarer.Pretend;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.gift.Motions;
import io.github.roman16.wayfarer.gift.Motions.Motion;
import io.github.roman16.wayfarer.gift.Sliding;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Campfires;
import io.github.roman16.wayfarer.trip.Company;
import io.github.roman16.wayfarer.trip.Stage;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.PowderSnowBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class SnowTests {
    private static final int EVENING = 12000;
    private static final int LONG = 6000;
    private static final int POCKET_BLOCKS = 640;
    private static final int SHORT = 1200;
    private static final int SWIM_BLOCKS = 96;
    private static final int TURNS = 64;

    private SnowTests() {}

    private static void swims(GameTestHelper helper, Vec3i glen) {
        Tundra tundra = Tundra.lake(helper, glen);
        Tarn tarn = tundra.tarn;
        BlockPos from = BlockPos.containing(Vec3.atCenterOf(tarn.shore()).add(tarn.points(0).scale(8))).atY(tarn.lake().getY() - 1);
        helper.assertTrue(tundra.level.getFluidState(from).isSource(), "no water before the first fire: " + tundra.level.getBlockState(from));
        for (int fire = 1; fire <= Tarn.FIRES; fire++) {
            boolean last = fire == Tarn.FIRES;
            BlockPos goal = last ? tarn.shard().above() : tarn.fire(fire).above();
            Map<BlockPos, Integer> steps = tundra.spreads(from, tundra::open);
            helper.assertTrue(steps.containsKey(goal), "nobody gets to place " + fire);
            helper.assertTrue(steps.get(goal) <= SWIM_BLOCKS, "the swim to place " + fire + " is " + steps.get(goal) + " blocks long");
            helper.assertTrue(tundra.airy(goal), "place " + fire + " is under water");
            Map<BlockPos, Integer> air = tundra.spreads(goal, tundra::airy);
            helper.assertTrue(air.size() < POCKET_BLOCKS, "the air of place " + fire + " is not shut in, " + air.size() + " blocks of it");
            helper.assertTrue(last || !air.containsKey(tarn.shard().above()), "the air of place " + fire + " reaches the shard");
            helper.assertTrue(last || tundra.level.getBlockState(tarn.fire(fire)).is(Blocks.CAMPFIRE) && tundra.level.getBlockState(Lake.ninth(tarn.fire(fire), tarn.points(fire))).is(Things.SMALL_STONE.get()), "fire " + fire + " or its ninth stone is missing");
            from = goal;
        }
        helper.assertTrue(tundra.level.getBlockState(tarn.shard()).is(Things.SNOW_SHARD.get()), "no shard at the bottom");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "snow_swim_south", timeoutTicks = SHORT)
    public static void everyPlaceUnderTheIceIsOneBreathFromTheNext(GameTestHelper helper) {
        swims(helper, new Vec3i(0, 0, 190));
    }

    @GameTest(template = "empty", batch = "snow_swim_slant", timeoutTicks = SHORT)
    public static void everyPlaceIsReachedHoweverTheLakeIsTurned(GameTestHelper helper) {
        swims(helper, new Vec3i(-150, 0, -97));
    }

    @GameTest(template = "empty", batch = "snow_cold", timeoutTicks = LONG)
    public static void theWaterFreezesWhoStaysAndAFireWarmsThem(GameTestHelper helper) {
        Tundra tundra = Tundra.lake(helper, new Vec3i(0, 0, 190));
        Vec3 deep = Vec3.atCenterOf(tundra.tarn.lake().below(12));
        ServerPlayer player = tundra.player("Ansel", deep);
        tundra.stage.each(() -> {
            if (Cold.of(player) < Cold.limit() && player.isInWater()) {
                player.setPos(deep);
            }
        });
        tundra.stage.after(Cold.limit() - 40, () -> helper.assertTrue(player.getHealth() == player.getMaxHealth(), "the cold hurts before its time, " + player.getHealth()));
        tundra.stage.when(() -> player.getHealth() < player.getMaxHealth(), () -> {
            helper.assertTrue(Cold.of(player) == Cold.limit(), "something else hurts: " + player.getLastDamageSource());
            BlockPos fire = tundra.tarn.shore();
            tundra.level.setBlockAndUpdate(fire, tundra.level.getBlockState(fire).setValue(CampfireBlock.LIT, true));
            player.setPos(Campfires.beside(tundra.level, fire).orElseThrow());
            tundra.stage.after(100, () -> {
                helper.assertTrue(Cold.of(player) == 0, "a fire does not warm anyone: " + Cold.of(player));
                tundra.snow.give();
                player.setPos(deep);
                tundra.stage.after(20, () -> {
                    helper.assertTrue(Cold.of(player) == 0 && PowderSnowBlock.canEntityWalkOnPowderSnow(player), "the gift keeps nobody warm or above the snow");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "snow_ice", timeoutTicks = SHORT)
    public static void theIceOpensAtABurningFireAndClosesEveryOtherHole(GameTestHelper helper) {
        Tundra tundra = Tundra.lake(helper, new Vec3i(0, 0, 190));
        BlockPos shore = tundra.tarn.shore();
        BlockPos near = BlockPos.containing(Vec3.atCenterOf(shore).add(tundra.tarn.points(0).scale(6))).atY(tundra.tarn.lake().getY());
        BlockPos dug = tundra.tarn.lake();
        helper.assertTrue(tundra.level.getBlockState(near).is(Blocks.ICE), "no ice before the fire: " + tundra.level.getBlockState(near));
        tundra.level.setBlockAndUpdate(dug, Blocks.WATER.defaultBlockState());
        tundra.level.setBlockAndUpdate(shore, tundra.level.getBlockState(shore).setValue(CampfireBlock.LIT, true));
        for (int turn = 0; turn < TURNS; turn++) {
            Ice.turn(tundra.level, tundra.tarn);
        }
        helper.assertTrue(tundra.level.getBlockState(near).is(Blocks.WATER), "the fire opens nothing");
        helper.assertTrue(tundra.level.getBlockState(dug).is(Blocks.ICE), "a hole stays open");
        helper.assertTrue(tundra.open(shore.above()) && tundra.level.getBlockState(Lake.ninth(shore, tundra.tarn.points(0))).is(Things.SMALL_STONE.get()), "the ninth stone sinks");
        helper.succeed();
    }

    private static List<BlockPos> snowy(Tundra tundra) {
        BlockPos glen = tundra.tarn.glen();
        return BlockPos.betweenClosedStream(glen.offset(-30, 1, -30), glen.offset(30, 12, 30)).filter(at -> Glen.away(tundra.tarn, at) < 30 && tundra.level.getBlockState(at).is(BlockTags.SNOW)).map(BlockPos::immutable).toList();
    }

    @GameTest(template = "empty", batch = "snow_thaw", timeoutTicks = LONG)
    public static void givenBackTheShardThawsTheValleyAndTakenAgainItFreezes(GameTestHelper helper) {
        Tundra tundra = Tundra.glen(helper, Stage.AFTERNOON);
        BlockPos shard = Glen.pedestal(tundra.tarn);
        ServerPlayer player = tundra.player("Ansel", Vec3.atBottomCenterOf(shard.offset(0, -2, 3)));
        player.getInventory().add(new ItemStack(Things.SNOW_SHARD_IN_HAND.get()));
        tundra.snow.take();
        tundra.snow.give();
        BlockPos built = tundra.tarn.glen().offset(20, 3, 20);
        tundra.level.setBlockAndUpdate(built, Blocks.OAK_PLANKS.defaultBlockState());
        helper.assertTrue(snowy(tundra).size() > 1000, "the valley is not snowed in");
        helper.assertTrue(tundra.level.getEntitiesOfClass(SnowGolem.class, new AABB(tundra.tarn.glen()).inflate(Glen.REACH)).isEmpty(), "the children's snowman walks about");
        helper.assertTrue(Thaw.bring(tundra.level, tundra.snow, player) && count(player, Things.SNOW_SHARD_IN_HAND.get()) == 0, "nobody can give it back");
        helper.assertTrue(tundra.snow.shard() == Region.Shard.LEFT && !tundra.snow.gift(), "who gives it back keeps its gift");
        tundra.stage.when(() -> tundra.snow.green() && !Thaw.turning(), () -> {
            helper.assertTrue(snowy(tundra).isEmpty(), "snow is left: " + snowy(tundra).stream().map(at -> at.subtract(tundra.tarn.glen()).toShortString() + " " + tundra.level.getBlockState(at)).toList());
            helper.assertTrue(tundra.level.getBlockState(built).is(Blocks.OAK_PLANKS), "the thaw takes what a player built");
            helper.assertTrue(tundra.level.getBiome(shard).is(Wayfarer.id("green_valley")), "it still snows in the valley");
            Thaw.touch(tundra.level, shard, player);
            tundra.stage.when(() -> offered(player).contains("snow.wayfarer.ask.take"), () -> {
                helper.assertTrue(tundra.level.getBlockState(shard).is(Things.SNOW_SHARD.get()), "one touch takes it, without a question");
                tundra.stage.after(2, () -> Talks.answer(player, 1));
            });
        });
        tundra.stage.when(() -> tundra.snow.shard() == Region.Shard.TAKEN && !tundra.snow.green(), () -> {
            helper.assertTrue(snowy(tundra).size() > 1000 && tundra.snow.gift() && count(player, Things.SNOW_SHARD_IN_HAND.get()) == 1, "the valley stays green");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "snow_truth", timeoutTicks = LONG)
    public static void whoTellsHerSeesTheNinthStoneGoneForADayAndTheBowlForGood(GameTestHelper helper) {
        Tundra tundra = Tundra.glen(helper, EVENING);
        ServerPlayer player = tundra.player("Ansel", tundra.byHerFire());
        BlockPos ninth = Lake.ninth(Glen.hearth(tundra.tarn), Glen.hearthPoints(tundra.tarn));
        BlockPos bowl = Glen.bowl(tundra.tarn);
        tundra.stage.trip.say("snow.note.1");
        tundra.says(player, "stones", "who", "him", "with_him");
        tundra.stage.when(() -> heard(player).contains("seeker.wayfarer.goodbye"), () -> helper.assertTrue(tundra.level.getBlockState(bowl).is(Things.TABLE_SETTING.get()) && tundra.level.getBlockState(ninth).is(Things.SMALL_STONE.get()), "no bowl waits for him"));
        tundra.stage.when(() -> heard(player).contains("seeker.wayfarer.why_unknown"), () -> tundra.stage.after(20, () -> {
            helper.assertTrue(tundra.snow.told() == Snow.Told.TRUTH && tundra.stage.trip.said(Company.CALLED), "she has forgotten it");
            helper.assertTrue(tundra.level.isEmptyBlock(bowl) && tundra.level.isEmptyBlock(ninth), "nothing came of it");
            tundra.level.setDayTime(Level.TICKS_PER_DAY + EVENING);
            tundra.stage.when(() -> heard(player).contains("seeker.wayfarer.wrong"), () -> {
                helper.assertTrue(tundra.level.getBlockState(ninth).is(Things.SMALL_STONE.get()) && tundra.level.isEmptyBlock(bowl), "the stone does not come back, or the bowl does");
                helper.succeed();
            });
        }));
    }

    @GameTest(template = "empty", batch = "snow_notes", timeoutTicks = LONG)
    public static void hisNotesTellHerWhyAndSheKeepsThem(GameTestHelper helper) {
        Tundra tundra = Tundra.glen(helper, EVENING);
        ServerPlayer player = tundra.player("Ansel", tundra.byHerFire());
        for (int note = 1; note < Tarn.FIRES; note++) {
            Notes.take(player, tundra.tarn.fire(note));
        }
        helper.assertTrue(player.getInventory().items.stream().filter(Notes::his).count() == 1, "the notes do not come together in one book");
        Talks.silence();
        tundra.says(player, "stones", "who", "notes", "with_him", "eight");
        tundra.stage.when(() -> heard(player).contains("seeker.wayfarer.hidden"), () -> {
            helper.assertTrue(heard(player).containsAll(List.of("seeker.wayfarer.little_one", "seeker.wayfarer.why")) && !Notes.carries(player) && tundra.snow.told() == Snow.Told.NOTES, "she does not read them: " + heard(player));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "snow_bring", timeoutTicks = LONG)
    public static void sheAsksWhoeverComesWithTheShard(GameTestHelper helper) {
        Tundra tundra = Tundra.glen(helper, Stage.AFTERNOON);
        ServerPlayer player = tundra.player("Ansel", tundra.byHerFire());
        ServerPlayer friend = tundra.player("Berta", tundra.byHerFire().add(1, 0, 0));
        player.getInventory().add(new ItemStack(Things.SNOW_SHARD_IN_HAND.get()));
        tundra.snow.take();
        tundra.says(friend, "need", "shard", "yours");
        tundra.stage.when(tundra.snow::green, () -> {
            helper.assertTrue(heard(player).contains("seeker.wayfarer.for_what") && count(player, Things.SNOW_SHARD_IN_HAND.get()) == 0, "a friend's answer does not count");
            tundra.stage.when(() -> heard(friend).contains("seeker.wayfarer.cherries"), helper::succeed);
        });
    }

    @GameTest(template = "empty", batch = "snow_folk", timeoutTicks = LONG)
    public static void theySitRoundTheFireInTheEveningAndSleepInTheirBeds(GameTestHelper helper) {
        Tundra tundra = Tundra.glen(helper, EVENING);
        tundra.player("Ansel", tundra.byHerFire().add(0, 0, 40));
        tundra.stage.after(40, () -> {
            List<Person> folk = FrostFolk.all(tundra.level, tundra.tarn);
            helper.assertTrue(folk.size() == FrostFolk.ALL.size(), folk.size() + " people live here");
            helper.assertTrue(folk.stream().allMatch(person -> person.posture() == Person.Posture.SITTING && person.position().distanceTo(Vec3.atCenterOf(Glen.hearth(tundra.tarn))) < 6), "somebody is missing at the fire: " + folk.stream().map(person -> person.who() + " " + person.posture()).toList());
            tundra.level.setDayTime(Stage.NIGHT);
        });
        tundra.stage.when(() -> tundra.level.getDayTime() >= Stage.NIGHT && FrostFolk.all(tundra.level, tundra.tarn).stream().allMatch(Person::isSleeping), helper::succeed);
    }

    @GameTest(template = "empty", batch = "snow_beam", timeoutTicks = SHORT)
    public static void theWhiteBeamRisesTheNightAfterTheThirdShard(GameTestHelper helper) {
        Tundra tundra = new Tundra(helper, Stage.AFTERNOON, BlockPos.ZERO, new BlockPos(0, 0, 190));
        long night = Stage.NIGHT;
        tundra.snow.rise(2, night);
        helper.assertFalse(tundra.snow.beamStands(night + Level.TICKS_PER_DAY * 4L), "it rises after two");
        tundra.snow.rise(3, night);
        helper.assertTrue(!tundra.snow.beamStands(night) && tundra.snow.beamStands(night + Level.TICKS_PER_DAY), "it does not rise the next night");
        Snow kept = Snow.load(tundra.snow.save(new CompoundTag(), tundra.level.registryAccess()), tundra.level.registryAccess());
        helper.assertTrue(kept.tarn().equals(tundra.snow.tarn()) && kept.beamStands(night + Level.TICKS_PER_DAY) && !kept.beamStands(night), "a reload forgets the lake or its beam");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "sliders", timeoutTicks = SHORT)
    public static void friendsSeeWhoSlidesAndTheEdgeOfAStepIsStillSnow(GameTestHelper helper) {
        Tundra tundra = new Tundra(helper, Stage.AFTERNOON, BlockPos.ZERO, new BlockPos(0, 0, 190));
        BlockPos step = tundra.stage.middle.above();
        tundra.level.setBlockAndUpdate(step, Blocks.SNOW_BLOCK.defaultBlockState());
        ServerPlayer slider = tundra.player("Ansel", Vec3.atBottomCenterOf(step.above()).add(0.7, 0, 0));
        ServerPlayer friend = tundra.player("Berta", tundra.stage.at(0, 6));
        Motions.set(slider, Motion.SLIDES, true);
        Pretend.told(friend).clear();
        NeoForge.EVENT_BUS.post(new PlayerEvent.StartTracking(friend, slider));
        helper.assertTrue(Pretend.told(friend).contains(new Motions.Shown(slider.getId(), Motion.SLIDES, true)) && slider.getForcedPose() == Pose.CROUCHING, "they see somebody stand");
        slider.move(MoverType.SELF, new Vec3(0, -0.1, 0));
        helper.assertTrue(slider.onGround() && Sliding.slippery(Sliding.under(slider)), "the edge of a step brakes: " + Sliding.under(slider));
        Motions.set(slider, Motion.SLIDES, false);
        helper.assertTrue(slider.getForcedPose() == null, "they never stand up again");
        helper.succeed();
    }
}
