package io.github.roman16.wayfarer.trip;

import static io.github.roman16.wayfarer.trip.Stage.count;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.walk.SealItem;
import io.github.roman16.wayfarer.walk.StoneGiant;
import java.util.stream.Stream;
import net.minecraft.commands.arguments.EntityAnchorArgument;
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
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class FifthWalkTests {
    private static final int DAWN = 22700;
    private static final int LONG = 6000;
    private static final int SHORT = 1200;

    private FifthWalkTests() {}

    private static Trip.Station put(Stage stage, Trip.Kind kind) {
        Trip.Station place = stage.hill();
        BlockPos at = switch (kind) {
            case AGREEMENT -> Agreement.raise(stage.level, place);
            case FRIEND -> Nightwalk.raise(stage.level, place);
            default -> GiantRuin.raise(stage.level, place);
        };
        Trip.Station station = new Trip.Station(at, place.facing(), true);
        stage.trip.station(kind, station);
        return station;
    }

    private static void answers(Stage stage, ServerPlayer player, String key) {
        stage.when(() -> offered(player).contains(key), () -> stage.after(2, () -> Talks.answer(player, offered(player).indexOf(key))));
    }

    private static StoneGiant giant(Stage stage) {
        return stage.near(StoneGiant.class).getFirst();
    }

    @GameTest(template = "empty", batch = "friend_walk", timeoutTicks = LONG)
    public static void theOldFriendWalksAlongUntilDawnAndGivesTheNameAndTheCloak(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        Trip.Station station = put(stage, Trip.Kind.FRIEND);
        ServerPlayer player = stage.player("Ansel", stage.at(6, 0), 0);
        answers(stage, player, "old_friend.wayfarer.ask.light");
        answers(stage, player, "old_friend.wayfarer.ask.come");
        stage.when(() -> heard(player).contains("old_friend.wayfarer.slow"), () -> {
            helper.assertTrue(CampfireBlock.isLitCampfire(stage.level.getBlockState(station.at())), "his fire is still cold");
            player.setPos(stage.at(30, 0));
            stage.each(() -> player.setOnGround(true));
            stage.when(() -> heard(player).contains("old_friend.wayfarer.tale.1.1"), () -> {
                helper.assertTrue(Nightwalk.find(stage.level, player.blockPosition()).orElseThrow().distanceTo(player) < 14, "he stays behind");
                stage.level.setDayTime(DAWN);
            });
        });
        stage.when(() -> heard(player).contains("old_friend.wayfarer.bed"), () -> {
            helper.assertTrue(stage.trip.said(Nightwalk.NAMED) && count(player, Things.WENDS_CLOAK.get()) == 1, "there is no name or no cloak");
            stage.until(() -> helper.assertTrue(Nightwalk.find(stage.level, player.blockPosition()).filter(friend -> !friend.leaving()).isEmpty(), "he does not go on"));
        });
    }

    @GameTest(template = "empty", batch = "friend_left", timeoutTicks = LONG)
    public static void whoWalksOffFindsTheOldFriendByHisFireAgain(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        Trip.Station station = put(stage, Trip.Kind.FRIEND);
        ServerPlayer player = stage.player("Ansel", stage.at(6, 0), 0);
        ServerPlayer friend = stage.player("Berta", stage.at(-30, 0), 0);
        answers(stage, player, "old_friend.wayfarer.ask.light");
        answers(stage, player, "old_friend.wayfarer.ask.come");
        stage.when(() -> heard(player).contains("old_friend.wayfarer.slow"), () -> stage.after(60, () -> {
            stage.players.remove(player);
            player.connection.disconnect(Component.literal("gone"));
            stage.when(() -> Nightwalk.find(stage.level, station.at()).filter(old -> old.posture() == Person.Posture.SITTING && old.blockPosition().closerThan(station.at(), 5)).isPresent(), () -> {
                friend.setPos(stage.at(6, 0));
                answers(stage, friend, "old_friend.wayfarer.ask.come");
                stage.when(() -> heard(friend).contains("old_friend.wayfarer.slow"), helper::succeed);
            });
        }));
    }

    @GameTest(template = "empty", batch = "cloak", timeoutTicks = SHORT)
    public static void inTheCloakOneSleepsAtAnyFireAndTheNightPasses(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        BlockPos fire = stage.middle.above();
        stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        ServerPlayer player = stage.player("Ansel", stage.at(2, 0), 0);
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Things.WENDS_CLOAK.get()));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(fire), Direction.UP, fire, false);
        player.gameMode.useItemOn(player, stage.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
        helper.assertFalse(player.isSleeping(), "one sleeps by day");
        stage.level.setDayTime(Stage.NIGHT);
        stage.after(5, () -> {
            Zombie zombie = Works.spawn(stage.level, EntityType.ZOMBIE, stage.at(5, 0), 0, made -> made.setNoAi(true));
            player.gameMode.useItemOn(player, stage.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
            helper.assertFalse(player.isSleeping(), "one sleeps beside a zombie");
            zombie.discard();
            player.gameMode.useItemOn(player, stage.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(player.isSleeping(), "nobody lies down");
            stage.when(() -> stage.level.isDay(), () -> stage.after(5, () -> {
                helper.assertFalse(player.isSleeping(), "one sleeps on in the morning");
                helper.succeed();
            }));
        });
    }

    @GameTest(template = "empty", batch = "cloak_out", timeoutTicks = SHORT)
    public static void whoSleepsInTheCloakWakesWhenTheFireGoesOut(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        BlockPos fire = stage.middle.above();
        stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        ServerPlayer player = stage.player("Ansel", stage.at(2, 0), 0);
        stage.player("Berta", stage.at(20, 0), 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.WENDS_CLOAK.get()));
        player.gameMode.useItemOn(player, stage.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(fire), Direction.UP, fire, false));
        helper.assertTrue(player.isSleeping(), "nobody lies down");
        stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        stage.until(() -> helper.assertFalse(player.isSleeping(), "one sleeps by a cold fire"));
    }

    @GameTest(template = "empty", batch = "giant_wakes", timeoutTicks = LONG)
    public static void theGiantSleepsUntilHisChestIsOpenedAndIsHurtOnlyFromAbove(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        Trip.Station station = put(stage, Trip.Kind.GIANT);
        StoneGiant giant = giant(stage);
        ServerPlayer player = stage.player("Ansel", stage.at(-20, 0), 0);
        player.hurt(player.damageSources().generic(), 0);
        helper.assertFalse(giant.hurt(player.damageSources().playerAttack(player), 10), "he is hurt in his sleep");
        BlockPos chest = new Sketch.Frame(station.at(), station.facing().getOpposite()).at(0, 1, 4);
        player.setGameMode(GameType.CREATIVE);
        player.setPos(Vec3.atBottomCenterOf(chest).add(-2, 0, 0));
        stage.after(10, () -> {
            helper.assertTrue(giant.stance() == StoneGiant.Stance.SLEEPS, "he wakes by himself");
            player.gameMode.useItemOn(player, stage.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(chest), Direction.UP, chest, false));
            player.closeContainer();
            helper.assertTrue(giant.stance() == StoneGiant.Stance.RISES, "the chest does not wake him");
        });
        stage.when(() -> giant.stance() == StoneGiant.Stance.WALKS, () -> {
            float full = giant.getHealth();
            player.setPos(giant.position().add(2, 0, 0));
            giant.hurt(player.damageSources().playerAttack(player), 10);
            float scratched = full - giant.getHealth();
            giant.invulnerableTime = 0;
            player.setPos(giant.position().add(2, 6, 0));
            giant.hurt(player.damageSources().playerAttack(player), 10);
            float hurt = full - scratched - giant.getHealth();
            helper.assertTrue(scratched <= 1.5f && hurt > 8, "from below " + scratched + ", from above " + hurt);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "giant_fights", timeoutTicks = LONG)
    public static void hisBlowBreaksTheWallAndWhoLandsOnHisBackIsShakenOff(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        put(stage, Trip.Kind.GIANT);
        StoneGiant giant = giant(stage);
        long whole = bricks(stage);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 11), 0);
        player.setInvulnerable(true);
        giant.wake();
        stage.when(() -> bricks(stage) < whole - 5, () -> {
            Vec3 back = giant.position().add(Vec3.directionFromRotation(0, giant.getYRot() + 180).scale(1.8));
            player.setPos(back.x, giant.getY() + 6, back.z);
            player.setOnGround(false);
        });
        stage.when(() -> player.getVehicle() == giant, () -> {
            helper.assertTrue(giant.hurt(player.damageSources().playerAttack(player), 5), "a rider cannot hit him");
            stage.when(() -> player.getVehicle() == null, () -> {
                player.setPos(stage.at(90, 0));
                stage.when(() -> giant.stance() == StoneGiant.Stance.SLEEPS, () -> {
                    helper.assertTrue(giant.getHealth() == giant.getMaxHealth(), "he does not heal");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "giant_wall", timeoutTicks = SHORT)
    public static void whoStandsOnAWallReachesHimWithASword(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        Trip.Station station = put(stage, Trip.Kind.GIANT);
        StoneGiant giant = giant(stage);
        Vec3 top = Vec3.atBottomCenterOf(station.at().above(6)).add(Vec3.directionFromRotation(0, 68).scale(9));
        ServerPlayer player = stage.player("Ansel", top, 0);
        player.setInvulnerable(true);
        giant.wake();
        stage.each(() -> player.setPos(top));
        stage.when(() -> giant.stance() == StoneGiant.Stance.SLAMS, () -> {
            helper.assertTrue(player.canInteractWithEntity(giant, 0), "he strikes from " + giant.distanceTo(player) + " blocks away");
            helper.succeed();
        });
    }

    private static long bricks(Stage stage) {
        return BlockPos.betweenClosedStream(stage.middle.offset(-16, 10, -16), stage.middle.offset(16, 34, 16)).filter(at -> stage.level.getBlockState(at).is(StoneGiant.BREAKS)).count();
    }

    @GameTest(template = "empty", batch = "giant_hammer", timeoutTicks = SHORT)
    public static void theHammerIsLeftOnceAndThrowsEveryoneAroundBack(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        put(stage, Trip.Kind.GIANT);
        StoneGiant giant = giant(stage);
        giant.kill();
        helper.assertTrue(stage.near(ItemEntity.class).stream().filter(item -> item.getItem().is(Things.GIANTS_HAMMER.get())).count() == 1, "he leaves no hammer");
        ServerPlayer player = stage.player("Ansel", stage.at(-30, 0), -90);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.GIANTS_HAMMER.get()));
        Husk hit = Works.spawn(stage.level, EntityType.HUSK, stage.at(-28, 0), 90, husk -> husk.setNoAi(false));
        Husk beside = Works.spawn(stage.level, EntityType.HUSK, stage.at(-28, 1.5), 90, husk -> husk.setNoAi(false));
        stage.after(80, () -> {
            hit.setPos(stage.at(-28, 0));
            beside.setPos(stage.at(-28, 1.5));
            player.attack(hit);
            stage.after(12, () -> {
                helper.assertTrue(Stream.of(hit, beside).allMatch(husk -> !husk.isAlive() || husk.getX() > stage.at(-26, 0).x), "they stand where they stood");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "agreement", timeoutTicks = SHORT)
    public static void theStoneIsReadAndItsSealLowersPrices(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        Trip.Station station = put(stage, Trip.Kind.AGREEMENT);
        Sketch.Frame frame = Agreement.frame(station);
        Vec3 before = Vec3.atBottomCenterOf(frame.at(0, 1, 3));
        ServerPlayer player = stage.player("Ansel", before, 0);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(frame.at(0, 3, 0)));
        MerchantOffers offers = new MerchantOffers();
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 12), new ItemStack(Items.BREAD), 4, 1, 0));
        SealItem.lower(player, offers);
        helper.assertTrue(offers.getFirst().getCostA().getCount() == 12, "prices fall without the seal");
        helper.assertTrue(BlockPos.betweenClosedStream(station.at().offset(-4, -2, -4), station.at().offset(4, 4, 4)).anyMatch(at -> stage.level.getBlockEntity(at) instanceof BarrelBlockEntity barrel && barrel.hasAnyMatching(stack -> stack.is(Things.SEAL.get()))), "there is no seal");
        player.getInventory().add(new ItemStack(Things.SEAL.get()));
        SealItem.lower(player, offers);
        helper.assertTrue(offers.getFirst().getCostA().getCount() == 9, "the seal does nothing: " + offers.getFirst().getCostA().getCount());
        stage.when(() -> heard(player).contains("agreement.wayfarer.signed"), helper::succeed);
    }

    @GameTest(template = "empty", batch = "name_asked", timeoutTicks = LONG)
    public static void whoKnowsHisNameCanAskTheVoiceForIt(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        BlockPos fire = stage.middle.above();
        stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        stage.trip.say(Company.FIRST);
        stage.trip.say(Nightwalk.NAMED);
        ServerPlayer player = stage.player("Ansel", stage.at(2, 0), 0);
        answers(stage, player, "voice.wayfarer.ask.name");
        answers(stage, player, "voice.wayfarer.ask.wend");
        stage.when(() -> heard(player).contains("voice.wayfarer.right"), helper::succeed);
    }
}
