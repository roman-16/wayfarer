package io.github.roman16.wayfarer.trip;

import static io.github.roman16.wayfarer.trip.Stage.AFTERNOON;
import static io.github.roman16.wayfarer.trip.Stage.NIGHT;
import static io.github.roman16.wayfarer.trip.Stage.count;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.region.LateRegion;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.walk.DragonMaskItem;
import io.github.roman16.wayfarer.walk.OldWolf;
import io.github.roman16.wayfarer.walk.Raven;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class WalkTests {
    private static final int EVENING = 12000;
    private static final int LONG = 6000;
    private static final int SHORT = 1200;

    private WalkTests() {}

    @GameTest(template = "empty", batch = "two_beams")
    public static void everyPlayerWalksToTheBeamTheirCompassKeeps(GameTestHelper helper) {
        Stage stage = new Stage(helper, NIGHT);
        stage.desert.settle(stage.middle.offset(0, 0, 3000));
        helper.assertTrue(Beams.open(stage.level.getServer()).stream().map(Beams.Beam::id).toList().equals(List.of("desert", "forest")), "not both beams stand");
        ServerPlayer player = stage.player("Ansel", stage.at(0, 3), Direction.SOUTH.toYRot());
        BlockPos nearest = Beams.goal(player).orElseThrow();
        helper.assertTrue(nearest.getX() > stage.middle.getX() + 1000, "without a compass the nearest beam does not count");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COMPASS));
        Compasses.use(new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND));
        helper.assertTrue(Beams.goal(player).orElseThrow().getZ() > stage.middle.getZ() + 2000, "the compass keeps " + player.getMainHandItem().get(Things.BEARING.get()) + " and the walk goes to " + Beams.goal(player));
        stage.desert.take();
        helper.assertTrue(Beams.open(stage.level.getServer()).size() == 1 && Beams.goal(player).orElseThrow().equals(nearest), "a shard that is done is still walked to");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "first_lights")
    public static void theFirstEveningNamesEveryLightThatRises(GameTestHelper helper) {
        new Stage(helper, NIGHT);
        String line = Component.translatable("trip.wayfarer.rises").getString();
        List<Region> first = Regions.all(helper.getLevel().getServer()).stream().filter(region -> !(region instanceof LateRegion)).toList();
        first.forEach(region -> {
            String colour = Component.translatable("beam.wayfarer." + region.id()).getString().replace("the ", "").replace(" beam", "");
            helper.assertTrue(line.contains(colour), "\"" + line + "\" leaves out " + colour);
        });
        helper.assertTrue(first.size() == 5 && line.contains("five lights"), first.size() + " lights rise, and it says: " + line);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "walks")
    public static void whatWasMissedOnTheWalksBeforeComesFirst(GameTestHelper helper) {
        helper.assertTrue(Trip.Kind.onWalk(0, false).equals(List.of(Trip.Kind.TOWER, Trip.Kind.BRIDGE, Trip.Kind.GRAVE)), "the first walk has " + Trip.Kind.onWalk(0, false));
        helper.assertTrue(Trip.Kind.onWalk(1, false).containsAll(Trip.Kind.onWalk(0, false)) && !Trip.Kind.onWalk(1, false).contains(Trip.Kind.KING), "the second walk has " + Trip.Kind.onWalk(1, false));
        List<Trip.Kind> third = Trip.Kind.onWalk(2, false);
        helper.assertTrue(third.subList(0, 5).equals(Trip.Kind.onWalk(1, false)) && third.subList(5, 7).equals(List.of(Trip.Kind.KING, Trip.Kind.MEADOW)), "the third walk has " + third);
        List<Trip.Kind> fourth = Trip.Kind.onWalk(3, false);
        helper.assertTrue(fourth.subList(0, 7).equals(third) && fourth.subList(7, 10).equals(List.of(Trip.Kind.CELLAR, Trip.Kind.DRAWING, Trip.Kind.ARCHER)), "the fourth walk has " + fourth);
        List<Trip.Kind> fifth = Trip.Kind.onWalk(4, false);
        helper.assertTrue(fifth.subList(0, 10).equals(fourth) && fifth.subList(10, 13).equals(List.of(Trip.Kind.AGREEMENT, Trip.Kind.GIANT, Trip.Kind.FRIEND)), "the fifth walk has " + fifth);
        List<Trip.Kind> sixth = Trip.Kind.onWalk(5, false);
        helper.assertTrue(sixth.subList(0, 13).equals(fifth) && sixth.subList(13, 15).equals(List.of(Trip.Kind.SMITHY, Trip.Kind.VILLAGE)), "the sixth walk has " + sixth);
        List<Trip.Kind> eighth = Trip.Kind.onWalk(7, false);
        helper.assertTrue(eighth.containsAll(List.of(Trip.Kind.FEVER, Trip.Kind.CIRCLE)) && !eighth.contains(Trip.Kind.HEALER) && !Trip.Kind.onWalk(6, false).contains(Trip.Kind.FEVER), "the eighth walk has " + eighth);
        helper.assertTrue(Trip.Kind.onWalk(3, true).getFirst() == Trip.Kind.EMBERS, "who has read the book does not meet the stranger next");
        helper.succeed();
    }

    private static Stage players(GameTestHelper helper) {
        Stage stage = new Stage(helper, EVENING);
        Players.raise(stage.level, stage.station(Trip.Kind.STAGE, Direction.SOUTH));
        return stage;
    }

    private static void act(Stage stage, ServerPlayer player, String answer) {
        stage.when(() -> offered(player).contains(answer), () -> stage.after(2, () -> Talks.answer(player, offered(player).indexOf(answer))));
    }

    private static Vec3 boards(Stage stage) {
        return Vec3.atBottomCenterOf(Players.stage(stage.trip.station(Trip.Kind.STAGE).orElseThrow()).atY(stage.middle.getY() + 2));
    }

    @GameTest(template = "empty", batch = "players", timeoutTicks = LONG)
    public static void whoPlaysTheDragonKeepsTheMaskAndTheShowIsPlayedOnce(GameTestHelper helper) {
        Stage stage = players(helper);
        ServerPlayer player = stage.player("Ansel", boards(stage).add(0, 0, -4), 0);
        ServerPlayer friend = stage.player("Berta", boards(stage).add(2, 0, -4), 0);
        act(stage, player, "bard.wayfarer.ask.try");
        stage.when(() -> player.getItemBySlot(EquipmentSlot.HEAD).is(Things.DRAGON_MASK.get()) || friend.getItemBySlot(EquipmentSlot.HEAD).is(Things.DRAGON_MASK.get()), () -> {
            player.setPos(boards(stage));
            friend.setPos(boards(stage).add(1, 0, 0));
        });
        act(stage, player, "play.wayfarer.ask.roar");
        act(stage, player, "play.wayfarer.ask.count");
        act(stage, player, "play.wayfarer.ask.fall");
        stage.when(() -> stage.trip.said("players.played"), () -> {
            helper.assertTrue(heard(friend).stream().anyMatch(line -> line.startsWith("bard.wayfarer.part")), "the friend gets no part");
            helper.assertTrue(heard(player).contains("bard.wayfarer.clapped"), "nobody claps");
            stage.level.setDayTime(EVENING + 24000);
            int offers = (int) heard(player).stream().filter("bard.wayfarer.roar"::equals).count();
            stage.after(300, () -> {
                helper.assertTrue(heard(player).stream().filter("bard.wayfarer.roar"::equals).count() == offers, "they look for a dragon again after the show");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "players_left", timeoutTicks = LONG)
    public static void whoWalksOffInTheMiddleCanPlayTheNextEvening(GameTestHelper helper) {
        Stage stage = players(helper);
        ServerPlayer player = stage.player("Ansel", boards(stage).add(0, 0, -4), 0);
        act(stage, player, "bard.wayfarer.ask.try");
        stage.when(() -> player.getItemBySlot(EquipmentSlot.HEAD).is(Things.DRAGON_MASK.get()), () -> player.setPos(boards(stage)));
        stage.when(() -> offered(player).contains("play.wayfarer.ask.roar"), () -> {
            player.setPos(boards(stage).add(0, 0, -60));
            stage.after(60, () -> {
                stage.level.setDayTime(EVENING + 24000);
                player.setPos(boards(stage).add(0, 0, -4));
                stage.until(() -> helper.assertTrue(offered(player).contains("bard.wayfarer.ask.try"), "they do not ask again"));
            });
        });
    }

    @GameTest(template = "empty", batch = "mask", timeoutTicks = SHORT)
    public static void theMaskFrightensEnemiesAndThenRests(GameTestHelper helper) {
        Stage stage = new Stage(helper, NIGHT);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        Zombie zombie = Works.spawn(stage.level, EntityType.ZOMBIE, stage.at(9, 0), 0, made -> {});
        zombie.setTarget(player);
        stage.after(40, () -> {
            DragonMaskItem.roar(player);
            helper.assertTrue(zombie.getTarget() == player, "a bare head frightens the zombie");
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Things.DRAGON_MASK.get()));
            player.getInventory().setItem(player.getInventory().selected, ItemStack.EMPTY);
            DragonMaskItem.roar(player);
            zombie.setTarget(player);
            helper.assertTrue(zombie.getTarget() == null, "the zombie still dares to attack");
            helper.assertFalse(DragonMaskItem.ready(player), "the mask needs no rest");
            double near = zombie.distanceTo(player);
            stage.after(60, () -> helper.assertTrue(zombie.distanceTo(player) > near + 4, "the zombie stays where it is"));
        });
        stage.after(40 + Balance.get().mask().fearTicks() + 20, () -> {
            zombie.setTarget(player);
            helper.assertTrue(zombie.getTarget() == player, "the fear never ends");
            helper.succeed();
        });
    }

    private static OldWolf wolf(Stage stage, Vec3 at) {
        return Works.spawn(stage.level, Things.OLD_WOLF.get(), at, 0, wolf -> wolf.hunt(1));
    }

    @GameTest(template = "empty", batch = "wolf_faced", timeoutTicks = SHORT)
    public static void theOldWolfHesitatesWhileItIsFaced(GameTestHelper helper) {
        Stage stage = new Stage(helper, NIGHT);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        OldWolf wolf = wolf(stage, stage.at(0, 14));
        stage.each(() -> player.setYHeadRot(Compasses.yaw(player.position(), wolf.position())));
        stage.after(900, () -> {
            helper.assertTrue(player.getHealth() == player.getMaxHealth(), "it bites who keeps facing it");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "wolf_behind", timeoutTicks = SHORT)
    public static void theOldWolfBitesFromBehindAndLeavesItsFangOnce(GameTestHelper helper) {
        Stage stage = new Stage(helper, NIGHT);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        OldWolf wolf = wolf(stage, stage.at(0, -14));
        stage.each(() -> player.setYHeadRot(Compasses.yaw(player.position(), wolf.position()) + 180));
        stage.when(() -> player.getHealth() < player.getMaxHealth(), () -> {
            wolf.kill();
            wolf(stage, stage.at(8, -14)).kill();
            stage.after(40, () -> {
                long fangs = stage.near(ItemEntity.class).stream().filter(item -> item.getItem().is(Things.WOLF_FANG.get())).count() + count(player, Things.WOLF_FANG.get());
                helper.assertTrue(fangs == 1, fangs + " fangs, not one");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "raven", timeoutTicks = LONG)
    public static void theRavenComesAlongAndThereIsOnlyOne(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        Raven raven = Works.spawn(stage.level, Things.RAVEN.get(), stage.at(3, 0).add(0, 3, 0), 0, Raven::perch);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        stage.when(() -> stage.trip.said("raven"), () -> {
            helper.assertTrue(heard(player).contains("raven.wayfarer.looking"), "it comes along without its sentence");
            raven.hurt(player.damageSources().playerAttack(player), 100);
            helper.assertTrue(raven.isAlive(), "the raven can be killed");
            Works.spawn(stage.level, Things.RAVEN.get(), stage.at(20, 0), 0, second -> {});
            player.setPos(stage.at(90, 0));
            stage.until(() -> {
                List<Raven> ravens = stage.near(Raven.class);
                helper.assertTrue(ravens.size() == 1, ravens.size() + " ravens fly");
                helper.assertTrue(ravens.getFirst().distanceTo(player) < 40, "it does not follow over 90 blocks");
            });
        });
    }

    @GameTest(template = "empty", batch = "stronger")
    public static void everyShardCarriedMakesEnemiesStronger(GameTestHelper helper) {
        Stage stage = new Stage(helper, NIGHT);
        float usual = Works.spawn(stage.level, EntityType.ZOMBIE, stage.at(3, 0), 0, made -> {}).getHealth();
        stage.forest.take();
        stage.desert.take();
        Zombie strong = Works.spawn(stage.level, EntityType.ZOMBIE, stage.at(5, 0), 0, made -> {});
        float wanted = usual * (1 + 2 * (float) Balance.get().trip().strongerPerShard());
        helper.assertTrue(Math.abs(strong.getHealth() - wanted) < 0.01, "a zombie has " + strong.getHealth() + " health with two shards, not " + wanted);
        stage.desert.leave(NIGHT);
        float one = Works.spawn(stage.level, EntityType.ZOMBIE, stage.at(7, 0), 0, made -> {}).getHealth();
        helper.assertTrue(one < strong.getHealth(), "a shard left behind counts as carried");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "voice_walk", timeoutTicks = LONG)
    public static void theVoiceWaitsTenMinutesBetweenTwoSentences(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        stage.trip.say("fell");
        stage.after(100, () -> {
            helper.assertFalse(heard(player).contains("walk.wayfarer.fell"), "it speaks before the first shard");
            stage.trip.say(Company.FIRST);
            stage.trip.speaks(stage.level.getGameTime() - Balance.get().talk().walkTicks());
        });
        stage.when(() -> heard(player).contains("walk.wayfarer.fell"), () -> {
            Works.spawn(stage.level, EntityType.VILLAGER, stage.at(6, 0), 0, made -> {});
            stage.after(400, () -> {
                helper.assertFalse(heard(player).contains("walk.wayfarer.people"), "it speaks again after 20 seconds");
                stage.trip.speaks(stage.level.getGameTime() - Balance.get().talk().walkTicks());
                stage.until(() -> helper.assertTrue(heard(player).contains("walk.wayfarer.people"), "it never speaks again"));
            });
        });
    }

    @GameTest(template = "empty", batch = "voice_waits", timeoutTicks = LONG)
    public static void theVoiceLetsOthersFinishBeforeItsFirstWords(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        Person singer = Works.spawn(stage.level, Things.PERSON.get(), stage.at(3, 0), 0, person -> person.who(Person.Who.SINGER));
        stage.trip.say(Company.gift(stage.forest));
        Talks.start(Talk.with(singer).say(Voice.SINGER, "after.wayfarer.never").say(Voice.OLD_SINGER, "after.wayfarer.done"));
        stage.forest.take();
        stage.forest.give();
        stage.when(() -> heard(player).contains("after.wayfarer.done"), () -> helper.assertFalse(heard(player).contains("voice.wayfarer.one"), "the voice talks over somebody"));
        stage.until(() -> helper.assertTrue(heard(player).contains("after.wayfarer.done") && heard(player).contains("voice.wayfarer.one"), "the voice never speaks"));
    }

    @GameTest(template = "empty", batch = "voice_leave", timeoutTicks = LONG)
    public static void aShardThatWasSeenCanBeLeftAtAnyFire(GameTestHelper helper) {
        Stage stage = new Stage(helper, NIGHT);
        stage.desert.settle(stage.middle.offset(0, 0, 3000));
        BlockPos fire = stage.middle.above();
        stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        ServerPlayer player = stage.player("Ansel", stage.at(2, 0), 0);
        stage.forest.take();
        stage.forest.give();
        stage.trip.say(Company.gift(stage.forest));
        stage.trip.say(Company.FIRST);
        stage.when(() -> !offered(player).isEmpty(), () -> {
            helper.assertFalse(offered(player).contains("voice.wayfarer.ask.leave.desert"), "a shard nobody has seen can be left");
            stage.desert.seeShard();
            Talks.answer(player, 0);
        });
        act(stage, player, "voice.wayfarer.ask.leave.desert");
        stage.until(() -> helper.assertTrue(stage.desert.shard() == Region.Shard.LEFT, "the shard is not left"));
    }
}
