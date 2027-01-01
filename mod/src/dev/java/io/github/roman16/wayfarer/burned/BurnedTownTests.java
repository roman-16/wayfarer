package io.github.roman16.wayfarer.burned;

import static io.github.roman16.wayfarer.trip.Stage.count;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.burned.BurnedTown.Houses;
import io.github.roman16.wayfarer.burned.BurnedTown.Stands;
import io.github.roman16.wayfarer.dragon.LuredDragon;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.region.Region.Shard;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Stage;
import io.github.roman16.wayfarer.trip.Walkable;
import io.github.roman16.wayfarer.trip.Works;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class BurnedTownTests {
    private static final int LONG = 9000;
    private static final int SHORT = 2400;
    private static final String TRUTH = "truth.wayfarer.ask.";

    private BurnedTownTests() {}

    private static final class Town {
        private final Frame frame;
        private final GameTestHelper helper;
        private final Stage stage;
        private final BurnedTown town;

        Town(GameTestHelper helper, int time, Direction front, Stands stands) {
            this.helper = helper;
            this.stage = new Stage(helper, time);
            this.town = stage.burned;
            this.frame = new Frame(stage.middle.above(6), front);
            town.settle(frame);
            stage.trip.say("voice.first");
            if (stands == Stands.TOWN) {
                town.rise(5, 0);
                Builders.middle(stage.level, town, frame, true).raise(stage.level, Integer.MAX_VALUE);
                town.stand(Stands.TOWN);
            } else {
                Builders.town(town, frame, false).plan().apply(stage.level).raise(stage.level, Integer.MAX_VALUE);
                town.stand(Stands.CAMP);
            }
        }

        Vec3 open() {
            return Vec3.atBottomCenterOf(frame.at(2, Belfry.TOP + 1, 3));
        }

        Vec3 under(int arch) {
            return Vec3.atBottomCenterOf(Belfry.arch(frame, arch));
        }

        ServerPlayer player(String name, Vec3 at) {
            ServerPlayer player = stage.player(name, at, 0);
            player.setOnGround(true);
            return player;
        }

        void strike(ServerPlayer player) {
            Luring.bell(stage.level, frame).ifPresent(bell -> bell.interact(player, InteractionHand.MAIN_HAND));
        }

        void says(ServerPlayer player, String... keys) {
            says(player, List.of(keys));
        }

        private void says(ServerPlayer player, List<String> keys) {
            if (!keys.isEmpty()) {
                stage.when(() -> offered(player).contains(keys.getFirst()), () -> stage.after(2, () -> {
                    Talks.answer(player, offered(player).indexOf(keys.getFirst()));
                    stage.after(2, () -> says(player, keys.subList(1, keys.size())));
                }));
            }
        }

        private static int times(ServerPlayer player, String ending) {
            return (int) heard(player).stream().filter(line -> line.startsWith("lure.") && line.endsWith(ending)).count();
        }

        void lures(ServerPlayer player) {
            int[] warned = {0};
            int[] asked = {0};
            stage.each(() -> {
                if (times(player, ".now") > warned[0]) {
                    warned[0]++;
                    IntStream.range(0, Belfry.ARCHES).filter(arch -> !town.broken(arch)).findFirst().ifPresent(arch -> player.setPos(under(arch)));
                }
                if (times(player, ".ring") > asked[0]) {
                    asked[0]++;
                    player.setPos(open());
                    strike(player);
                }
            });
        }

        long people(Who who) {
            return stage.near(Person.class).stream().filter(person -> person.who() == who).count();
        }

        void nextTo(ServerPlayer player, Who who) {
            stage.near(Person.class).stream().filter(person -> person.who() == who).findFirst().ifPresent(person -> player.setPos(person.position().add(1.5, 0, 0)));
        }
    }

    private static void homes(GameTestHelper helper, Direction front) {
        Town town = new Town(helper, Stage.AFTERNOON, front, Stands.TOWN);
        for (Lot lot : Lot.homes()) {
            BlockPos bed = lot.bed(town.frame);
            helper.assertTrue(town.stage.level.getBlockState(bed).getBlock() instanceof BedBlock, "house " + lot.kind() + " has no bed");
            helper.assertTrue(Walkable.reaches(town.stage.level, lot.step(town.frame), bed, 16, 1.8), "nobody gets from the street to the bed of house " + lot.kind());
            helper.assertTrue(Walkable.reaches(town.stage.level, town.frame.at(0, 1, 12), lot.step(town.frame), 64, 1), "nobody gets from the square to house " + lot.kind());
        }
        helper.assertTrue(Lot.homes().size() == 20, "there are " + Lot.homes().size() + " houses");
        helper.assertTrue(Walkable.reaches(town.stage.level, town.frame.at(0, 1, 12), BlockPos.containing(town.open()), 64, 1), "nobody gets up the tower");
        for (int arch = 0; arch < Belfry.ARCHES; arch++) {
            helper.assertTrue(Walkable.reaches(town.stage.level, BlockPos.containing(town.open()), Belfry.arch(town.frame, arch), 24, 0.5), "nobody gets under arch " + arch);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "burned_homes_north", timeoutTicks = SHORT)
    public static void everyHouseAndTheTowerAreReachedOnFoot(GameTestHelper helper) {
        homes(helper, Direction.NORTH);
    }

    @GameTest(template = "empty", batch = "burned_homes_east", timeoutTicks = SHORT)
    public static void everyHouseIsReachedWhicheverWayTheTownLooks(GameTestHelper helper) {
        homes(helper, Direction.EAST);
    }

    @GameTest(template = "empty", batch = "burned_ravine", timeoutTicks = SHORT)
    public static void theTownIsBuiltOverARavineAndSlopesBackIntoItOutsideItsWall(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        int high = 10;
        Frame frame = new Frame(stage.middle.above(high), Direction.NORTH);
        for (int right = 55; right <= Streets.REACH; right++) {
            for (int out = -20; out <= 20; out++) {
                for (int down = 0; Math.abs(out) > 5 && down < high; down++) {
                    stage.level.setBlock(frame.at(right, -down, out), Blocks.DIRT.defaultBlockState(), Works.FLAGS);
                }
            }
        }
        Ground ground = new Ground(stage.level, frame);
        int top = frame.origin().getY();
        helper.assertTrue(ground.was(75, 0) == top - high && ground.height(75, 0) >= top - 1, "the ravine is still open, at " + (ground.height(75, 0) - top));
        helper.assertTrue(ground.height(75, 10) == top, "the land beside it moves to " + (ground.height(75, 10) - top));
        helper.assertTrue(ground.height(Streets.REACH, 0) == top - high, "it ends in a wall of earth");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "burned_lure", timeoutTicks = LONG)
    public static void threeTimesItsFireMeltsTheBellAndTheTruthComesOut(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.SOUTH, Stands.TOWN);
        ServerPlayer player = town.player("Ansel", town.open());
        ServerPlayer friend = town.player("Berta", Vec3.atBottomCenterOf(town.frame.at(0, 1, 18)));
        town.lures(player);
        town.stage.when(() -> Luring.bell(town.stage.level, town.frame).isPresent(), () -> town.strike(player));
        town.stage.when(town.town::fallen, () -> {
            helper.assertTrue(player.getHealth() == player.getMaxHealth(), "the arch does not keep the fire off");
            helper.assertTrue(IntStream.range(0, Belfry.ARCHES).filter(town.town::broken).count() == 3, "the arches stand");
            helper.assertTrue(town.stage.level.getBlockState(Belfry.shard(town.frame)).is(Things.BURNED_TOWN_SHARD.get()), "there is no shard");
            helper.assertFalse(town.stage.truth.known(), "they know before it has sat down");
        });
        town.says(player, TRUTH + "yes", TRUTH + "burned", TRUTH + "enough", TRUTH + "twenty");
        town.stage.when(() -> offered(player).contains(TRUTH + "yes"), () -> helper.assertTrue(town.stage.near(LuredDragon.class).stream().anyMatch(dragon -> dragon.act() == LuredDragon.Act.SITS && dragon.position().distanceTo(player.position()) < 14), "it does not sit beside the player"));
        town.stage.when(town.town::limit, () -> {
            helper.assertTrue(town.stage.truth.known() && town.town.houses() == Houses.TWENTY, "it is not told");
            helper.assertTrue(heard(friend).contains("truth.wayfarer.me"), "the friend below does not hear the truth");
            Luring.touch(town.stage.level, Belfry.shard(town.frame), player);
            helper.assertTrue(town.town.gift() && count(player, Things.CALL_BELL.get()) == 1 && count(friend, Things.CALL_BELL.get()) == 1, "not everybody gets a bell");
            town.stage.when(() -> town.stage.near(LuredDragon.class).isEmpty(), helper::succeed);
        });
    }

    @GameTest(template = "empty", batch = "burned_rope", timeoutTicks = LONG)
    public static void oneRingsFromBelowAndItOnlyComesDownForWhoStandsInTheOpen(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.WEST, Stands.TOWN);
        ServerPlayer player = town.player("Ansel", Vec3.atBottomCenterOf(Belfry.hall(town.frame)));
        ServerPlayer friend = town.player("Berta", town.under(0));
        town.stage.when(() -> Luring.bell(town.stage.level, town.frame).isPresent(), () -> helper.assertTrue(Luring.pulls(town.stage.level, Belfry.rope(town.frame)), "the rope rings nothing"));
        town.stage.when(() -> heard(player).contains("lure.wayfarer.lost"), () -> {
            helper.assertTrue(town.town.soft() == 0, "its fire hits although it saw nobody");
            friend.setPos(town.open());
            Luring.pulls(town.stage.level, Belfry.rope(town.frame));
            town.stage.when(() -> heard(player).contains("lure.wayfarer.now"), () -> friend.setPos(town.under(1)));
            town.stage.when(() -> town.town.soft() == 1, () -> {
                helper.assertTrue(friend.getHealth() == friend.getMaxHealth(), "the friend under the arch burns");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "burned_open", timeoutTicks = LONG)
    public static void whoStaysInTheOpenBurnsAndWhoHoldsTheScaleDoesNot(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.NORTH, Stands.TOWN);
        ServerPlayer player = town.player("Ansel", town.open());
        ServerPlayer friend = town.player("Berta", town.open().add(-3, 0, 0));
        friend.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Things.DRAGON_SCALE.get()));
        town.stage.when(() -> Luring.bell(town.stage.level, town.frame).isPresent(), () -> town.strike(player));
        town.stage.when(() -> town.town.soft() == 1, () -> town.stage.after(30, () -> {
            helper.assertTrue(player.getHealth() <= player.getMaxHealth() - Balance.get().bell().flash(), "the fire does nothing: " + player.getHealth());
            helper.assertTrue(friend.getHealth() == friend.getMaxHealth(), "the scale does not keep it off");
            helper.succeed();
        }));
    }

    @GameTest(template = "empty", batch = "burned_struck", timeoutTicks = LONG)
    public static void whoStrikesItSendsItAwayAndItTalksOnAtTheFire(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.SOUTH, Stands.TOWN);
        ServerPlayer player = town.player("Ansel", town.under(0));
        while (town.town.soft() < BurnedTown.SOFTEST) {
            town.town.soften();
        }
        town.town.falls();
        town.stage.when(() -> offered(player).contains(TRUTH + "yes"), () -> {
            LuredDragon dragon = town.stage.near(LuredDragon.class).getFirst();
            player.attack(dragon);
            helper.assertTrue(dragon.act() == LuredDragon.Act.LEAVES && town.stage.truth.known(), "it stays");
            helper.assertFalse(offered(player).contains(TRUTH + "yes"), "it goes on asking");
            BlockPos fire = town.stage.middle.offset(40, 1, 40);
            town.stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
            player.setPos(Vec3.atBottomCenterOf(fire.east(2)));
            town.stage.when(() -> offered(player).contains(TRUTH + "twenty"), helper::succeed);
        });
    }

    @GameTest(template = "empty", batch = "burned_left", timeoutTicks = LONG)
    public static void whoLeavesTheBellLearnsTheTruthAllTheSame(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.EAST, Stands.TOWN);
        ServerPlayer player = town.player("Ansel", Vec3.atBottomCenterOf(town.frame.at(3, 1, 13)));
        town.says(player, "ringer.wayfarer.ask.shard", "ringer.wayfarer.ask.leave", TRUTH + "silence", TRUTH + "enough", TRUTH + "three");
        town.stage.when(() -> town.town.houses() == Houses.THREE, () -> {
            helper.assertTrue(town.town.shard() == Shard.LEFT && town.stage.truth.known() && town.town.hangs() && !town.town.limit(), "the bell is gone, or nobody knows");
            helper.assertTrue(heard(player).contains("lure.wayfarer.small") && town.stage.near(LuredDragon.class).isEmpty(), "it says it in other words");
            town.stage.level.setDayTime(Level.TICKS_PER_DAY * 3L + Stage.AFTERNOON);
            BlockPos fire = town.stage.middle.offset(60, 1, 60);
            town.stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
            player.setPos(Vec3.atBottomCenterOf(fire.east(2)));
            town.says(player, "dragon.wayfarer.ask.children");
            town.stage.when(town.town::limit, () -> {
                helper.assertTrue(heard(player).contains("dragon.wayfarer.hammering.three"), "it does not ask about the hammering");
                player.setPos(Vec3.atBottomCenterOf(town.frame.at(3, 1, 13)));
                town.stage.after(40, () -> Ringer.greet(town.stage.person(Who.BELL_RINGER), player));
                town.says(player, "ringer.wayfarer.ask.thirty", "ringer.wayfarer.ask.it");
                town.stage.when(town.town::sign, () -> {
                    helper.assertTrue(town.stage.level.getBlockState(town.frame.at(6, 1, 14)).getBlock() instanceof StandingSignBlock, "there is no sign");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "burned_camp", timeoutTicks = LONG)
    public static void beforeItsBeamRisesTheBellLiesBuriedAndAfterItTheTownStands(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.NORTH, Stands.CAMP);
        ServerPlayer player = town.player("Ansel", Vec3.atBottomCenterOf(town.frame.at(3, 1, 15)));
        helper.assertTrue(Lot.homes().stream().filter(lot -> town.stage.level.getBlockState(lot.bed(town.frame)).getBlock() instanceof BedBlock).count() == 3, "more than three houses stand");
        town.stage.when(() -> Luring.bell(town.stage.level, town.frame).isPresent() && heard(player).contains("ringer.wayfarer.camp"), () -> {
            town.strike(player);
            town.stage.after(60, () -> {
                helper.assertTrue(town.stage.near(LuredDragon.class).isEmpty() && town.people(Who.FLOUR_WOMAN) == 0, "the dragon comes for a buried bell");
                town.town.rise(4, 0);
                helper.assertFalse(town.town.risen(Level.TICKS_PER_DAY * 9L), "four shards are enough");
                town.town.rise(5, Stage.AFTERNOON);
                player.setPos(town.stage.at(0, 300));
                town.stage.when(() -> town.town.stands() == Stands.TOWN, () -> {
                    helper.assertTrue(Lot.homes().stream().allMatch(lot -> town.stage.level.getBlockState(lot.bed(town.frame)).getBlock() instanceof BedBlock), "not every house stands");
                    player.setPos(Vec3.atBottomCenterOf(town.frame.at(3, 1, 15)));
                    town.stage.when(() -> town.people(Who.FLOUR_WOMAN) == 1 && Luring.bell(town.stage.level, town.frame).filter(bell -> !bell.buried()).isPresent() && heard(player).contains("ringer.wayfarer.town"), helper::succeed);
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "burned_children", timeoutTicks = LONG)
    public static void whoFreedTheChildrenFindsThemHereAndCanTellTheRinger(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.NORTH, Stands.TOWN);
        ServerPlayer player = town.player("Ansel", Vec3.atBottomCenterOf(town.frame.at(3, 1, 20)));
        town.stage.after(60, () -> {
            helper.assertTrue(town.people(Who.YOUNGEST) == 0, "children nobody freed are here");
            town.stage.trip.say("cellar.freed");
            town.stage.trip.say(Ringer.WAITED);
        });
        town.stage.when(() -> town.people(Who.YOUNGEST) == 1 && town.people(Who.ELDEST) == 1, () -> {
            Townspeople.greet(town.stage.person(Who.YOUNGEST), player);
            town.nextTo(player, Who.YOUNGEST);
            town.stage.when(() -> heard(player).contains("youngest.wayfarer.home"), () -> {
                town.nextTo(player, Who.BELL_RINGER);
                town.stage.after(200, () -> Ringer.greet(town.stage.person(Who.BELL_RINGER), player));
                town.says(player, "ringer.wayfarer.ask.waited");
                town.stage.when(() -> heard(player).contains("ringer.wayfarer.proud.more"), helper::succeed);
            });
        });
    }

    @GameTest(template = "empty", batch = "burned_call", timeoutTicks = SHORT)
    public static void theSmallBellBringsAFriendOnceADayAndAnybodyBackToTheirFire(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        BlockPos fire = stage.middle.above();
        stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        ServerPlayer player = stage.player("Ansel", stage.at(2, 0), 0);
        ServerPlayer friend = stage.player("Berta", stage.at(90, 0), 0);
        stage.rests(player, fire);
        stage.rests(friend, fire);
        Runnable rings = () -> rings(stage, player);
        rings.run();
        stage.when(() -> offered(friend).contains("call.wayfarer.ask.come"), () -> {
            helper.assertTrue(offered(player).isEmpty(), "whoever rings is asked too");
            Talks.answer(friend, 0);
            helper.assertTrue(friend.position().closerThan(Vec3.atCenterOf(fire), 4), "the friend does not come");
            player.setPos(stage.at(80, 0));
            rings.run();
            stage.after(160, () -> {
                helper.assertFalse(player.position().closerThan(Vec3.atCenterOf(fire), 8), "it rings twice a day");
                stage.level.setDayTime(Level.TICKS_PER_DAY + 100);
                rings.run();
                stage.after(40, () -> {
                    player.setPos(stage.at(82, 0));
                    stage.after(120, () -> {
                        helper.assertFalse(player.position().closerThan(Vec3.atCenterOf(fire), 8), "it takes whoever moves");
                        rings.run();
                        stage.when(() -> player.position().closerThan(Vec3.atCenterOf(fire), 4), helper::succeed);
                    });
                });
            });
        });
    }

    private static void rings(Stage stage, ServerPlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.CALL_BELL.get()));
        player.gameMode.useItem(player, stage.level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
    }

    @GameTest(template = "empty", batch = "burned_kept", timeoutTicks = SHORT)
    public static void aReloadKeepsTheTownAsItIs(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        BurnedTown town = stage.burned;
        UUID player = UUID.randomUUID();
        town.settle(new Frame(stage.middle, Direction.EAST));
        town.stand(Stands.TOWN);
        town.rise(5, 7000);
        town.soften();
        town.breaks(2);
        town.tell(Houses.NONE, 7000);
        town.gives(player);
        town.ring(player, 7000);
        BurnedTown kept = BurnedTown.load(town.save(new CompoundTag(), stage.level.registryAccess()), stage.level.registryAccess());
        helper.assertTrue(kept.place().equals(town.place()) && kept.hangs() && kept.risen(7000) && kept.soft() == 1 && kept.broken(2) && !kept.broken(1) && kept.houses() == Houses.NONE && kept.rung(player, 9000) && !kept.rung(player, Level.TICKS_PER_DAY)
                && kept.doubts(Level.TICKS_PER_DAY * 3L) && !kept.doubts(Level.TICKS_PER_DAY * 2L), "something is forgotten: " + kept.save(new CompoundTag(), stage.level.registryAccess()));
        helper.succeed();
    }
}
