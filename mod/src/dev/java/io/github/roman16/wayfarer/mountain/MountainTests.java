package io.github.roman16.wayfarer.mountain;

import static io.github.roman16.wayfarer.trip.Stage.count;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Pretend;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.gift.Motions;
import io.github.roman16.wayfarer.gift.Motions.Motion;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.trip.Scenes;
import io.github.roman16.wayfarer.trip.Stage;
import io.github.roman16.wayfarer.trip.Works;
import java.util.List;
import java.util.stream.LongStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class MountainTests {
    private static final String ASK = "librarian.wayfarer.ask.";
    private static final int HEAD = 3;
    private static final int LONG = 6000;
    private static final int SHORT = 1200;
    private static final int WITHIN_SIGHT = 40;

    private MountainTests() {}

    private static long blowing() {
        return LongStream.range(0, 400).filter(time -> Gusts.blows(time) == 1).findFirst().orElseThrow();
    }

    @GameTest(template = "empty", batch = "mountain_wind", timeoutTicks = SHORT)
    public static void aGustPushesWhoStandsInTheOpenAndNobodyBehindAWall(GameTestHelper helper) {
        Heights heights = new Heights(helper, Stage.AFTERNOON);
        ServerPlayer player = heights.player("Ansel", heights.in(0, 1, 40));
        long time = blowing();
        Vec3 wind = heights.peak.wind(Gusts.gust(time));
        Vec3 open = Gusts.push(heights.level, player, heights.peak, time);
        helper.assertTrue(open.dot(wind) > 0.05, "nobody is pushed in the open: " + open);
        player.setShiftKeyDown(true);
        player.setPose(Pose.CROUCHING);
        helper.assertTrue(Gusts.push(heights.level, player, heights.peak, time).length() < open.length() / 2, "sneaking does not hold anyone");
        player.setShiftKeyDown(false);
        player.setPose(Pose.STANDING);
        helper.assertTrue(Gusts.push(heights.level, player, heights.peak, time - Balance.get().wind().gustTicks()).equals(Vec3.ZERO), "the wind pushes before the gust");
        BlockPos before = BlockPos.containing(player.position().subtract(wind.scale(2)));
        for (BlockPos at : BlockPos.betweenClosed(before.offset(-1, 0, -1), before.offset(1, 2, 1))) {
            heights.level.setBlockAndUpdate(at, Blocks.DIRT.defaultBlockState());
        }
        helper.assertTrue(Gusts.push(heights.level, player, heights.peak, time).equals(Vec3.ZERO), "a wall of dirt does not hold the wind");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "mountain_way", timeoutTicks = SHORT)
    public static void theWayUpCanBeWalkedFromItsFootToTheDoor(GameTestHelper helper) {
        Heights heights = new Heights(helper, Stage.AFTERNOON);
        heights.stage.load(heights.peak.foot());
        heights.lay();
        double last = Double.NaN;
        for (double far = 0; far < heights.peak.length(); far += 0.5) {
            BlockPos.MutableBlockPos on = BlockPos.containing(heights.peak.step(far).at()).above(HEAD).mutable();
            while (heights.level.getBlockState(on).getCollisionShape(heights.level, on).isEmpty()) {
                on.move(Direction.DOWN);
            }
            double top = on.getY() + heights.level.getBlockState(on).getCollisionShape(heights.level, on).max(Direction.Axis.Y);
            helper.assertTrue(Math.abs(top - heights.peak.step(far).at().y - 1) <= 1, "the way lies at " + top + " after " + far + " blocks, on " + heights.level.getBlockState(on));
            helper.assertTrue(Double.isNaN(last) || Math.abs(top - last) <= 1, "a step of " + (top - last) + " after " + far + " blocks, on " + heights.level.getBlockState(on));
            last = top;
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "mountain_eyes", timeoutTicks = LONG)
    public static void sheWantsToHearWhatIsThereAndLendsABookAtTheEnd(GameTestHelper helper) {
        Heights heights = new Heights(helper, Stage.AFTERNOON);
        ServerPlayer player = heights.player("Ansel", heights.in(2, 1, 0));
        heights.answers(player, ASK + "help");
        heights.stage.when(() -> heard(player).contains("librarian.wayfarer.nine"), () -> heights.stage.after(80, () -> {
            helper.assertFalse(offered(player).contains(ASK + "looked"), "she asks before anybody has looked");
            BlockPos eyepiece = Library.eyepiece(heights.peak.frame());
            player.gameMode.useItemOn(player, heights.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(eyepiece), Direction.NORTH, eyepiece, false));
            heights.answers(player, ASK + "looked", ASK + "beautiful", ASK + "night.one", ASK + "day");
        }));
        heights.stage.when(() -> heard(player).contains("librarian.wayfarer.end"), () -> {
            helper.assertTrue(heard(player).containsAll(List.of("librarian.wayfarer.say", "librarian.wayfarer.liar.night", "librarian.wayfarer.there")), "she takes anything for an answer: " + heard(player));
            BlockPos pages = Library.pages(heights.peak.frame());
            player.gameMode.useItemOn(player, heights.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pages), Direction.NORTH, pages, false));
            player.closeContainer();
            heights.stage.when(() -> !Talks.about(heights.librarian()), () -> {
                Librarian.greet(heights.librarian(), player);
                heights.answers(player, ASK + "page", ASK + "yours", ASK + "ten", ASK + "empty");
            });
        });
        heights.stage.when(() -> heard(player).contains("librarian.wayfarer.empty"), () -> heights.stage.when(() -> !Talks.about(heights.librarian()), () -> {
            Librarian.greet(heights.librarian(), player);
            heights.answers(player, ASK + "next", ASK + "lovely", ASK + "socks", ASK + "red");
        }));
        heights.stage.when(() -> count(player, Things.HER_BOOK.get()) == 1, helper::succeed);
    }

    @GameTest(template = "empty", batch = "mountain_night", timeoutTicks = SHORT)
    public static void theTrueAnswerCountsTheLightsThatStillStand(GameTestHelper helper) {
        Heights heights = new Heights(helper, Stage.NIGHT);
        ServerPlayer player = heights.player("Ansel", heights.in(2, 1, 0));
        heights.stage.trip.say(Librarian.LOOKED);
        heights.answers(player, ASK + "help");
        heights.stage.when(() -> offered(player).contains(ASK + "looked"), () -> heights.answers(player, ASK + "looked"));
        heights.stage.when(() -> offered(player).contains(ASK + "beautiful"), () -> {
            helper.assertTrue(offered(player).contains(ASK + "night.one") && offered(player).contains(ASK + "day"), "the forest's light is not counted: " + offered(player));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "mountain_door", timeoutTicks = LONG)
    public static void behindTheDraughtyDoorIsNothingAndWhatIsCarriedLiesBeforeIt(GameTestHelper helper) {
        Heights heights = new Heights(helper, Stage.AFTERNOON);
        ServerPlayer player = heights.player("Ansel", heights.in(0, 1, -20));
        helper.assertTrue(heights.level.getBlockState(BlockPos.containing(heights.in(0, 2, -25))).is(Things.NOTHING.get()), "the room is whole");
        heights.stage.after(20, () -> {
            helper.assertTrue(player.isAlive(), "whoever stands behind the door dies");
            player.setPos(heights.in(0, 1, -25));
        });
        heights.stage.when(() -> !player.isAlive(), () -> heights.stage.after(40, () -> {
            List<ItemEntity> lies = heights.level.getEntitiesOfClass(ItemEntity.class, new AABB(heights.peak.base()).inflate(40));
            helper.assertTrue(!lies.isEmpty() && lies.stream().allMatch(item -> item.position().distanceTo(heights.in(0, 1, -20)) < 3), "their things are lost: " + lies);
            helper.succeed();
        }));
    }

    @GameTest(template = "empty", batch = "mountain_dark", timeoutTicks = LONG)
    public static void takenAloneTheShardLeavesHerInTheDarkAndTeachesGliding(GameTestHelper helper) {
        Heights heights = new Heights(helper, Stage.AFTERNOON);
        BlockPos stove = Library.stove(heights.peak.frame());
        ServerPlayer player = heights.player("Ansel", heights.in(4, 1, -2));
        heights.stage.when(() -> !heights.level.getEntitiesOfClass(Person.class, new AABB(heights.peak.base()).inflate(30)).isEmpty(), () -> {
            Talks.silence();
            Librarian.touch(heights.level, stove, player);
            heights.answers(player, ASK + "take", ASK + "take_it", ASK + "took");
        });
        heights.stage.when(() -> heard(player).contains("librarian.wayfarer.took"), () -> {
            helper.assertTrue(heights.mountains.taken() && heights.mountains.gift() && count(player, Things.MOUNTAINS_SHARD_IN_HAND.get()) == 1 && heights.level.isEmptyBlock(stove), "the shard is still in the stove");
        });
        heights.stage.when(() -> heard(player).contains("gift.wayfarer.mountains"), () -> {
            player.setPos(heights.in(0, 30, 30));
            player.setOnGround(false);
            player.fallDistance = 20;
            Motions.set(player, Motion.GLIDES, true);
            heights.stage.after(3, () -> {
                helper.assertTrue(player.fallDistance < 2, "who glides still falls");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "gliders", timeoutTicks = SHORT)
    public static void whoComesIntoSightOfAGliderSeesTheCloak(GameTestHelper helper) {
        Heights heights = new Heights(helper, Stage.AFTERNOON);
        ServerPlayer glider = heights.player("Ansel", heights.in(0, 60, 0));
        ServerPlayer friend = heights.player("Berta", heights.in(0, 60, 10));
        glider.setOnGround(false);
        Motions.set(glider, Motion.GLIDES, true);
        Pretend.told(friend).clear();
        NeoForge.EVENT_BUS.post(new PlayerEvent.StartTracking(friend, glider));
        helper.assertTrue(Pretend.told(friend).contains(new Motions.Shown(glider.getId(), Motion.GLIDES, true)), "they see somebody fall");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "mountain_keep", timeoutTicks = LONG)
    public static void whoLeavesHerFireTeachesNobodyToGlide(GameTestHelper helper) {
        Heights heights = new Heights(helper, Stage.AFTERNOON);
        ServerPlayer player = heights.player("Ansel", heights.in(4, 1, -2));
        heights.stage.when(() -> Librarian.find(heights.level, heights.peak, Person.Who.LIBRARIAN).isPresent(), () -> {
            Talks.silence();
            Librarian.touch(heights.level, Library.stove(heights.peak.frame()), player);
            heights.answers(player, ASK + "keep");
        });
        heights.stage.when(heights.mountains::done, () -> {
            helper.assertTrue(heights.mountains.shard() == Region.Shard.LEFT && !heights.mountains.gift() && heights.level.getBlockState(Library.stove(heights.peak.frame())).is(Things.MOUNTAINS_SHARD.get()), "her fire is gone all the same");
            helper.succeed();
        });
    }

    private static void comes(Heights heights, Person guest, ServerPlayer player, String first) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.HER_BOOK.get()));
        heights.helper.assertTrue(Guests.greets(guest, player), "nobody takes the book");
        heights.answers(player, "guest.wayfarer.ask.hers");
        heights.stage.when(() -> heights.mountains.guest().isPresent(), () -> {
            heights.helper.assertTrue(count(player, Things.HER_BOOK.get()) == 0 && guest.leaving(), "they keep sitting there");
            player.setPos(heights.stage.at(200, 0));
        });
        heights.stage.when(() -> heights.mountains.guest().isPresent() && guest.isRemoved(), () -> player.setPos(heights.in(0, 1, WITHIN_SIGHT)));
        heights.stage.when(heights.mountains::guestHere, () -> {
            player.setPos(heights.in(2, 1, 0));
            heights.stage.when(() -> heard(player).contains(first), () -> {
                heights.helper.assertTrue(Librarian.find(heights.level, heights.peak, guest.who()).isPresent(), "nobody sits beside her");
                heights.helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "guest_cave", timeoutTicks = LONG)
    public static void theManInGreyHidesInTheCaveAndGoesUpWithHerBook(GameTestHelper helper) {
        Heights heights = new Heights(helper, Stage.AFTERNOON);
        heights.stage.load(heights.peak.foot());
        heights.lay();
        Trail.Cave cave = Trail.cave(heights.level, heights.peak, 0);
        ServerPlayer player = heights.player("Ansel", Vec3.atBottomCenterOf(cave.middle().above()));
        helper.assertTrue(heights.level.getEntitiesOfClass(Person.class, new AABB(cave.middle()).inflate(8)).isEmpty(), "he sits there although nobody has saved him");
        heights.stage.trip.say(Scenes.SAVED);
        heights.stage.when(() -> !heights.level.getEntitiesOfClass(Person.class, new AABB(cave.middle()).inflate(8)).isEmpty(), () -> comes(heights, heights.level.getEntitiesOfClass(Person.class, new AABB(cave.middle()).inflate(8)).getFirst(), player, "deserter.wayfarer.library.first"));
    }

    @GameTest(template = "empty", batch = "guest_woman", timeoutTicks = LONG)
    public static void theOldWomanComesOnlyOnceHerTownIsGone(GameTestHelper helper) {
        Heights heights = new Heights(helper, Stage.AFTERNOON);
        ServerPlayer player = heights.player("Ansel", heights.stage.at(100, 0));
        Person woman = Works.spawn(heights.level, Things.PERSON.get(), heights.stage.at(102, 0), 0, person -> person.who(Person.Who.OLD_WOMAN));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.HER_BOOK.get()));
        Guests.greets(woman, player);
        heights.stage.when(() -> heard(player).contains("old_woman.wayfarer.library.lamp"), () -> heights.stage.when(() -> !Talks.about(woman), () -> {
            helper.assertTrue(count(player, Things.HER_BOOK.get()) == 1 && heights.mountains.guest().isEmpty(), "she leaves her lamp");
            heights.stage.forest.take();
            heights.stage.forest.tell(Forest.Told.TRUTH, heights.level.getDayTime());
            comes(heights, woman, player, "old_woman.wayfarer.library.first");
        }));
    }
}
