package io.github.roman16.wayfarer.trip;

import static io.github.roman16.wayfarer.trip.Stage.AFTERNOON;
import static io.github.roman16.wayfarer.trip.Stage.APART;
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
import io.github.roman16.wayfarer.dragon.PassingDragon;
import io.github.roman16.wayfarer.dragon.Scorch;
import io.github.roman16.wayfarer.people.Knight;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Rider;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class TripTests {
    private static final int LONG = 6000;
    private static final int SHORT = 1200;
    private static final double STRIDE = 0.2;

    private TripTests() {}

    private static Stage tower(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        Tower.raise(stage.level, stage.station(Trip.Kind.TOWER, Direction.EAST));
        return stage;
    }

    private static Knight knight(Stage stage) {
        BlockPos home = stage.middle.above();
        return Works.spawn(stage.level, Things.KNIGHT.get(), Vec3.atBottomCenterOf(home), Direction.WEST.toYRot(), knight -> knight.guard(home, Direction.WEST));
    }

    @GameTest(template = "empty", batch = "beam")
    public static void theBeamStandsOnlyAtNightAndNeverInRain(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        helper.assertTrue(Beams.strength(stage.level) == 0, "a beam stands by day");
        stage.level.setDayTime(NIGHT);
        helper.assertTrue(Beams.strength(stage.level) == 1, "no beam stands at night");
        stage.level.setRainLevel(1);
        helper.assertTrue(Beams.strength(stage.level) == 0, "a beam stands in the rain");
        stage.level.setRainLevel(0);
        helper.assertTrue(Beams.open(stage.level.getServer()).size() == 1, "the forest's shard has no beam");
        stage.forest.take();
        helper.assertTrue(Beams.open(stage.level.getServer()).isEmpty(), "the beam of a taken shard still stands");
        helper.succeed();
    }

    private static Compasses.Bearing use(ServerPlayer player) {
        Compasses.use(new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND));
        return player.getMainHandItem().get(Things.BEARING.get());
    }

    @GameTest(template = "empty", batch = "compass")
    public static void theCompassKeepsTheDirectionOfTheBeamLookedAt(GameTestHelper helper) {
        Stage stage = new Stage(helper, NIGHT);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 3), Direction.WEST.toYRot());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COMPASS));
        helper.assertTrue(use(player) == null, "the compass was set with the beam behind the player");
        player.setYRot(Direction.EAST.toYRot());
        stage.level.setDayTime(AFTERNOON);
        helper.assertTrue(use(player) == null, "the compass was set by day");
        stage.level.setDayTime(NIGHT);
        stage.level.setRainLevel(1);
        helper.assertTrue(use(player) == null, "the compass was set in the rain");
        stage.level.setRainLevel(0);
        List<BlockPos> room = BlockPos.betweenClosedStream(player.blockPosition().offset(-1, 0, -1), player.blockPosition().offset(1, 2, 1))
                .filter(at -> !at.equals(player.blockPosition()) && !at.equals(player.blockPosition().above())).map(BlockPos::immutable).toList();
        room.forEach(at -> stage.level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState()));
        helper.assertTrue(use(player) == null, "the compass was set in a closed room");
        room.forEach(at -> stage.level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState()));
        stage.level.setBlockAndUpdate(player.blockPosition().above(4), Blocks.OAK_LEAVES.defaultBlockState());
        Compasses.Bearing bearing = use(player);
        helper.assertTrue(bearing != null && Math.abs(bearing.yaw() - Direction.EAST.toYRot() + 360) % 360 < 1, "the compass took " + bearing + ", not the beam in the east");
        player.teleportTo(stage.level, player.getX(), player.getY(), player.getZ() + 64, 0, 0);
        stage.level.setDayTime(AFTERNOON);
        use(player);
        helper.assertTrue(bearing.equals(player.getMainHandItem().get(Things.BEARING.get())), "a click without a beam in sight changed the compass");
        stage.forest.take();
        stage.until(() -> helper.assertTrue(!player.getMainHandItem().has(Things.BEARING.get()), "the compass still points at a beam that went out"));
    }

    @GameTest(template = "empty", batch = "campfire", timeoutTicks = SHORT)
    public static void whoDiesWakesAtTheirOwnLastFire(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        BlockPos fire = stage.middle.offset(40, 1, 0);
        stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        ServerPlayer rested = stage.player("Ansel", Vec3.atBottomCenterOf(fire.offset(2, 0, 0)), 0);
        ServerPlayer other = stage.player("Berta", stage.at(0, 3), 0);
        stage.after(100, () -> {
            helper.assertTrue(stage.trip.fire(rested.getUUID()).filter(fire::equals).isPresent(), "sitting at a fire did not make it the last one");
            helper.assertFalse(stage.trip.fire(other.getUUID()).filter(fire::equals).isPresent(), "a fire someone else sat at became the last one");
            stage.level.setBlockAndUpdate(fire, Blocks.AIR.defaultBlockState());
            rested.teleportTo(stage.level, rested.getX() + 60, rested.getY(), rested.getZ(), 0, 0);
            rested.kill();
            stage.players.remove(rested);
            ServerPlayer woken = stage.level.getServer().getPlayerList().respawn(rested, false, Entity.RemovalReason.KILLED);
            helper.assertTrue(woken.position().closerThan(Vec3.atBottomCenterOf(fire), 3), "the dead woke at " + woken.position() + ", not where the fire burned");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "kindling")
    public static void whoLightsAColdFireWakesThere(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        BlockPos fire = stage.middle.offset(4, 1, 0);
        stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        ServerPlayer player = stage.player("Ansel", stage.at(2, 0), Direction.EAST.toYRot());
        ItemStack flint = new ItemStack(Items.FLINT_AND_STEEL);
        player.setItemInHand(InteractionHand.MAIN_HAND, flint);
        flint.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(fire), Direction.UP, fire, false)));
        helper.assertTrue(CampfireBlock.isLitCampfire(stage.level.getBlockState(fire)), "the fire did not catch");
        helper.assertTrue(stage.trip.fire(player.getUUID()).filter(fire::equals).isPresent(), "lighting a cold fire did not make it the last one");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "joining")
    public static void whoJoinsLaterStandsBesideAFriendAndGetsTheKitOnce(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        ServerPlayer first = Pretend.player(stage.level.getServer(), stage.named("Ansel"));
        helper.assertTrue(first.position().closerThan(stage.at(0, 0), 8), "the first player stands at " + first.position() + ", not by the fire");
        helper.assertTrue(stage.level.getDayTime() == Balance.get().trip().beginTick(), "the first player ever comes at " + stage.level.getDayTime() + ", not in the evening");
        first.setPos(first.getX(), first.getY() + 40, first.getZ());
        first.setOnGround(false);
        ServerPlayer third = Pretend.player(stage.level.getServer(), stage.named("Carl"));
        helper.assertTrue(third.getY() == stage.middle.getY() + 1, "who joins a friend in the air stands at " + third.position());
        first.setPos(first.getX(), first.getY() - 40, first.getZ());
        first.setOnGround(true);
        first.teleportTo(stage.level, first.getX() + 100, first.getY(), first.getZ(), 0, 0);
        ServerPlayer late = Pretend.player(stage.level.getServer(), stage.named("Berta"));
        helper.assertTrue(late.position().closerThan(first.position(), 2), "the late one stands at " + late.position() + ", away from their friend");
        helper.assertTrue(count(late, Items.COMPASS) == 1, "the late one has no compass");
        helper.assertTrue(stage.trip.fire(late.getUUID()).filter(stage.trip.begin()::equals).isPresent(), "the late one has no fire to wake at");
        late.teleportTo(stage.level, first.getX() + 60, first.getY(), first.getZ(), 0, 0);
        late.connection.disconnect(Component.literal("gone for a while"));
        stage.after(5, () -> {
            ServerPlayer back = Pretend.player(stage.level.getServer(), stage.named("Berta"));
            helper.assertFalse(back.position().closerThan(first.position(), 30), "one who comes back was moved");
            helper.assertTrue(count(back, Items.COMPASS) == 1, "one who comes back got " + count(back, Items.COMPASS) + " compasses");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "saving")
    public static void aTripSurvivesSaving(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 3), 0);
        stage.trip.meet(player.getUUID());
        stage.trip.fire(player.getUUID(), stage.middle);
        stage.trip.hunt(Trip.Hunt.FIGHTING);
        stage.trip.dragonFlies();
        stage.trip.evening(Trip.Evening.DEAD);
        stage.trip.say("stranger.who");
        stage.trip.quiet(stage.middle, 7, 9);
        stage.trip.tellBeam();
        stage.forest.take();
        stage.trip.station(Trip.Kind.BRIDGE, new Trip.Station(stage.middle, Direction.SOUTH, false));
        CompoundTag saved = stage.trip.save(new CompoundTag(), stage.level.registryAccess());
        CompoundTag again = Trip.load(saved, stage.level.registryAccess()).save(new CompoundTag(), stage.level.registryAccess());
        helper.assertTrue(saved.equals(again), "saved " + saved + " and read back " + again);
        helper.succeed();
    }

    private static Person stranger(Stage stage) {
        Person person = Works.spawn(stage.level, Things.PERSON.get(), stage.at(0, 0), 0, made -> {
            made.who(Person.Who.STRANGER);
            made.posture(Person.Posture.SITTING);
        });
        stage.trip.begin(stage.middle.offset(4, 1, 0));
        Evenings.speak(person);
        return person;
    }

    @GameTest(template = "empty", batch = "stranger", timeoutTicks = LONG)
    public static void theFirstAnswerCountsForEveryoneAtTheFire(GameTestHelper helper) {
        Stage stage = new Stage(helper, NIGHT);
        stranger(stage);
        ServerPlayer one = stage.player("Ansel", stage.at(3, 0), Direction.WEST.toYRot());
        ServerPlayer two = stage.player("Berta", stage.at(-3, 0), Direction.EAST.toYRot());
        AtomicBoolean answered = new AtomicBoolean();
        stage.each(() -> {
            if (!answered.get() && offered(one).size() == 3) {
                helper.assertTrue(offered(two).equals(offered(one)), "two at one fire are asked different things");
                answered.set(true);
                Talks.answer(two, 1);
                Talks.answer(one, 0);
            }
        });
        stage.until(() -> {
            helper.assertTrue(heard(one).contains("stranger.wayfarer.way"), "the first answer did not count");
            helper.assertFalse(heard(one).contains("stranger.wayfarer.who"), "the second answer counted too");
            helper.assertTrue(heard(one).contains("stranger.wayfarer.ask.way"), "nobody is told what their friend answered");
            helper.assertTrue(offered(one).equals(List.of("stranger.wayfarer.ask.who", "stranger.wayfarer.ask.night")), "the question asked stays among the answers: " + offered(one));
        });
    }

    @GameTest(template = "empty", batch = "stranger_talk", timeoutTicks = LONG)
    public static void aTalkWaitsWhileNobodyIsNear(GameTestHelper helper) {
        Stage stage = new Stage(helper, NIGHT);
        Person person = Works.spawn(stage.level, Things.PERSON.get(), stage.at(0, 0), 0, made -> made.who(Person.Who.DESERTER));
        ServerPlayer player = stage.player("Ansel", stage.at(100, 0), Direction.WEST.toYRot());
        Talks.start(Talk.with(person).say(Voice.STRANGER, "stranger.wayfarer.fire").say(Voice.STRANGER, "stranger.wayfarer.animals"));
        stage.after(400, () -> {
            helper.assertTrue(heard(player).isEmpty() && Talks.about(person), "a talk went on without anyone to hear it");
            player.teleportTo(stage.level, stage.at(3, 0).x, stage.at(3, 0).y, stage.at(3, 0).z, 0, 0);
            stage.until(() -> helper.assertTrue(heard(player).contains("stranger.wayfarer.animals"), "the talk did not go on"));
        });
    }

    @GameTest(template = "empty", batch = "stranger_attacked", timeoutTicks = SHORT)
    public static void theStrangerRunsWhenAttacked(GameTestHelper helper) {
        Stage stage = new Stage(helper, NIGHT);
        Person person = stranger(stage);
        ServerPlayer player = stage.player("Ansel", stage.at(2, 0), Direction.WEST.toYRot());
        person.hurt(stage.level.damageSources().playerAttack(player), 100);
        helper.assertTrue(person.isAlive() && person.leaving(), "the stranger does not run");
        stage.until(() -> helper.assertTrue(person.isRemoved() || person.distanceTo(player) > 30, "the stranger is still " + person.distanceTo(player) + " blocks away"));
    }

    @GameTest(template = "empty", batch = "stranger_morning", timeoutTicks = SHORT)
    public static void theStrangerIsGoneInTheMorning(GameTestHelper helper) {
        Stage stage = new Stage(helper, NIGHT);
        Person person = stranger(stage);
        stage.player("Ansel", stage.at(2, 0), Direction.WEST.toYRot());
        stage.after(20, () -> {
            helper.assertFalse(person.leaving(), "the stranger leaves at night");
            stage.level.setDayTime(24000);
            stage.until(() -> helper.assertTrue(person.isRemoved(), "the stranger is still there in the morning"));
        });
    }

    @GameTest(template = "empty", batch = "tower_no", timeoutTicks = LONG)
    public static void sayingNoSavesTheManAndGivesHisHorseOnce(GameTestHelper helper) {
        Stage stage = tower(helper);
        ServerPlayer one = stage.player("Ansel", stage.at(-18, 0), Direction.EAST.toYRot());
        ServerPlayer two = stage.player("Berta", stage.at(-18, 2), Direction.EAST.toYRot());
        stage.each(() -> Talks.answer(one, 0));
        stage.until(() -> {
            helper.assertTrue(stage.trip.hunt() == Trip.Hunt.OVER, "the hunt is " + stage.trip.hunt());
            helper.assertTrue(stage.near(Rider.class).isEmpty(), "riders are still near");
            helper.assertTrue(heard(two).contains("deserter.wayfarer.eye"), "the friend did not hear what the riders want");
            List<Horse> given = stage.near(Horse.class).stream().filter(horse -> horse.getOwnerUUID() != null).toList();
            helper.assertTrue(given.size() == 1, given.size() + " horses were given");
            one.interactOn(given.getFirst(), InteractionHand.MAIN_HAND);
            helper.assertTrue(one.getVehicle() == given.getFirst(), "the horse he gave cannot be ridden");
            helper.assertTrue(count(one, Items.EMERALD) == 0, "a no was paid for");
        });
    }

    @GameTest(template = "empty", batch = "tower_told", timeoutTicks = LONG)
    public static void telltalesArePaidAndTheManIsTaken(GameTestHelper helper) {
        Stage stage = tower(helper);
        ServerPlayer player = stage.player("Ansel", stage.at(-18, 0), Direction.EAST.toYRot());
        stage.each(() -> Talks.answer(player, 1));
        stage.until(() -> {
            helper.assertTrue(count(player, Items.EMERALD) == Balance.get().riders().emeralds(), "the riders paid " + count(player, Items.EMERALD) + " emeralds");
            helper.assertTrue(stage.person(Person.Who.DESERTER) == null, "the man is still there");
            helper.assertTrue(stage.near(Rider.class).isEmpty(), "riders are still near");
            helper.assertTrue(stage.near(Horse.class).isEmpty(), "his horse was left behind");
        });
    }

    @GameTest(template = "empty", batch = "tower_fight", timeoutTicks = LONG)
    public static void theRidersCanBeFoughtOff(GameTestHelper helper) {
        Stage stage = tower(helper);
        ServerPlayer player = stage.player("Ansel", stage.at(-18, 0), Direction.EAST.toYRot());
        AtomicBoolean hurt = new AtomicBoolean();
        stage.each(() -> {
            Talks.answer(player, 2);
            if (player.getHealth() < player.getMaxHealth() && !hurt.getAndSet(true)) {
                stage.near(Rider.class).forEach(rider -> rider.hurt(stage.level.damageSources().playerAttack(player), 100));
            }
        });
        stage.until(() -> {
            helper.assertTrue(hurt.get(), "the riders did not fight");
            helper.assertTrue(stage.trip.hunt() == Trip.Hunt.OVER, "the hunt is " + stage.trip.hunt());
            helper.assertTrue(heard(player).contains("deserter.wayfarer.thanks"), "the man did not thank the player");
        });
    }

    @GameTest(template = "empty", batch = "tower_dead", timeoutTicks = LONG)
    public static void aManWhoDiedInTheFightStaysDead(GameTestHelper helper) {
        Stage stage = tower(helper);
        ServerPlayer player = stage.player("Ansel", stage.at(-18, 0), Direction.EAST.toYRot());
        stage.each(() -> {
            Talks.answer(player, 2);
            if (stage.trip.hunt() == Trip.Hunt.FIGHTING && stage.person(Person.Who.DESERTER) != null) {
                stage.person(Person.Who.DESERTER).kill();
                stage.near(Rider.class).forEach(rider -> rider.hurt(stage.level.damageSources().playerAttack(player), 100));
            }
        });
        stage.until(() -> {
            helper.assertTrue(stage.trip.hunt() == Trip.Hunt.OVER, "the hunt is " + stage.trip.hunt());
            helper.assertFalse(heard(player).contains("deserter.wayfarer.thanks"), "a dead man said thanks");
            helper.assertTrue(stage.person(Person.Who.DESERTER) == null, "the dead man stands again");
        });
    }

    @GameTest(template = "empty", batch = "tower_past", timeoutTicks = LONG)
    public static void theManWaitsForWhoWalksPastAndTheQuestionOutlivesAReload(GameTestHelper helper) {
        Stage stage = tower(helper);
        ServerPlayer player = stage.player("Ansel", stage.at(-60, 0), Direction.EAST.toYRot());
        stage.after(200, () -> {
            helper.assertTrue(stage.trip.hunt() == Trip.Hunt.WAITING && stage.person(Person.Who.DESERTER) != null, "the scene began without the player");
            player.teleportTo(stage.level, stage.at(-18, 0).x, stage.at(-18, 0).y, stage.at(-18, 0).z, Direction.EAST.toYRot(), 0);
            AtomicBoolean reloaded = new AtomicBoolean();
            stage.each(() -> {
                if (offered(player).size() != 3) {
                    return;
                }
                if (reloaded.getAndSet(true)) {
                    Talks.answer(player, 0);
                } else {
                    Talks.silence();
                    Pretend.told(player).clear();
                }
            });
            stage.until(() -> helper.assertTrue(stage.trip.hunt() == Trip.Hunt.OVER, "the hunt is " + stage.trip.hunt()));
        });
    }

    @GameTest(template = "empty", batch = "tower_above", timeoutTicks = LONG)
    public static void theRidersAskWhoStandsAboveThem(GameTestHelper helper) {
        Stage stage = tower(helper);
        BlockPos rock = stage.middle.offset(-18, 13, 0);
        BlockPos.betweenClosed(rock.offset(-1, -12, -1), rock.offset(1, 0, 1)).forEach(at -> stage.level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState()));
        ServerPlayer player = stage.player("Ansel", Vec3.atBottomCenterOf(rock.above()), Direction.EAST.toYRot());
        stage.until(() -> helper.assertTrue(offered(player).size() == 3, "nobody asks the player on the rock"));
    }

    @GameTest(template = "empty", batch = "tower_struck", timeoutTicks = LONG)
    public static void strikingARiderEndsTheQuestion(GameTestHelper helper) {
        Stage stage = tower(helper);
        ServerPlayer player = stage.player("Ansel", stage.at(-18, 0), Direction.EAST.toYRot());
        stage.when(() -> offered(player).size() == 3, () -> {
            stage.near(Rider.class).getFirst().hurt(stage.level.damageSources().playerAttack(player), 1);
            helper.assertTrue(offered(player).isEmpty(), "the question still stands after a blow");
            Talks.answer(player, 1);
            stage.after(20, () -> {
                helper.assertTrue(stage.trip.hunt() == Trip.Hunt.FIGHTING, "an answer in the fight made it " + stage.trip.hunt());
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "tower_turncoat", timeoutTicks = LONG)
    public static void nobodyThanksWhoBetrayedHim(GameTestHelper helper) {
        Stage stage = tower(helper);
        ServerPlayer player = stage.player("Ansel", stage.at(-18, 0), Direction.EAST.toYRot());
        stage.each(() -> Talks.answer(player, 1));
        stage.when(() -> stage.trip.hunt() == Trip.Hunt.BETRAYED, () -> stage.near(Rider.class).forEach(rider -> rider.hurt(stage.level.damageSources().playerAttack(player), 100)));
        stage.until(() -> {
            helper.assertTrue(stage.trip.hunt() == Trip.Hunt.OVER && stage.person(Person.Who.DESERTER) == null, "the hunt is " + stage.trip.hunt() + " and the man still there");
            helper.assertFalse(heard(player).contains("deserter.wayfarer.thanks"), "the betrayed man said thanks");
            helper.assertTrue(count(player, Items.EMERALD) == 0, "dead riders paid");
        });
    }

    @GameTest(template = "empty", batch = "tower_reload", timeoutTicks = SHORT)
    public static void ridersWhoAreNotLoadedAreNotDead(GameTestHelper helper) {
        Stage stage = tower(helper);
        stage.player("Ansel", stage.at(-18, 0), Direction.EAST.toYRot());
        UUID rider = UUID.randomUUID();
        stage.trip.riderComes(rider);
        stage.trip.hunt(Trip.Hunt.ASKING);
        stage.after(100, () -> {
            helper.assertTrue(stage.trip.hunt() == Trip.Hunt.ASKING, "a rider who is not loaded counts as dead: " + stage.trip.hunt());
            stage.trip.hunt(Trip.Hunt.COMING);
            stage.after(100, () -> {
                helper.assertTrue(stage.near(Rider.class).isEmpty(), "a second set of riders came");
                stage.trip.hunt(Trip.Hunt.FIGHTING);
                stage.trip.riderGone(rider);
                stage.after(5, () -> {
                    helper.assertTrue(stage.trip.hunt() == Trip.Hunt.SAVED, "the last rider is gone and the hunt is " + stage.trip.hunt());
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "tower_horse", timeoutTicks = SHORT)
    public static void hisHorseCannotBeTaken(GameTestHelper helper) {
        Stage stage = tower(helper);
        ServerPlayer player = stage.player("Ansel", stage.at(-40, 0), Direction.EAST.toYRot());
        PlayerInteractEvent.EntityInteract click = new PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, stage.near(Horse.class).getFirst());
        Scenes.takeHorse(click);
        helper.assertTrue(click.isCanceled(), "his horse can be ridden away before he gives it");
        helper.succeed();
    }

    private static void step(ServerPlayer player, Vec3 along) {
        Vec3 to = player.position().add(along.multiply(1, 0, 1).normalize().scale(STRIDE));
        player.setPos(to.x, to.y, to.z);
    }

    @GameTest(template = "empty", batch = "knight_answers", timeoutTicks = LONG)
    public static void everyMoveOfTheKnightHasItsAnswer(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        Knight knight = knight(stage);
        ServerPlayer player = stage.player("Ansel", stage.at(-3, 0), Direction.EAST.toYRot());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        Set<Knight.Stance> seen = EnumSet.noneOf(Knight.Stance.class);
        Deque<Knight.Stance> last = new ArrayDeque<>(List.of(Knight.Stance.READY));
        stage.each(() -> {
            Knight.Stance stance = knight.stance();
            Vec3 off = player.position().subtract(knight.position());
            player.setYRot(Compasses.yaw(player.position(), knight.position()));
            player.setXRot(0);
            switch (stance) {
                case SWEEP -> step(player, off);
                case OVERHEAD -> step(player, new Vec3(-off.z, 0, off.x));
                case THRUST -> {
                    if (!player.isUsingItem()) {
                        player.startUsingItem(InteractionHand.OFF_HAND);
                    }
                }
                default -> {
                    player.stopUsingItem();
                    if (stance == Knight.Stance.READY && last.getLast() != Knight.Stance.READY) {
                        Vec3 back = knight.position().add(off.multiply(1, 0, 1).normalize().scale(3));
                        player.setPos(back.x, player.getY(), back.z);
                    }
                }
            }
            if (stance != last.getLast()) {
                last.add(stance);
                seen.add(stance);
            }
            helper.assertTrue(player.getHealth() == player.getMaxHealth(), "the player answered every move and was hurt by " + last);
        });
        stage.until(() -> helper.assertTrue(last.size() > 24 && seen.containsAll(Set.of(Knight.Stance.SWEPT, Knight.Stance.STRUCK, Knight.Stance.STAGGERED)), "only " + last + " so far"));
    }

    @GameTest(template = "empty", batch = "knight_waits", timeoutTicks = SHORT)
    public static void theKnightWaitsForADrawnSwordAndHurtsWhoStandsStill(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        Knight knight = knight(stage);
        ServerPlayer player = stage.player("Ansel", stage.at(-3, 0), Direction.EAST.toYRot());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD));
        stage.after(200, () -> {
            helper.assertTrue(knight.stance() == Knight.Stance.READY && player.getHealth() == player.getMaxHealth(), "the knight fights someone with bread in hand");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            stage.until(() -> helper.assertTrue(player.getHealth() < player.getMaxHealth(), "the knight does not strike"));
        });
    }

    @GameTest(template = "empty", batch = "knight_flight", timeoutTicks = LONG)
    public static void theKnightGoesBackAndHealsWhenThePlayerFlees(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        Knight knight = knight(stage);
        ServerPlayer player = stage.player("Ansel", stage.at(-12, 0), Direction.EAST.toYRot());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        knight.hurt(stage.level.damageSources().playerAttack(player), 60);
        stage.after(60, () -> {
            helper.assertTrue(knight.distanceTo(player) < 11, "the knight did not come");
            player.teleportTo(stage.level, player.getX() - 60, player.getY(), player.getZ(), 0, 0);
            stage.until(() -> {
                helper.assertTrue(knight.position().closerThan(stage.at(0, 0), 1.5), "the knight stands at " + knight.position());
                helper.assertTrue(knight.getHealth() == knight.getMaxHealth(), "the knight has " + knight.getHealth());
            });
        });
    }

    @GameTest(template = "empty", batch = "knight_water", timeoutTicks = SHORT)
    public static void whoSwimsIsLetPast(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        Knight knight = knight(stage);
        for (int dx = -8; dx <= -4; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                stage.level.setBlockAndUpdate(stage.middle.offset(dx, 0, dz), Blocks.WATER.defaultBlockState());
            }
        }
        ServerPlayer player = stage.player("Ansel", stage.at(-6, 0).add(0, -0.9, 0), Direction.EAST.toYRot());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        stage.after(20, () -> {
            helper.assertTrue(player.isInWater(), "the player does not swim");
            knight.hurt(stage.level.damageSources().playerAttack(player), 1);
            knight.hurt(stage.level.damageSources().arrow(new Arrow(EntityType.ARROW, stage.level), player), 10);
            helper.assertTrue(knight.getHealth() == knight.getMaxHealth(), "the knight can be shot from the water");
            stage.after(200, () -> {
                helper.assertTrue(player.getHealth() == player.getMaxHealth() && knight.position().closerThan(stage.at(0, 0), 1.5), "the knight went after a swimmer");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "knight_friends", timeoutTicks = SHORT)
    public static void theKnightIsStrongerAgainstFriendsAndLeavesOneSword(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        Knight knight = knight(stage);
        stage.player("Ansel", stage.at(-5, 0), Direction.EAST.toYRot()).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        stage.player("Berta", stage.at(-5, 2), Direction.EAST.toYRot());
        Balance.Knight balance = Balance.get().knight();
        stage.after(10, () -> {
            helper.assertTrue(knight.getMaxHealth() == balance.health() + balance.healthPerPlayer(), "against two the knight has " + knight.getMaxHealth());
            knight.hurt(stage.level.damageSources().playerAttack(stage.players.getFirst()), 10000);
            stage.after(30, () -> {
                int swords = stage.near(ItemEntity.class).stream().mapToInt(item -> item.getItem().is(Things.LONGSWORD.get()) ? 1 : 0).sum()
                        + stage.players.stream().mapToInt(player -> count(player, Things.LONGSWORD.get())).sum();
                helper.assertTrue(swords == 1, "the knight left " + swords + " longswords");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "longsword", timeoutTicks = SHORT)
    public static void theLongswordHitsEveryoneInFrontButNoFriend(GameTestHelper helper) {
        Stage stage = new Stage(helper, NIGHT);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), Direction.EAST.toYRot());
        ServerPlayer friend = stage.player("Berta", stage.at(2, -1.2), Direction.WEST.toYRot());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.LONGSWORD.get()));
        List<Zombie> before = List.of(zombie(stage, 2, 0), zombie(stage, 1.6, 1.4), zombie(stage, 2.6, 0.8));
        Zombie behind = zombie(stage, -2, 0);
        Horse pet = Works.spawn(stage.level, EntityType.HORSE, stage.at(2.4, -0.6), 0, horse -> horse.setTamed(true));
        stage.after(40, () -> {
            float health = friend.getHealth();
            player.attack(before.getFirst());
            helper.assertTrue(before.stream().allMatch(zombie -> zombie.getHealth() < zombie.getMaxHealth()), "the swing missed someone in front");
            helper.assertTrue(behind.getHealth() == behind.getMaxHealth(), "the swing hit someone behind");
            helper.assertTrue(friend.getHealth() == health, "the swing hit a friend");
            helper.assertTrue(pet.getHealth() == pet.getMaxHealth(), "the swing hit a friend's horse");
            helper.succeed();
        });
    }

    private static Zombie zombie(Stage stage, double x, double z) {
        return Works.spawn(stage.level, EntityType.ZOMBIE, stage.at(x, z), 0, zombie -> {
            zombie.setNoAi(true);
            zombie.setPersistenceRequired();
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            zombie.setHealth(100);
            zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        });
    }

    @GameTest(template = "empty", batch = "dragon_burns", timeoutTicks = SHORT)
    public static void theDragonBurnsWhoItSeesAndNothingBuilt(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        ServerPlayer open = stage.player("Ansel", stage.at(0, 0), 0);
        ServerPlayer quick = stage.player("Doran", stage.at(-3, 0), 0);
        ServerPlayer hidden = stage.player("Berta", stage.at(0, 16), 0);
        ServerPlayer scaled = stage.player("Carl", stage.at(3, 0), 0);
        scaled.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Things.DRAGON_SCALE.get()));
        BlockState planks = Blocks.OAK_PLANKS.defaultBlockState();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                stage.level.setBlockAndUpdate(stage.middle.offset(dx, 4, 16 + dz), planks);
                stage.level.setBlockAndUpdate(stage.middle.offset(dx + 5, 1, dz), planks);
            }
        }
        AtomicInteger scorches = new AtomicInteger();
        stage.when(() -> !stage.level.canSeeSky(hidden.blockPosition().above()), () -> {
            PassingDragon.fly(stage.level, open.position(), new Vec3(1, 0, 0), () -> {});
            stage.when(() -> quick.getHealth() < quick.getMaxHealth() - 2, () -> quick.teleportTo(stage.level, quick.getX(), quick.getY(), quick.getZ() - 24, 0, 0));
            stage.each(() -> scorches.set(Math.max(scorches.get(), stage.near(Scorch.class).size())));
            stage.after(500, () -> {
                helper.assertTrue(scorches.get() > 0, "the dragon burned nothing");
                helper.assertFalse(open.isAlive(), "who stayed in the fire lives, with " + open.getHealth());
                helper.assertTrue(quick.isAlive(), "who ran out of the fire died");
                helper.assertTrue(stage.near(ItemEntity.class).stream().allMatch(item -> item.getAge() == Short.MIN_VALUE), "what the dead carried vanishes");
                helper.assertTrue(hidden.getHealth() == hidden.getMaxHealth(), "who stood under a roof was burned");
                helper.assertTrue(scaled.getHealth() == scaled.getMaxHealth(), "the scale did not keep the fire off");
                helper.assertTrue(stage.near(PassingDragon.class).isEmpty() && stage.near(Scorch.class).isEmpty(), "the dragon or its fire is still there");
                for (int dx = -2; dx <= 2; dx++) {
                    helper.assertTrue(stage.level.getBlockState(stage.middle.offset(dx, 4, 16)).equals(planks) && stage.level.getBlockState(stage.middle.offset(dx + 5, 1, 0)).equals(planks),
                            "the dragon burned what was built");
                }
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "dragon_comes", timeoutTicks = LONG)
    public static void theDragonComesOnceAndOnlyByDay(GameTestHelper helper) {
        Stage stage = new Stage(helper, NIGHT);
        stage.trip.begin(stage.middle.offset(-APART * 8, 1, 0));
        stage.player("Ansel", stage.at(0, 0), 0);
        stage.after(300, () -> {
            helper.assertFalse(stage.trip.dragonFlown(), "the dragon came at night");
            stage.level.setDayTime(AFTERNOON);
            stage.after(45, () -> stage.level.setBlockAndUpdate(stage.middle.above(4), Blocks.STONE.defaultBlockState()));
            stage.after(400, () -> {
                helper.assertTrue(stage.trip.dragonFlown(), "the dragon does not come for who hides when the animals run");
                Set<Integer> dragons = new HashSet<>();
                stage.each(() -> stage.near(PassingDragon.class).forEach(dragon -> dragons.add(dragon.getId())));
                stage.after(1500, () -> {
                    helper.assertTrue(dragons.size() <= 1, "the dragon came again");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "voice_fight", timeoutTicks = SHORT)
    public static void theVoiceLeavesWhoeverFightsAloneAndGoesOnAfterwards(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        stage.trip.say(Company.FIRST);
        BlockPos fire = stage.middle.above();
        stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        ServerPlayer player = stage.player("Ansel", stage.at(2, 0), 0);
        Husk husk = Works.spawn(stage.level, EntityType.HUSK, stage.at(20, 0), 0, foe -> foe.setNoAi(true));
        stage.when(() -> !offered(player).isEmpty(), () -> {
            List<String> asked = offered(player);
            player.setLastHurtMob(husk);
            stage.after(60, () -> {
                helper.assertTrue(offered(player).isEmpty(), "the answers lie on the keys in a fight");
                stage.when(() -> offered(player).equals(asked), helper::succeed);
            });
        });
    }

    @GameTest(template = "empty", batch = "regions_named", timeoutTicks = SHORT)
    public static void everyRegionHasItsWords(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        List<String> missing = Regions.all(stage.level.getServer()).stream().flatMap(region -> Stream.of("beam.wayfarer.", "gift.wayfarer.", "list.wayfarer.place.", "voice.wayfarer.argues.", "voice.wayfarer.ask.leave.").map(line -> line + region.id()))
                .filter(key -> !Language.getInstance().has(key)).toList();
        helper.assertTrue(missing.isEmpty(), "nothing is written for " + missing);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "dragon_greets", timeoutTicks = LONG)
    public static void onceTheTruthIsKnownItFliesOverEveryFewDaysAndBurnsNobody(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        stage.trip.begin(stage.middle.offset(-APART * 8, 1, 0));
        stage.trip.dragonFlies();
        stage.truth.know();
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        stage.each(() -> helper.assertTrue(stage.near(Scorch.class).isEmpty(), "it burns whoever it knows"));
        stage.when(() -> heard(player).contains("dragon.wayfarer.passed"), () -> {
            long days = Balance.get().dragon().passesDays() * (long) Level.TICKS_PER_DAY;
            helper.assertTrue(player.getHealth() == player.getMaxHealth() && stage.trip.passesAgain() > stage.level.getGameTime() + days - 20, "it hurts, or comes again at once");
            stage.when(() -> stage.near(PassingDragon.class).isEmpty(), () -> stage.after(400, () -> {
                helper.assertTrue(stage.near(PassingDragon.class).isEmpty(), "it comes again on the same day");
                helper.succeed();
            }));
        });
    }

    @GameTest(template = "empty", batch = "bridge", timeoutTicks = SHORT)
    public static void theBridgeCrossesWaterOnDryLandToo(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        Bridge.raise(stage.level, stage.station(Trip.Kind.BRIDGE, Direction.EAST));
        helper.assertTrue(stage.near(Knight.class).size() == 1, "nobody guards the bridge");
        Knight knight = stage.near(Knight.class).getFirst();
        BlockPos home = knight.blockPosition();
        helper.assertTrue(walks(stage.level, stage.middle.offset(-16, 1, 0), stage.middle.offset(16, 1, 0)), "the bridge cannot be walked over");
        boolean water = false;
        for (int down = 1; down < 8; down++) {
            water |= !stage.level.getFluidState(home.below(down)).isEmpty();
        }
        helper.assertTrue(water, "no water runs under the bridge");
        helper.assertTrue(BlockPos.betweenClosedStream(stage.middle.offset(-24, 0, -8), stage.middle.offset(24, 4, 8)).anyMatch(at -> stage.level.getBlockState(at).is(Blocks.CAMPFIRE)), "no smoke shows the bridge from afar");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "bridge_uneven", timeoutTicks = SHORT)
    public static void theBridgeCanBeClimbedFromTheLowerBank(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        for (BlockPos at : BlockPos.betweenClosed(stage.middle.offset(7, 1, -60), stage.middle.offset(40, 2, 60))) {
            stage.level.setBlock(at, Blocks.STONE.defaultBlockState(), Works.FLAGS);
        }
        Trip.Station station = stage.station(Trip.Kind.BRIDGE, Direction.EAST);
        Bridge.raise(stage.level, station);
        helper.assertTrue(walks(stage.level, stage.middle.offset(-16, 1, 0), stage.middle.offset(16, 3, 0)), "nobody can climb the bridge from the lower bank");
        helper.assertTrue(walks(stage.level, stage.middle.offset(16, 3, 0), stage.middle.offset(-16, 1, 0)), "nobody can walk down from the higher bank");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "site", timeoutTicks = SHORT)
    public static void nothingIsBuiltWherePlayersHaveBeenOrWaterRuns(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        BlockPos lived = stage.middle.offset(64, 0, 0);
        Trip.Station free = new Trip.Station(stage.middle, Direction.EAST, false);
        for (Trip.Kind kind : Trip.Kind.values()) {
            helper.assertTrue(Site.refused(stage.level, kind, free).isEmpty(), "the " + kind + " is refused on empty land: " + Site.refused(stage.level, kind, free));
        }
        stage.level.getChunkAt(lived).setInhabitedTime(LONG);
        for (Trip.Kind kind : Trip.Kind.values()) {
            helper.assertTrue(Site.refused(stage.level, kind, new Trip.Station(lived, Direction.EAST, false)).isPresent(), "the " + kind + " goes up where players have been");
        }
        stage.level.setBlockAndUpdate(stage.middle.offset(3, 0, 3), Blocks.WATER.defaultBlockState());
        helper.assertTrue(Site.refused(stage.level, Trip.Kind.TOWER, free).isPresent(), "the tower goes up in water");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "away", timeoutTicks = LONG)
    public static void nothingGoesUpForWhoWalksAwayFromTheBeam(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        stage.trip.begin(stage.middle.offset(APART, 1, 0));
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), Direction.WEST.toYRot());
        stage.trip.station(Trip.Kind.TOWER, new Trip.Station(stage.middle.offset(0, 0, APART * 3), Direction.EAST, true));
        stage.each(() -> step(player, new Vec3(-1, 0, 0)));
        stage.after(1200, () -> {
            helper.assertTrue(stage.trip.station(Trip.Kind.BRIDGE).isEmpty(), "the bridge went up away from the beam");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "grave", timeoutTicks = SHORT)
    public static void theGraveHoldsOnePageAndOneScale(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        Grave.raise(stage.level, stage.station(Trip.Kind.GRAVE, Direction.EAST));
        int books = 0;
        int scales = 0;
        for (BlockPos at : BlockPos.betweenClosed(stage.middle.offset(-8, 0, -8), stage.middle.offset(8, 4, 8))) {
            if (stage.level.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity barrel) {
                books += barrel.countItem(Items.WRITTEN_BOOK);
                scales += barrel.countItem(Things.DRAGON_SCALE.get());
            }
        }
        helper.assertTrue(books == 1 && scales == 1, "the grave holds " + books + " pages and " + scales + " scales");
        helper.succeed();
    }

    private static boolean walks(ServerLevel level, BlockPos from, BlockPos to) {
        Deque<BlockPos> open = new ArrayDeque<>(List.of(from));
        Set<BlockPos> known = new HashSet<>(open);
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            if (at.closerThan(to, 3)) {
                return true;
            }
            for (Direction way : Direction.Plane.HORIZONTAL) {
                for (int up = 1; up >= -2; up--) {
                    BlockPos next = at.relative(way).above(up);
                    boolean headroom = up <= 0 || free(level, at.above(2));
                    boolean drop = up >= 0 || free(level, at.relative(way).above());
                    if (headroom && drop && next.closerThan(from, 96) && stands(level, next) && known.add(next)) {
                        open.add(next);
                    }
                }
            }
        }
        return false;
    }

    @GameTest(template = "empty", batch = "way", timeoutTicks = LONG * 16)
    public static void theNextPlaceGoesUpOutOfSightWhereThePlayerWalks(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        stage.trip.begin(stage.middle.offset(-APART, 1, 0));
        stage.trip.dragonFlies();
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), Direction.SOUTH.toYRot());
        int seen = stage.level.getServer().getPlayerList().getViewDistance() * 16;
        AtomicBoolean placed = new AtomicBoolean();
        stage.each(() -> {
            if (!placed.get()) {
                step(player, new Vec3(1, 0, 0.5));
            }
            if (stage.trip.station(Trip.Kind.TOWER).isPresent() && !placed.getAndSet(true)) {
                BlockPos at = stage.trip.station(Trip.Kind.TOWER).orElseThrow().at();
                helper.assertTrue(Math.hypot(at.getX() - player.getX(), at.getZ() - player.getZ()) > seen, "the tower goes up in sight, at " + at + " with the player at " + player.position());
                helper.assertTrue(stage.trip.station(Trip.Kind.BRIDGE).isEmpty(), "two places go up at once");
            }
        });
        stage.until(() -> {
            helper.assertTrue(stage.trip.station(Trip.Kind.TOWER).filter(Trip.Station::raised).isPresent(), "the tower does not stand yet");
            helper.assertTrue(stage.level.getEntitiesOfClass(Person.class, new AABB(stage.trip.station(Trip.Kind.TOWER).orElseThrow().at()).inflate(32), LivingEntity::isAlive).size() == 1,
                    "nobody hides in the tower");
        });
    }
}
