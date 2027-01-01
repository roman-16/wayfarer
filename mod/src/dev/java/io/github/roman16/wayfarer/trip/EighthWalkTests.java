package io.github.roman16.wayfarer.trip;

import static io.github.roman16.wayfarer.trip.Stage.count;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.talk.Talks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class EighthWalkTests {
    private static final int LONG = 6000;
    private static final int SHORT = 1200;
    private static final String ASK = "fever.wayfarer.ask.";

    private EighthWalkTests() {}

    private static final class Ill {
        private final BlockPos healers;
        private final BlockPos home;
        private final Stage stage;

        Ill(GameTestHelper helper, int time) {
            stage = new Stage(helper, time);
            stage.truth.know();
            stage.trip.say("voice.first");
            home = put(Trip.Kind.FEVER, stage.middle.offset(-40, 0, 0));
            healers = put(Trip.Kind.HEALER, stage.middle.offset(50, 0, 0));
        }

        private BlockPos put(Trip.Kind kind, BlockPos at) {
            Way.build(stage.level, stage.trip, kind, new Trip.Station(at, Direction.NORTH, false));
            return stage.trip.station(kind).orElseThrow().at();
        }

        ServerPlayer player(BlockPos near) {
            ServerPlayer player = stage.player("Ansel", Vec3.atBottomCenterOf(near.offset(0, 1, 6)), 0);
            player.setOnGround(true);
            return player;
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

        void greets(ServerPlayer player, Who who) {
            stage.when(() -> stage.person(who) != null, () -> stage.after(20, () -> {
                player.setPos(stage.person(who).position().add(1, 0, 0));
                Fever.greet(stage.person(who), player);
            }));
        }

        void carries(ServerPlayer player) {
            stage.when(() -> stage.person(Who.SICK_CHILD) != null, () -> stage.after(20, () -> Fever.takes(player, stage.person(Who.SICK_CHILD))));
        }

        boolean onBack(ServerPlayer player) {
            return Fever.ill(player).isPresent();
        }
    }

    @GameTest(template = "empty", batch = "fever_carried", timeoutTicks = LONG)
    public static void whoCarriesTheChildToTheHealerLearnsTheRemedy(GameTestHelper helper) {
        Ill ill = new Ill(helper, Stage.AFTERNOON);
        ServerPlayer player = ill.player(ill.home);
        ill.greets(player, Who.MOTHER);
        ill.says(player, ASK + "carry");
        ill.stage.when(() -> ill.onBack(player), () -> {
            ItemStack compass = player.getInventory().items.stream().filter(stack -> stack.is(Items.COMPASS)).findFirst().orElse(ItemStack.EMPTY);
            Compasses.Bearing bearing = compass.get(Things.BEARING.get());
            helper.assertTrue(bearing != null && Math.abs(Mth.degreesDifference(bearing.yaw(), Compasses.yaw(player.position(), Vec3.atCenterOf(ill.healers)))) < 1, "the needle points elsewhere");
            helper.assertFalse(mixes(ill.stage), "the remedy is no secret");
            ill.stage.after(60, () -> {
                helper.assertTrue(compass.has(Things.BEARING.get()), "the needle forgets the healer");
                player.setPos(ill.stage.person(Who.HEALER).position().add(1.5, 0, 0));
                ill.says(player, ASK + "days");
            });
        });
        ill.stage.when(() -> count(player, Things.REMEDY.get()) == 2, () -> {
            helper.assertTrue(!ill.onBack(player) && ill.stage.patient.stage() == Patient.Stage.HEALED && heard(player).contains("fever.wayfarer.healer.egg") && mixes(ill.stage), "nothing is learned");
            ill.stage.level.setDayTime(Level.TICKS_PER_DAY + Stage.AFTERNOON);
            ill.stage.after(200, () -> ill.greets(player, Who.SICK_CHILD));
            ill.says(player, ASK + "hello", ASK + "scarf");
            ill.stage.when(() -> heard(player).contains("fever.wayfarer.child.scarf"), helper::succeed);
        });
    }

    private static boolean mixes(Stage stage) {
        CraftingInput mix = CraftingInput.of(3, 1, List.of(new ItemStack(Items.HONEY_BOTTLE), new ItemStack(Items.DANDELION), new ItemStack(Items.GLOW_BERRIES)));
        return stage.level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, mix, stage.level).filter(recipe -> recipe.value().assemble(mix, stage.level.registryAccess()).is(Things.REMEDY.get())).isPresent();
    }

    @GameTest(template = "empty", batch = "fever_breath", timeoutTicks = LONG)
    public static void runningMakesItWorseWaterMakesItBetterAndTooMuchMeansARest(GameTestHelper helper) {
        Ill ill = new Ill(helper, Stage.AFTERNOON);
        ServerPlayer player = ill.player(ill.home);
        BlockPos pond = ill.stage.middle.offset(0, 0, 30);
        ill.stage.level.setBlockAndUpdate(pond, Blocks.WATER.defaultBlockState());
        ill.carries(player);
        boolean[] runs = {true};
        ill.stage.each(() -> player.setKnownMovement(runs[0] ? new Vec3(0.3, 0, 0) : Vec3.ZERO));
        ill.stage.when(() -> ill.stage.patient.hot() > 0.6, () -> {
            helper.assertTrue(heard(player).contains("fever.wayfarer.slower"), "the dragon hears nothing");
            runs[0] = false;
            player.setPos(Vec3.atBottomCenterOf(pond.offset(2, 1, 0)));
            ill.stage.when(() -> ill.stage.patient.hot() < 0.2, () -> {
                runs[0] = true;
                player.setPos(ill.stage.at(0, 0));
                ill.stage.when(() -> !ill.onBack(player), () -> {
                    helper.assertTrue(ill.stage.patient.stage() == Patient.Stage.LIES && heard(player).contains("fever.wayfarer.stop") && ill.stage.patient.drops() == 1, "the child puts up with everything");
                    Person child = ill.stage.person(Who.SICK_CHILD);
                    Fever.greet(child, player);
                    helper.assertFalse(ill.onBack(player), "it is carried on at once");
                    ill.stage.when(() -> ill.stage.patient.hot() < 0.5, () -> {
                        Talks.stop(ill.stage.person(Who.SICK_CHILD));
                        Fever.greet(ill.stage.person(Who.SICK_CHILD), player);
                        helper.assertTrue(ill.onBack(player), "it lies there for good");
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "fever_waits", timeoutTicks = LONG)
    public static void theChildWaitsWhereItWasPutDownWhateverHappensToWhoCarriedIt(GameTestHelper helper) {
        Ill ill = new Ill(helper, Stage.AFTERNOON);
        ServerPlayer player = ill.player(ill.home);
        ServerPlayer friend = ill.stage.player("Berta", ill.stage.at(6, 6), 0);
        ill.carries(player);
        ill.stage.when(() -> ill.onBack(player), () -> {
            player.setPos(ill.stage.at(5, 5));
            ill.stage.after(40, () -> {
                player.setHealth(1);
                player.hurt(player.damageSources().magic(), 40);
                ill.stage.after(30, () -> {
                    Person child = ill.stage.person(Who.SICK_CHILD);
                    helper.assertTrue(ill.stage.patient.stage() == Patient.Stage.LIES && child != null && child.position().distanceTo(ill.stage.at(5, 5)) < 3, "the child is gone with the dead");
                    Fever.greet(child, friend);
                    helper.assertTrue(ill.onBack(friend), "the friend cannot carry on");
                    friend.connection.disconnect(Component.literal("gone"));
                    ill.stage.after(30, () -> {
                        helper.assertTrue(ill.stage.patient.stage() == Patient.Stage.LIES && ill.stage.near(Person.class).stream().filter(person -> person.who() == Who.SICK_CHILD).count() == 1, "the child left the game");
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "fever_far", timeoutTicks = SHORT)
    public static void theChildComesAlongHoweverFarWhoCarriesItIsTaken(GameTestHelper helper) {
        Ill ill = new Ill(helper, Stage.AFTERNOON);
        ServerPlayer player = ill.player(ill.home);
        ill.carries(player);
        ill.stage.when(() -> ill.onBack(player), () -> {
            jumps(player, ill.stage.at(0, 0).add(4096, 0, 0));
            ill.stage.when(() -> ill.stage.level.isPositionEntityTicking(player.blockPosition()), () -> ill.stage.after(20, () -> {
                jumps(player, ill.stage.at(0, 0).add(8192, 0, 0));
                ill.stage.after(40, () -> {
                    helper.assertTrue(ill.onBack(player) && Fever.ill(player).orElseThrow().position().distanceTo(player.position()) < 3, "the child is left behind");
                    helper.succeed();
                });
            }));
        });
    }

    private static void jumps(ServerPlayer player, Vec3 to) {
        player.setPos(to);
        player.serverLevel().getChunkSource().move(player);
    }

    @GameTest(template = "empty", batch = "fever_refused", timeoutTicks = LONG)
    public static void ifNobodyCarriesItTheHouseIsEmptyAndTheyAreAtTheHealersLater(GameTestHelper helper) {
        Ill ill = new Ill(helper, Stage.AFTERNOON);
        ServerPlayer player = ill.player(ill.home);
        ill.greets(player, Who.MOTHER);
        ill.says(player, ASK + "no");
        ill.stage.when(() -> ill.stage.patient.stage() == Patient.Stage.REFUSED, () -> {
            player.setPos(ill.stage.at(0, 60));
            ill.stage.level.setDayTime(Level.TICKS_PER_DAY + Stage.AFTERNOON);
            ill.stage.when(() -> ill.stage.person(Who.MOTHER) == null && ill.stage.person(Who.SICK_CHILD) == null, () -> {
                player.setPos(Vec3.atBottomCenterOf(ill.home.above()));
                ill.stage.when(() -> heard(player).contains("fever.wayfarer.empty"), () -> {
                    ill.stage.level.setDayTime(Level.TICKS_PER_DAY * 3L + Stage.AFTERNOON);
                    player.setPos(Vec3.atBottomCenterOf(ill.healers.offset(0, 1, -9)));
                    ill.greets(player, Who.MOTHER);
                    ill.stage.when(() -> heard(player).contains("fever.wayfarer.mother.three"), () -> {
                        helper.assertTrue(count(player, Things.REMEDY.get()) == 0 && !ill.stage.patient.learned(), "the remedy comes all the same");
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "fever_place", timeoutTicks = SHORT)
    public static void theHealerLivesADaysWalkAwayAndElsewhereWhereNoHouseFits(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        int far = Balance.get().fever().healerBlocks();
        List<Trip.Station> first = Way.lonely(stage.level, stage.middle, far, List.of()).join();
        helper.assertFalse(first.isEmpty(), "there is no room for a healer");
        double away = Math.sqrt(first.getFirst().at().distToCenterSqr(Vec3.atCenterOf(stage.middle).with(Direction.Axis.Y, first.getFirst().at().getY())));
        helper.assertTrue(Math.abs(away - far) < 200, "the healer lives " + away + " blocks away");
        List<Trip.Station> second = Way.lonely(stage.level, stage.middle, far, List.of(first.getFirst().at())).join();
        helper.assertTrue(second.isEmpty() || !second.getFirst().at().equals(first.getFirst().at()), "a place that was refused is offered again");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "circle_runes", timeoutTicks = SHORT)
    public static void atNightOnlyTheRunesOfShardsThatAreLeftGlowAndInTheMiddleTheDragonKnowsThePlace(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        Way.build(stage.level, stage.trip, Trip.Kind.CIRCLE, new Trip.Station(stage.middle, Direction.NORTH, false));
        BlockPos middle = stage.trip.station(Trip.Kind.CIRCLE).orElseThrow().at();
        stage.forest.take();
        ServerPlayer player = stage.player("Ansel", stage.at(6, 0), 0);
        List<BlockPos> runes = BlockPos.betweenClosedStream(middle.offset(-12, 0, -12), middle.offset(12, 12, 12)).filter(at -> stage.level.getBlockState(at).is(Things.RUNE_STONE.get())).map(BlockPos::immutable).toList();
        helper.assertTrue(runes.size() == 8 && runes.stream().map(at -> stage.level.getBlockState(at).getValue(RuneStoneBlock.RUNE)).distinct().count() == 8, "there are not eight stones");
        stage.after(40, () -> {
            helper.assertTrue(runes.stream().noneMatch(at -> stage.level.getBlockState(at).getValue(RuneStoneBlock.LIT)), "they glow by day");
            helper.assertFalse(StoneCircle.inMiddle(player), "the needle turns outside the ninth place");
            stage.desert.settle(stage.middle.offset(900, 0, 0));
            stage.level.setDayTime(Stage.NIGHT);
        });
        stage.when(() -> runes.stream().anyMatch(at -> stage.level.getBlockState(at).getValue(RuneStoneBlock.LIT)), () -> {
            helper.assertTrue(runes.stream().filter(at -> stage.level.getBlockState(at).getValue(RuneStoneBlock.RUNE) == RuneStoneBlock.Rune.FOREST).noneMatch(at -> stage.level.getBlockState(at).getValue(RuneStoneBlock.LIT)), "a shard that is done still glows");
            player.setPos(Vec3.atBottomCenterOf(middle.above()));
            helper.assertTrue(StoneCircle.inMiddle(player), "the needle keeps still in the ninth place");
            stage.after(60, () -> {
                helper.assertFalse(heard(player).contains("circle.wayfarer.where"), "it knows the place before the truth");
                stage.truth.know();
                stage.when(() -> heard(player).contains("circle.wayfarer.know"), helper::succeed);
            });
        });
    }

    @GameTest(template = "empty", batch = "circle_glass", timeoutTicks = SHORT)
    public static void throughThePieceOfGlassTheBeamsShowInTheRain(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), -90);
        stage.level.setRainLevel(1);
        List<Beams.Beam> beams = List.of(new Beams.Beam("desert", stage.middle.offset(3000, 0, 0), 0x3A8DFF));
        helper.assertTrue(Compasses.sight(player, beams).isEmpty(), "the rain hides nothing");
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Things.BEAM_GLASS_ITEM.get()));
        helper.assertTrue(Compasses.sight(player, beams).isPresent(), "the glass shows nothing");
        stage.level.setDayTime(Stage.AFTERNOON);
        helper.assertTrue(Compasses.sight(player, beams).isEmpty(), "beams stand by day");
        helper.succeed();
    }
}
