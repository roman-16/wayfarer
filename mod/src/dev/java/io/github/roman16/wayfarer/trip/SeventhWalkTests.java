package io.github.roman16.wayfarer.trip;

import static io.github.roman16.wayfarer.trip.Stage.count;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.burned.BurnedTown.Houses;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Cottages.Cottage;
import io.github.roman16.wayfarer.walk.Sister;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class SeventhWalkTests {
    private static final int LONG = 6000;
    private static final int SHORT = 1200;

    private SeventhWalkTests() {}

    private static Trip.Station street(Stage stage) {
        Way.build(stage.level, stage.trip, Trip.Kind.COUNT, stage.hill());
        return stage.trip.station(Trip.Kind.COUNT).orElseThrow();
    }

    private static void says(Stage stage, ServerPlayer player, List<String> keys) {
        if (!keys.isEmpty()) {
            stage.when(() -> offered(player).contains(keys.getFirst()), () -> stage.after(2, () -> {
                Talks.answer(player, offered(player).indexOf(keys.getFirst()));
                stage.after(2, () -> says(stage, player, keys.subList(1, keys.size())));
            }));
        }
    }

    @GameTest(template = "empty", batch = "count_street", timeoutTicks = SHORT)
    public static void elevenDoorsHaveANumberAndWhereTheSeventhWasIsAHole(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        Trip.Station station = street(stage);
        List<Integer> numbers = new ArrayList<>();
        BlockPos.betweenClosedStream(station.at().offset(-60, -6, -24), station.at().offset(60, 12, 24)).forEach(at -> {
            if (stage.level.getBlockEntity(at) instanceof SignBlockEntity sign) {
                String line = sign.getFrontText().getMessage(1, false).getString();
                if (line.chars().allMatch(Character::isDigit) && !line.isEmpty()) {
                    numbers.add(Integer.parseInt(line));
                }
            }
        });
        helper.assertTrue(numbers.stream().sorted().toList().equals(IntStream.rangeClosed(1, 12).filter(number -> number != Doors.MISSING).boxed().toList()), "the numbers are " + numbers.stream().sorted().toList());
        BlockPos hole = Doors.hole(station);
        helper.assertTrue(stage.level.isEmptyBlock(hole) && stage.level.isEmptyBlock(hole.below(10)) && stage.level.getBlockState(hole.below(16)).is(Things.NOTHING.get()), "nothing is missing");
        Cottage his = Doors.his(stage.level, station);
        helper.assertTrue(stage.level.getBlockState(his.bed()).getBlock() instanceof BedBlock && Walkable.reaches(stage.level, station.at().above(), his.chest(), 40, 1.8), "nobody gets to his chest");
        helper.assertTrue(stage.level.getBlockEntity(his.chest()) instanceof ChestBlockEntity chest && !chest.getItem(13).isEmpty(), "his old lists are gone");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "count_vines", timeoutTicks = SHORT)
    public static void noVineHangsFromNothingWhereATreeStood(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        BlockPos leaf = stage.middle.above(12);
        stage.level.setBlock(leaf, Blocks.OAK_LEAVES.defaultBlockState(), Works.FLAGS);
        stage.level.setBlock(leaf.east(), Blocks.OAK_LEAVES.defaultBlockState(), Works.FLAGS);
        for (int down = 1; down <= 6; down++) {
            stage.level.setBlock(leaf.below(down), Blocks.VINE.defaultBlockState().setValue(VineBlock.EAST, true), Works.FLAGS);
        }
        Works.prune(stage.level, new BoundingBox(stage.middle).inflatedBy(16));
        helper.assertTrue(IntStream.rangeClosed(0, 6).allMatch(down -> stage.level.isEmptyBlock(leaf.below(down))), "a vine hangs from nothing");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "count_name", timeoutTicks = LONG)
    public static void whoSaysHerNameGetsTheListAndAWrongOneCostsNothing(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        Trip.Station station = street(stage);
        ServerPlayer player = stage.player("Ansel", Vec3.atBottomCenterOf(station.at().above()), 0);
        String ask = "count.wayfarer.ask.";
        stage.when(() -> heard(player).contains("count.wayfarer.yesterday") && offered(player).contains(ask + "who"), () -> {
            helper.assertFalse(offered(player).contains(ask + "name"), "the player knows her name already");
            stage.trip.say(Counting.READ);
            says(stage, player, List.of(ask + "who", ask + "name", ask + "name.marta", ask + "name", ask + "name.marlies"));
        });
        stage.when(() -> heard(player).contains("count.wayfarer.wrong.marta"), () -> helper.assertTrue(count(player, Things.COUNTING_LIST.get()) == 0, "a wrong name will do"));
        stage.when(() -> count(player, Things.COUNTING_LIST.get()) == 1, () -> {
            List<String> names = CountingListItem.entries(player).stream().map(entry -> entry.getSiblings().getFirst().getContents().toString()).toList();
            helper.assertTrue(names.stream().anyMatch(name -> name.contains("marlies")) && names.stream().anyMatch(name -> name.contains("counting_man")) && names.stream().noneMatch(name -> name.contains("librarian")), "the list knows " + names);
            Person man = stage.person(Who.COUNTING_MAN);
            stage.after(200, () -> {
                player.setPos(man.position().add(1, 0, 0));
                Counting.greet(man, player);
                stage.when(() -> heard(player).contains("count.wayfarer.twelve") || heard(player).contains("count.wayfarer.laughs"), helper::succeed);
            });
        });
    }

    @GameTest(template = "empty", batch = "count_dragon", timeoutTicks = SHORT)
    public static void onceTheTruthIsKnownTheDragonIsAfraidOfTheHole(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        BlockPos hole = stage.meadow();
        ServerPlayer player = stage.player("Ansel", Vec3.atBottomCenterOf(hole.offset(10, 1, 0)), 0);
        stage.after(60, () -> {
            helper.assertFalse(heard(player).contains("hole.wayfarer.where"), "it speaks of it before the truth");
            stage.truth.know();
            says(stage, player, List.of("hole.wayfarer.ask.missing"));
        });
        stage.when(() -> heard(player).contains("hole.wayfarer.please"), helper::succeed);
    }

    private record Two(Sister shield, Sister blades) {}

    private static Two sisters(Stage stage) {
        Sister shield = Works.spawn(stage.level, Things.SISTER.get(), stage.at(0, 0), 0, sister -> sister.stands(Sister.Role.SHIELD, stage.middle.above(), Direction.SOUTH, 1));
        Sister blades = Works.spawn(stage.level, Things.SISTER.get(), stage.at(3, 0), 0, sister -> {
            sister.stands(Sister.Role.BLADES, stage.middle.above().offset(3, 0, 0), Direction.SOUTH, 1);
            sister.pairs(shield);
        });
        return new Two(shield, blades);
    }

    private static float hurts(LivingEntity struck, ServerPlayer player, float amount) {
        float before = struck.getHealth();
        struck.invulnerableTime = 0;
        struck.hurt(player.damageSources().playerAttack(player), amount);
        return before - struck.getHealth();
    }

    @GameTest(template = "empty", batch = "sisters_apart", timeoutTicks = SHORT)
    public static void togetherTheyCoverEachOtherAndApartABladeCounts(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        Two two = sisters(stage);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 5), 180);
        ServerPlayer friend = stage.player("Berta", stage.at(0, -3), 0);
        two.shield().challenged(player);
        helper.assertTrue(hurts(two.shield(), player, 8) == 0 && two.shield().fights() && two.blades().fights(), "the shield lets a blow through, or only one of them fights");
        helper.assertTrue(hurts(two.shield(), friend, 8) == 8, "her back is covered too");
        helper.assertTrue(Math.abs(hurts(two.blades(), player, 8) - 8 * Balance.get().sisters().covered()) < 0.01, "her sister does not cover her");
        two.blades().setPos(stage.at(14, 0));
        helper.assertTrue(hurts(two.blades(), player, 8) == 8, "she is covered from afar");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "sisters_beaten", timeoutTicks = LONG)
    public static void whoBeatsBothGetsTheirBladesAndNobodyDies(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        Two two = sisters(stage);
        ServerPlayer player = stage.player("Ansel", stage.at(8, 8), 180);
        player.setInvulnerable(true);
        two.shield().challenged(player);
        two.blades().setPos(stage.at(14, 0));
        hurts(two.blades(), player, 500);
        helper.assertTrue(two.blades().beaten() && two.blades().isAlive() && !two.shield().beaten() && count(player, Things.SHORT_BLADE.get()) == 0, "one blow ends it all");
        helper.assertTrue(hurts(two.blades(), player, 500) == 0, "whoever sits down is still struck");
        two.shield().setYRot(180);
        player.setPos(stage.at(0, 4));
        hurts(two.shield(), player, 500);
        stage.when(() -> count(player, Things.SHORT_BLADE.get()) == 2, () -> stage.after(40, () -> {
            helper.assertTrue(two.shield().isAlive() && two.blades().isAlive() && !two.shield().fights() && !two.blades().beaten(), "they do not get up again");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.LONGSWORD.get()));
            stage.after(100, () -> {
                helper.assertFalse(two.shield().fights(), "they fight again");
                helper.succeed();
            });
        }));
    }

    @GameTest(template = "empty", batch = "sisters_run", timeoutTicks = LONG)
    public static void theyWarnFightAndLetWhoeverRunsFarEnoughGo(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        Two two = sisters(stage);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 5), 180);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.LONGSWORD.get()));
        stage.when(() -> heard(player).contains("sisters.wayfarer.warns"), () -> helper.assertFalse(two.shield().fights(), "they strike without a word"));
        stage.when(() -> player.getHealth() < player.getMaxHealth(), () -> {
            hurts(two.blades(), player, 10);
            player.setPos(stage.at(0, 80));
            stage.when(() -> !two.shield().fights() && !two.blades().fights() && two.blades().getHealth() == two.blades().getMaxHealth() && two.blades().position().distanceTo(stage.at(3, 0)) < 2, helper::succeed);
        });
    }

    @GameTest(template = "empty", batch = "sisters_gate", timeoutTicks = SHORT)
    public static void whoCutsTheRopeDropsThePortcullisAndItRisesAgain(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        Way.build(stage.level, stage.trip, Trip.Kind.SISTERS, stage.hill());
        Trip.Station station = stage.trip.station(Trip.Kind.SISTERS).orElseThrow();
        helper.assertTrue(stage.near(Sister.class).size() == 2 && !TollGate.shut(stage.level, station), "the gate is shut, or not both are there");
        BlockPos rope = TollGate.rope(TollGate.frame(station), 1);
        helper.assertTrue(Walkable.reaches(stage.level, TollGate.frame(station).at(0, 1, 9), TollGate.frame(station).at(0, 1, -9), 20, 1), "the gate cannot be walked through, only to " + Walkable.nearest(stage.level, TollGate.frame(station).at(0, 1, 9), TollGate.frame(station).at(0, 1, -9), 20).subtract(station.at()).toShortString());
        ServerPlayer player = stage.player("Ansel", Vec3.atBottomCenterOf(TollGate.frame(station).at(0, 1, 2)), 180);
        stage.level.getBlockState(rope).attack(stage.level, rope, player);
        stage.when(() -> TollGate.shut(stage.level, station), () -> {
            helper.assertTrue(IntStream.rangeClosed(-1, 1).allMatch(right -> stage.level.getBlockState(TollGate.frame(station).at(right, 1, 0)).is(Blocks.IRON_BARS) && stage.level.getBlockState(TollGate.frame(station).at(right, 2, 0)).is(Blocks.IRON_BARS)), "there is a gap beside the bars");
            stage.when(() -> !TollGate.shut(stage.level, station) && stage.level.getBlockState(rope).is(Things.TAUT_ROPE.get()), helper::succeed);
        });
    }

    @GameTest(template = "empty", batch = "blades", timeoutTicks = SHORT)
    public static void oneBladeCatchesABlowAndTheNextStrikeHitsThreeTimesAsHard(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        Husk husk = Works.spawn(stage.level, EntityType.HUSK, stage.at(0, 2), 180, target -> {
            target.setNoAi(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            target.setHealth(200);
        });
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.SHORT_BLADE.get()));
        player.gameMode.useItem(player, stage.level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        player.gameMode.useItem(player, stage.level, player.getOffhandItem(), InteractionHand.OFF_HAND);
        helper.assertFalse(player.isUsingItem(), "one blade is enough to catch a blow");
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Things.SHORT_BLADE.get()));
        float plain = hurts(husk, player, 6);
        stage.after(70, () -> player.gameMode.useItem(player, stage.level, player.getOffhandItem(), InteractionHand.OFF_HAND));
        stage.after(80, () -> {
            player.hurt(stage.level.damageSources().mobAttack(husk), 8);
            helper.assertTrue(player.getHealth() == player.getMaxHealth() && !player.isUsingItem(), "the blade does not catch it: " + player.getHealth());
            float answer = hurts(husk, player, 6);
            float after = hurts(husk, player, 6);
            helper.assertTrue(Math.abs(answer - plain * Balance.get().blades().answer()) < 0.5f && Math.abs(after - plain) < 0.5f, "plain " + plain + ", after a catch " + answer + ", after that " + after);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "nest", timeoutTicks = SHORT)
    public static void theNestIsClimbedOnFootAndItsBowlNeverEmpties(GameTestHelper helper) {
        for (Direction facing : List.of(Direction.EAST, Direction.NORTH)) {
            Stage stage = new Stage(helper, Stage.AFTERNOON);
            Way.build(stage.level, stage.trip, Trip.Kind.NEST, new Trip.Station(stage.middle, facing, false));
            Trip.Station station = stage.trip.station(Trip.Kind.NEST).orElseThrow();
            BlockPos egg = Nest.open(station);
            helper.assertTrue(stage.level.getBlockState(egg).is(Things.OPEN_EGG.get()), "no egg is open");
            helper.assertTrue(Walkable.reaches(stage.level, BlockPos.containing(stage.at(0, 20)), egg, 40, 1.8), "nobody gets up to the nest when it looks " + facing + ", only to " + Walkable.nearest(stage.level, BlockPos.containing(stage.at(0, 20)), egg, 40).subtract(station.at()).toShortString());
            if (facing == Direction.NORTH) {
                ServerPlayer player = stage.player("Ansel", Vec3.atBottomCenterOf(egg.above()), 0);
                Nest.reaches(player, egg);
                Nest.reaches(player, egg);
                helper.assertTrue(count(player, Things.SHELL_BOWL.get()) == 1, "there are " + count(player, Things.SHELL_BOWL.get()) + " bowls");
                player.getFoodData().setFoodLevel(4);
                ItemStack bowl = player.getInventory().getItem(player.getInventory().findSlotMatchingItem(new ItemStack(Things.SHELL_BOWL.get())));
                ItemStack left = bowl.finishUsingItem(stage.level, player);
                helper.assertTrue(left.is(Things.SHELL_BOWL.get()) && left.getCount() == 1 && player.getFoodData().getFoodLevel() == 10, "the soup runs out, or does not fill");
                helper.succeed();
            }
        }
    }

    @GameTest(template = "empty", batch = "truth_honest", timeoutTicks = LONG)
    public static void afterTheTruthItGetsANameAndStopsPretending(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        stage.trip.say(Company.FIRST);
        stage.truth.know();
        stage.burned.tell(Houses.TWENTY, 0);
        BlockPos fire = stage.middle.above();
        stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        ServerPlayer player = stage.player("Ansel", stage.at(2, 0), 0);
        says(stage, player, List.of("dragon.wayfarer.ask.name", "dragon.wayfarer.ask.call.grumble", "dragon.wayfarer.ask.lied", "dragon.wayfarer.ask.enough"));
        stage.when(() -> heard(player).contains("dragon.wayfarer.enough"), () -> {
            helper.assertTrue(Stage.key(stage.truth.name()).equals("voice.wayfarer.dragon.grumble") && heard(player).contains("dragon.wayfarer.lied.more"), "it is called " + stage.truth.name());
            stage.snow.seeShard();
            stage.when(() -> heard(player).contains("voice.wayfarer.argues.snow.honest"), helper::succeed);
        });
    }

    @GameTest(template = "empty", batch = "truth_moves", timeoutTicks = SHORT)
    public static void theListFollowsWhoeverMovesAndForgetsNobodyWhoLeaves(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        Person woman = Works.spawn(stage.level, Things.PERSON.get(), stage.at(3, 0), 0, person -> person.who(Who.NEIGHBOUR));
        Counting.greet(woman, player);
        stage.when(() -> stage.acquaintances.met().containsKey("neighbour"), () -> {
            woman.setPos(stage.at(60, 0));
            stage.when(() -> stage.acquaintances.met().get("neighbour").filter(at -> at.closerThan(woman.blockPosition(), 2)).isPresent(), () -> {
                woman.leave(new Vec3(1, 0, 0), true);
                helper.assertTrue(stage.acquaintances.met().get("neighbour").equals(Optional.empty()), "the list still says where she was");
                helper.succeed();
            });
        });
    }
}
