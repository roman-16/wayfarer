package io.github.roman16.wayfarer.trip;

import static io.github.roman16.wayfarer.trip.Stage.count;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Rider;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.walk.HerBowItem;
import io.github.roman16.wayfarer.walk.TreeArcher;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class FourthWalkTests {
    private static final int LONG = 6000;
    private static final int SHORT = 1200;

    private FourthWalkTests() {}

    private static Trip.Station put(Stage stage, Trip.Kind kind) {
        Trip.Station place = stage.hill();
        BlockPos at = switch (kind) {
            case ARCHER -> Treetops.raise(stage.level, place);
            case CELLAR -> Cellar.raise(stage.level, place);
            case DRAWING -> Ruin.raise(stage.level, place);
            default -> Embers.raise(stage.level, place);
        };
        Trip.Station station = new Trip.Station(at, place.facing(), true);
        stage.trip.station(kind, station);
        return station;
    }

    private static void answers(Stage stage, ServerPlayer player, String key) {
        stage.when(() -> offered(player).contains(key), () -> stage.after(2, () -> Talks.answer(player, offered(player).indexOf(key))));
    }

    private static Rider guard(Stage stage, Guards.Post post) {
        return Guards.all(stage.level, stage.middle).stream().filter(rider -> Guards.Post.of(rider) == post).findFirst().orElseThrow();
    }

    private static Vec3 before(Rider guard, double blocks) {
        return guard.position().add(Vec3.directionFromRotation(0, guard.getYHeadRot()).scale(blocks));
    }

    private static List<Person> children(Stage stage) {
        return Runaways.all(stage.level, stage.middle);
    }

    @GameTest(template = "empty", batch = "cellar_guards", timeoutTicks = SHORT)
    public static void guardsNoticeWhoRunsBeforeThemButNotWhoSneaksBehindOrWearsTheirCoat(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        Trip.Station station = put(stage, Trip.Kind.CELLAR);
        Rider guard = guard(stage, Guards.Post.PORCH);
        helper.assertTrue(Math.abs(guard.getY() - station.at().getY()) < 4, "the guard before the door stands on the roof");
        ServerPlayer player = stage.player("Ansel", before(guard, 9), 0);
        helper.assertTrue(Guards.notices(stage.level, guard, false, player) > 0, "he does not see who stands before him");
        player.setPos(before(guard, -5));
        player.setKnownMovement(new Vec3(0.2, 0, 0));
        player.setSprinting(true);
        helper.assertTrue(Guards.notices(stage.level, guard, false, player) > 0, "he does not hear who runs behind him");
        player.getInventory().add(new ItemStack(Things.HALF_STONE_ITEM.get()));
        helper.assertTrue(Guards.notices(stage.level, guard, false, player) == 0, "he hears who walks without a sound");
        player.getInventory().clearContent();
        player.setSprinting(false);
        player.setShiftKeyDown(true);
        player.setPose(Pose.CROUCHING);
        helper.assertTrue(Guards.notices(stage.level, guard, false, player) == 0, "he hears who sneaks behind him");
        player.setPos(before(guard, 9));
        helper.assertTrue(Guards.notices(stage.level, guard, false, player) == 0, "he sees who sneaks far off at night");
        player.setShiftKeyDown(false);
        player.setPose(Pose.STANDING);
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Things.RIDERS_COAT.get()));
        stage.after(100, () -> {
            helper.assertFalse(Guards.alarmed(), "the coat does not help");
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            stage.each(() -> player.setPos(before(guard, 7)));
            stage.when(Guards::alarmed, () -> {
                helper.assertTrue(heard(player).contains("guard.wayfarer.who") && guard.getTarget() == player, "nobody calls or comes: " + heard(player));
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "cellar_children", timeoutTicks = LONG)
    public static void theChildrenFollowToSafetyAndGiveTheCoat(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        Trip.Station station = put(stage, Trip.Kind.CELLAR);
        ServerPlayer player = stage.player("Ansel", Vec3.atBottomCenterOf(Cellar.cell(Cellar.frame(station))), 0);
        player.setGameMode(GameType.CREATIVE);
        answers(stage, player, "eldest.wayfarer.ask.come");
        stage.when(() -> heard(player).contains("youngest.wayfarer.quiet"), () -> stage.after(60, () -> {
            player.setOnGround(true);
            player.setPos(stage.at(0, 44));
        }));
        stage.each(() -> player.setOnGround(true));
        stage.when(() -> stage.trip.said("cellar.freed"), () -> {
            helper.assertTrue(count(player, Things.RIDERS_COAT.get()) == 1, "they give no coat");
            stage.when(() -> children(stage).stream().allMatch(Person::leaving), helper::succeed);
        });
    }

    @GameTest(template = "empty", batch = "cellar_back", timeoutTicks = LONG)
    public static void childrenWhoseLeaderIsGoneWaitInTheCellarAgain(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        Trip.Station station = put(stage, Trip.Kind.CELLAR);
        BlockPos cell = Cellar.cell(Cellar.frame(station));
        ServerPlayer player = stage.player("Ansel", Vec3.atBottomCenterOf(cell), 0);
        ServerPlayer friend = stage.player("Berta", stage.at(0, 60), 0);
        player.setGameMode(GameType.CREATIVE);
        friend.setGameMode(GameType.CREATIVE);
        answers(stage, player, "eldest.wayfarer.ask.come");
        stage.each(() -> player.setOnGround(true));
        stage.when(() -> heard(player).contains("youngest.wayfarer.quiet"), () -> stage.after(60, () -> player.setPos(stage.at(20, 0))));
        stage.when(() -> children(stage).size() == 3 && children(stage).stream().allMatch(child -> child.getY() > cell.getY() + 3), () -> player.setPos(stage.at(0, 200)));
        stage.when(() -> player.getZ() > stage.at(0, 150).z, () -> stage.until(() -> helper.assertTrue(children(stage).size() == 3 && children(stage).stream().allMatch(child -> child.blockPosition().closerThan(cell, 6) && child.posture() == Person.Posture.SITTING), "they are not back in the cellar")));
    }

    @GameTest(template = "empty", batch = "cellar_blow", timeoutTicks = SHORT)
    public static void aBlowWakesTheWholeHouseAndWhoRunsFarEnoughIsLetGo(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        put(stage, Trip.Kind.CELLAR);
        Rider sleeper = guard(stage, Guards.Post.BED);
        helper.assertTrue(sleeper.isSleeping(), "nobody sleeps");
        ServerPlayer player = stage.player("Ansel", before(guard(stage, Guards.Post.PORCH), -2), 0);
        guard(stage, Guards.Post.PORCH).hurt(stage.level.damageSources().playerAttack(player), 2);
        helper.assertTrue(Guards.alarmed() && !sleeper.isSleeping() && sleeper.getTarget() == player && stage.trip.hunt() == Trip.Hunt.WAITING, "the house sleeps on");
        player.setPos(stage.at(0, 90));
        stage.until(() -> helper.assertTrue(!Guards.alarmed() && Guards.all(stage.level, stage.middle).stream().allMatch(guard -> guard.getTarget() == null && guard.getHealth() == guard.getMaxHealth()), "they still hunt"));
    }

    @GameTest(template = "empty", batch = "tower_coat", timeoutTicks = LONG)
    public static void ridersAtTheTowerTakeWhoWearsTheirCoatForOneOfThem(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        Tower.raise(stage.level, stage.station(Trip.Kind.TOWER, Direction.EAST));
        ServerPlayer player = stage.player("Ansel", stage.at(-14, 0), -90);
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Things.RIDERS_COAT.get()));
        stage.when(() -> heard(player).contains("rider.wayfarer.already"), () -> stage.until(() -> {
            helper.assertTrue(stage.trip.hunt() == Trip.Hunt.LEAVING || stage.trip.hunt() == Trip.Hunt.SAVED, "they stay: " + stage.trip.hunt());
            helper.assertFalse(heard(player).contains("rider.wayfarer.you"), "they ask all the same");
        }));
    }

    @GameTest(template = "empty", batch = "book_read", timeoutTicks = LONG)
    public static void whoHasReadTheBookMeetsTheStrangerAndCanMakeHimLie(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        Trip.Station house = put(stage, Trip.Kind.CELLAR);
        BlockPos lectern = Cellar.lectern(Cellar.frame(house));
        ServerPlayer player = stage.player("Ansel", Vec3.atBottomCenterOf(lectern.relative(Cellar.frame(house).right())), 0);
        player.setGameMode(GameType.CREATIVE);
        helper.assertTrue(stage.level.getBlockEntity(lectern) instanceof LecternBlockEntity book && Cellar.paid(book.getBook()), "no book lies there");
        player.gameMode.useItemOn(player, stage.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(lectern), Direction.UP, lectern, false));
        helper.assertTrue(stage.trip.said("book.read"), "nobody has read it");
        player.closeContainer();
        stage.trip.station(Trip.Kind.EMBERS, new Trip.Station(Embers.raise(stage.level, new Trip.Station(stage.middle.offset(100, 0, 0), Direction.EAST, false)), Direction.EAST, true));
        player.setPos(stage.at(98, 0).x, stage.middle.getY() + 1, stage.at(0, 0).z);
        answers(stage, player, "stranger.wayfarer.ask.read");
        answers(stage, player, "stranger.wayfarer.ask.write");
        answers(stage, player, "stranger.wayfarer.ask.sheep");
        stage.when(() -> stage.trip.said("stranger.turned"), () -> {
            helper.assertTrue(heard(player).containsAll(List.of("stranger.wayfarer.found", "stranger.wayfarer.what", "stranger.wayfarer.sheep")), "he says " + heard(player));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "drawing", timeoutTicks = SHORT)
    public static void theDrawingHangsInTheRuinAndTheMusicBoxLiesUnderIt(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        put(stage, Trip.Kind.DRAWING);
        List<Painting> hanging = stage.near(Painting.class);
        helper.assertTrue(hanging.size() == 1 && hanging.getFirst().survives() && hanging.getFirst().getVariant().is(Wayfarer.id("drawing")), "no drawing hangs there");
        Painting drawing = hanging.getFirst();
        helper.assertTrue(BlockPos.betweenClosedStream(new AABB(drawing.blockPosition()).inflate(3)).anyMatch(at -> stage.level.getBlockEntity(at) instanceof BarrelBlockEntity barrel && barrel.countItem(Things.MUSIC_BOX.get()) == 1), "no music box lies there");
        ServerPlayer player = stage.player("Ansel", Vec3.atLowerCornerOf(drawing.getDirection().getNormal()).scale(4).add(drawing.position()).subtract(0, 1, 0), 0);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, drawing.position());
        stage.until(() -> helper.assertTrue(heard(player).contains("drawing.wayfarer.roared"), "nothing is read: " + heard(player)));
    }

    private static TreeArcher archer(Stage stage) {
        put(stage, Trip.Kind.ARCHER);
        return stage.near(TreeArcher.class).getFirst();
    }

    @GameTest(template = "empty", batch = "archer_shoots", timeoutTicks = LONG)
    public static void theArcherStepsRoundHerTrunkAndHitsWhoStandsStill(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        TreeArcher archer = archer(stage);
        Vec3 behindTheTrunk = archer.position().add(-19, 0, 0);
        Vec3 spot = new Vec3(behindTheTrunk.x, Land.ground(stage.level, (int) Math.floor(behindTheTrunk.x), (int) Math.floor(behindTheTrunk.z)).getY() + 1, behindTheTrunk.z);
        BlockPos.betweenClosed(BlockPos.containing(spot).offset(-1, 0, -1), archer.blockPosition().offset(-4, 3, 1)).forEach(at -> stage.level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState()));
        ServerPlayer player = stage.player("Ansel", spot, 0);
        stage.when(() -> player.getHealth() < player.getMaxHealth(), () -> {
            float lost = player.getMaxHealth() - player.getHealth();
            helper.assertTrue(lost > 4 && lost < 12, "her arrow takes " + lost);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "archer_leaps", timeoutTicks = LONG)
    public static void theArcherLeapsToTwoOtherTreesAndThenFightsOnTheGround(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        TreeArcher archer = archer(stage);
        ServerPlayer player = stage.player("Ansel", stage.at(-30, 0), 0);
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, LONG, 4));
        Set<BlockPos> perches = new HashSet<>();
        stage.each(() -> {
            if (archer.isAlive() && archer.stance() != TreeArcher.Stance.LEAPS) {
                if (archer.stance() != TreeArcher.Stance.FIGHTS) {
                    perches.add(archer.blockPosition());
                }
                player.setPos(archer.getX() + 2, Land.ground(stage.level, archer.getBlockX() + 2, archer.getBlockZ()).getY() + 1, archer.getZ());
            }
        });
        stage.when(() -> archer.stance() == TreeArcher.Stance.FIGHTS, () -> {
            helper.assertTrue(perches.size() == 3, "she sat in " + perches.size() + " trees");
            helper.assertTrue(archer.getY() < stage.at(0, 0).y + 3, "she fights at " + archer.position());
            archer.hurt(stage.level.damageSources().playerAttack(player), 1000);
            stage.after(40, () -> {
                long bows = stage.near(ItemEntity.class).stream().filter(item -> item.getItem().is(Things.HER_BOW.get())).count() + count(player, Things.HER_BOW.get());
                helper.assertTrue(bows == 1, bows + " bows, not one");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "archer_home", timeoutTicks = LONG)
    public static void whoRunsAwayFindsTheArcherHealedInHerFirstTree(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        TreeArcher archer = archer(stage);
        BlockPos home = archer.blockPosition();
        ServerPlayer player = stage.player("Ansel", stage.at(2, 0), 0);
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, LONG, 4));
        stage.when(() -> archer.stance() == TreeArcher.Stance.LEAPS, () -> stage.after(40, () -> {
            archer.setHealth(5);
            player.setPos(stage.at(0, 140));
            stage.until(() -> helper.assertTrue(archer.blockPosition().equals(home) && archer.getHealth() == archer.getMaxHealth(), "she sits at " + archer.blockPosition().toShortString() + " with " + archer.getHealth()));
        }));
    }

    @GameTest(template = "empty", batch = "her_bow", timeoutTicks = SHORT)
    public static void herBowDrawnLongShootsThroughSeveralEnemies(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), Direction.SOUTH.toYRot());
        List<Zombie> line = IntStream.range(0, 3).mapToObj(each -> Works.spawn(stage.level, EntityType.ZOMBIE, stage.at(0, 6 + each * 3), 180, made -> made.setNoAi(true))).toList();
        player.getInventory().add(new ItemStack(Items.ARROW, 4));
        ItemStack bow = new ItemStack(Things.HER_BOW.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, bow);
        stage.after(5, () -> {
            bow.releaseUsing(stage.level, player, bow.getUseDuration(player) - HerBowItem.FULL_TICKS / 5);
            double quick = stage.near(Arrow.class).getFirst().getDeltaMovement().length();
            stage.near(Arrow.class).forEach(Arrow::discard);
            bow.releaseUsing(stage.level, player, bow.getUseDuration(player) - HerBowItem.FULL_TICKS);
            double full = stage.near(Arrow.class).getFirst().getDeltaMovement().length();
            helper.assertTrue(full > quick * 3 && full > 3.5, "drawn long the arrow flies at " + full + ", drawn short at " + quick);
        });
        stage.until(() -> helper.assertTrue(line.stream().allMatch(zombie -> zombie.getHealth() < zombie.getMaxHealth()), "it stops in " + line.stream().map(Zombie::getHealth).toList()));
    }

    @GameTest(template = "empty", batch = "music_box", timeoutTicks = SHORT)
    public static void monstersAreCalmWhileTheMusicBoxPlaysUntilTheyAreHit(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        Zombie zombie = Works.spawn(stage.level, EntityType.ZOMBIE, stage.at(0, 6), 0, made -> {});
        zombie.setTarget(player);
        helper.assertTrue(zombie.getTarget() == player, "it hunts nobody to begin with");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.MUSIC_BOX.get()));
        player.getMainHandItem().use(stage.level, player, InteractionHand.MAIN_HAND);
        zombie.setTarget(player);
        helper.assertTrue(zombie.getTarget() == null && player.getCooldowns().isOnCooldown(Things.MUSIC_BOX.get()), "it hunts on");
        stage.after(120, () -> {
            helper.assertTrue(player.getHealth() == player.getMaxHealth() && zombie.getTarget() == null, "it attacks while the music plays");
            zombie.hurt(stage.level.damageSources().playerAttack(player), 1);
            stage.until(() -> helper.assertTrue(zombie.getTarget() == player, "it lets itself be beaten"));
        });
    }
}
