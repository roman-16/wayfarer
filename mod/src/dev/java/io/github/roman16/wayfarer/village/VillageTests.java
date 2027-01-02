package io.github.roman16.wayfarer.village;

import static io.github.roman16.wayfarer.trip.Stage.count;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.burned.BurnedTown.Houses;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Masons;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Stage;
import io.github.roman16.wayfarer.village.Homes.Home;
import io.github.roman16.wayfarer.village.Village.Size;
import io.github.roman16.wayfarer.walk.BoarKing;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.horse.Donkey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class VillageTests {
    private static final String ASK = "mayor.wayfarer.ask.";
    private static final int LONG = 6000;
    private static final int MORNING = 24000 + 2000;

    private VillageTests() {}

    private static final class Town {
        private final Frame frame;
        private final GameTestHelper helper;
        private final Stage stage;
        private final Village village;

        Town(GameTestHelper helper, int time, Direction front, Size size) {
            this.helper = helper;
            this.stage = new Stage(helper, time);
            this.village = stage.village;
            this.frame = new Frame(stage.middle.above(6), front);
            village.place(frame);
            stage.load(Plan.road(frame));
            raise(Founders.village(village, frame));
            raise(Founders.field(village, frame));
            raise(Founders.road(village, frame));
            village.boarDies(0);
            village.planted();
            while (village.size() != size) {
                village.helped(0);
                Plan.grown(frame, village.size().next()).raise(stage.level, Integer.MAX_VALUE);
                village.grows();
            }
        }

        private void raise(Masons.Work work) {
            Masons masons = new Masons();
            masons.begin(stage.level, work);
            masons.raise(stage.level, Integer.MAX_VALUE);
        }

        Vec3 byTheDesk() {
            return Vec3.atBottomCenterOf(Plan.desk(frame).relative(frame.front(), 4));
        }

        ServerPlayer player(String name, Vec3 at) {
            ServerPlayer player = stage.player(name, at, 0);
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

        long chimneys() {
            return Plan.homes(village.size()).stream().flatMap(home -> home.chimneys(frame).stream().filter(foot -> {
                for (int up = 1; up <= home.top(foot); up++) {
                    if (stage.level.isEmptyBlock(foot.above(up))) {
                        return false;
                    }
                }
                return true;
            })).count();
        }

        long people(Who who) {
            return stage.level.getEntitiesOfClass(Person.class, new AABB(frame.origin()).inflate(200), person -> person.isAlive() && person.who() == who).size();
        }

        boolean holds(BlockPos at, Block block) {
            return stage.level.getBlockState(at).is(block);
        }
    }

    private static boolean walks(Town town, BlockPos from, BlockPos to) {
        Set<BlockPos> seen = new HashSet<>(Set.of(from));
        Deque<BlockPos> next = new ArrayDeque<>(seen);
        while (!next.isEmpty()) {
            BlockPos at = next.poll();
            if (at.closerThan(to, 1.8)) {
                return true;
            }
            for (Direction way : Direction.values()) {
                BlockPos beside = at.relative(way);
                boolean climbs = town.holds(beside, Blocks.LADDER) || town.holds(at, Blocks.LADDER);
                boolean free = town.holds(beside, Blocks.LADDER) || Stage.free(town.stage.level, beside);
                if (beside.closerThan(from, 16) && free && (climbs || way.getAxis().isHorizontal() || way == Direction.DOWN) && seen.add(beside)) {
                    next.add(beside);
                }
            }
        }
        return false;
    }

    private static void homes(GameTestHelper helper, Direction front) {
        Town town = new Town(helper, Stage.AFTERNOON, front, Size.TOWER);
        for (Home home : Plan.homes(Size.TOWER)) {
            BlockPos bed = home.bed(town.frame);
            helper.assertTrue(town.stage.level.getBlockState(bed).getBlock() instanceof BedBlock, "the " + home.trade() + " has no bed");
            helper.assertTrue(walks(town, home.step(town.frame), bed), "nobody gets from the street to the bed of the " + home.trade() + " at " + home.right() + ", " + home.out());
            BlockPos step = home.step(town.frame);
            helper.assertTrue(Stage.free(town.stage.level, step) && Stage.free(town.stage.level, step.above()), "the door of the " + home.trade() + " at " + home.right() + ", " + home.out() + " is blocked");
        }
        helper.assertTrue(town.chimneys() + Homes.CHIMNEYS == Plan.chimneys(Size.TOWER) && Plan.chimneys(Size.TOWER) == 104, "there are " + town.chimneys() + " chimneys");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "village_homes_north", timeoutTicks = LONG)
    public static void everyHouseIsEnteredAndHasItsEightChimneys(GameTestHelper helper) {
        homes(helper, Direction.NORTH);
    }

    @GameTest(template = "empty", batch = "village_homes_east", timeoutTicks = LONG)
    public static void everyHouseIsEnteredWhicheverWayTheVillageLooks(GameTestHelper helper) {
        homes(helper, Direction.EAST);
    }

    @GameTest(template = "empty", batch = "village_wall", timeoutTicks = LONG)
    public static void stoneFromBothFriendsBringsAWallByTheNextMorning(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.SOUTH, Size.SMALL);
        ServerPlayer player = town.player("Ansel", town.byTheDesk());
        ServerPlayer friend = town.player("Berta", town.byTheDesk().add(1, 0, 0));
        player.getInventory().add(new ItemStack(Items.COBBLESTONE, 40));
        friend.getInventory().add(new ItemStack(Items.ANDESITE, 40));
        town.says(player, ASK + "wall.help", ASK + "wall.give");
        town.stage.when(() -> heard(player).contains("mayor.wayfarer.own"), () -> {
            helper.assertTrue(count(player, Items.COBBLESTONE) + count(friend, Items.ANDESITE) == 80 - Mayor.STONES, "he takes more than he needs, or less");
            helper.assertTrue(town.village.builds() && town.village.size() == Size.SMALL, "the wall stands at once");
            town.stage.level.setDayTime(MORNING);
        });
        town.stage.when(() -> town.village.size() == Size.WALL, () -> town.stage.after(20, () -> {
            helper.assertTrue(town.chimneys() == 80, "there are " + town.chimneys() + " chimneys");
            helper.assertFalse(Stage.free(town.stage.level, town.frame.at(-20, 2, 32)), "there is no wall");
            helper.assertTrue(Townsfolk.villagers(town.stage.level, town.frame).size() == 9, "nobody moves in: " + Townsfolk.villagers(town.stage.level, town.frame).size());
            helper.succeed();
        }));
    }

    @GameTest(template = "empty", batch = "village_market", timeoutTicks = LONG)
    public static void whoBringsTheDonkeyBackGetsTheMarket(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.EAST, Size.WALL);
        town.village.help();
        ServerPlayer player = town.player("Ansel", Vec3.atBottomCenterOf(town.village.cart().at(3, 1, 8)));
        town.says(player, "merchant.wayfarer.ask.where");
        town.stage.when(() -> count(player, Items.LEAD) == 1, () -> town.stage.after(100, () -> {
            List<Donkey> donkeys = town.stage.level.getEntitiesOfClass(Donkey.class, player.getBoundingBox().inflate(150));
            helper.assertTrue(donkeys.size() == 1 && town.people(Who.MERCHANT) == 1, donkeys.size() + " donkeys and " + town.people(Who.MERCHANT) + " merchants");
            donkeys.getFirst().setPos(player.position());
        }));
        town.stage.when(() -> count(player, Items.SADDLE) == 1, () -> town.stage.level.setDayTime(MORNING));
        town.stage.when(() -> town.village.size() == Size.MARKET, () -> {
            player.setPos(town.byTheDesk());
            town.stage.after(40, () -> {
                helper.assertTrue(town.people(Who.MERCHANT) == 1 && town.people(Who.MAYOR) == 1, "the merchant does not come");
                helper.assertTrue(town.chimneys() == 96, "there are " + town.chimneys() + " chimneys");
                helper.assertTrue(town.stage.level.isEmptyBlock(town.village.cart().at(1, 2, -2)), "his cart still stands on the road");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "village_burns", timeoutTicks = LONG)
    public static void theLastStoneBringsTheDragonInTheThirdNightAndEverybodyGetsOut(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.WEST, Size.MARKET);
        ServerPlayer player = town.player("Ansel", town.byTheDesk());
        town.says(player, ASK + "tower.help");
        BlockPos gap = Plan.gap(town.frame);
        town.stage.when(() -> player.getInventory().contains(Mayor::last), () -> {
            helper.assertTrue(town.stage.level.isEmptyBlock(gap) && !Stage.free(town.stage.level, gap.below()), "there is no gap for the stone");
            town.stage.level.setBlockAndUpdate(gap, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        });
        town.stage.when(town.village::builds, () -> town.stage.level.setDayTime(MORNING));
        town.stage.when(() -> town.village.size() == Size.TOWER, () -> {
            player.setPos(Vec3.atBottomCenterOf(Plan.gathering(town.frame)));
            helper.assertFalse(town.village.doomed(Level.TICKS_PER_DAY * 2L + Stage.NIGHT), "the dragon comes in the second night already");
            town.stage.level.setDayTime(Level.TICKS_PER_DAY * 3L + 15000);
            town.stage.when(DragonNight::burns, () -> helper.assertTrue(Townsfolk.villagers(town.stage.level, town.frame).stream().allMatch(villager -> villager.blockPosition().closerThan(Plan.gathering(town.frame), 20)), "somebody is still inside when it burns"));
        });
        town.stage.when(() -> town.village.charred() && !DragonNight.burns(), () -> {
            helper.assertTrue(town.chimneys() == 96, "only " + town.chimneys() + " chimneys still stand");
            helper.assertTrue(Townsfolk.villagers(town.stage.level, town.frame).size() == 11 && town.people(Who.MAYOR) == 1, "somebody died");
            helper.assertTrue(town.stage.level.getBlockState(Plan.own(town.frame).at(2, 1, -2)).getBlock() instanceof BedBlock, "the player's house burned too");
            helper.assertTrue(Plan.glow(town.frame, Size.TOWER).stream().noneMatch(at -> town.holds(at, Blocks.LIGHT)), "it glows although the fire is out");
            helper.assertTrue(player.isAlive() && Plan.homes(Size.TOWER).stream().noneMatch(home -> town.stage.level.getBlockState(home.bed(town.frame)).getBlock() instanceof BedBlock), "a house still stands");
            player.setPos(Vec3.atBottomCenterOf(Plan.gathering(town.frame)));
            town.stage.when(() -> heard(player).contains("mayor.wayfarer.burned.outside"), helper::succeed);
        });
    }

    @GameTest(template = "empty", batch = "village_far", timeoutTicks = LONG)
    public static void farAwayTheThreeRoarsAreHeardAndTheVillageIsFoundBurned(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.NORTH, Size.TOWER);
        ServerPlayer player = town.player("Ansel", town.stage.at(1000, 0));
        town.stage.level.setDayTime(Level.TICKS_PER_DAY * 4L + 1000);
        town.stage.when(() -> heard(player).contains("village.wayfarer.far"), () -> town.stage.when(town.village::charred, () -> {
            helper.assertTrue(town.village.burned() && town.chimneys() == 96, "it has not burned");
            helper.succeed();
        }));
    }

    @GameTest(template = "empty", batch = "village_asked_for", timeoutTicks = LONG)
    public static void onceTheTruthIsKnownTheDragonWaitsThreeMoreNightsAndTheMayorBelievesIt(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.NORTH, Size.TOWER);
        BlockPos fire = town.stage.middle.offset(100, 1, 0);
        town.stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        ServerPlayer player = town.player("Ansel", Vec3.atBottomCenterOf(fire.east(2)));
        List.of("voice.first", "village.met.small").forEach(town.stage.trip::say);
        town.stage.truth.know();
        town.stage.burned.tell(Houses.TWENTY, 0);
        town.stage.level.setDayTime(Level.TICKS_PER_DAY * 2L + Stage.AFTERNOON);
        town.says(player, "dragon.wayfarer.ask.village", "dragon.wayfarer.ask.smoke", "dragon.wayfarer.ask.enough");
        town.stage.when(() -> heard(player).contains("dragon.wayfarer.enough"), () -> {
            helper.assertTrue(heard(player).contains("dragon.wayfarer.village.tower"), "it does not say what would help");
            helper.assertTrue(!town.village.doomed(Level.TICKS_PER_DAY * 4L + Stage.NIGHT) && town.village.doomed(Level.TICKS_PER_DAY * 5L + Stage.NIGHT), "it does not wait three nights");
            player.setPos(town.byTheDesk());
            town.says(player, ASK + "down", ASK + "dragon", ASK + "stay");
        });
        town.stage.when(town.village::lowers, () -> {
            helper.assertTrue(heard(player).contains("mayor.wayfarer.dragon.tower") && !town.village.doomed(Level.TICKS_PER_DAY * 9L + Stage.NIGHT), "he does not listen, or the dragon still comes");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "village_talked_out", timeoutTicks = LONG)
    public static void evenWithTheTowerUpHeCanBeTalkedOutOfIt(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.NORTH, Size.TOWER);
        ServerPlayer player = town.player("Ansel", town.byTheDesk());
        town.stage.trip.say("agreement");
        town.says(player, ASK + "chimneys", ASK + "down", ASK + "agreement", ASK + "stay");
        town.stage.when(town.village::lowers, () -> {
            helper.assertTrue(heard(player).contains("mayor.wayfarer.chimneys.tower"), "he does not say how many there are");
            town.stage.level.setDayTime(MORNING);
        });
        town.stage.when(() -> town.village.treeStands(), () -> {
            helper.assertTrue(Stage.free(town.stage.level, Plan.gap(town.frame)) && !town.village.doomed(Level.TICKS_PER_DAY * 9L + Stage.NIGHT), "the tower still stands, or the dragon still comes");
            town.stage.when(() -> heard(player).contains("mayor.wayfarer.content.tree"), helper::succeed);
        });
    }

    @GameTest(template = "empty", batch = "village_small", timeoutTicks = LONG)
    public static void whoTalksHimOutOfTheWallKeepsTheVillageSmallAndGetsTheHouse(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.NORTH, Size.SMALL);
        ServerPlayer player = town.player("Ansel", town.byTheDesk());
        town.says(player, ASK + "wall.no", ASK + "nice", ASK + "stay");
        town.stage.when(town.village::content, () -> {
            helper.assertTrue(heard(player).contains("mayor.wayfarer.own") && !heard(player).contains("mayor.wayfarer.wall.task"), "there is no house for the player");
            town.stage.level.setDayTime(MORNING);
            town.stage.when(() -> heard(player).contains("mayor.wayfarer.content.small"), () -> {
                helper.assertTrue(town.village.size() == Size.SMALL && !town.village.builds(), "it grows all the same");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "village_kept", timeoutTicks = LONG)
    public static void aReloadKeepsTheVillageAsItIs(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        Village village = stage.village;
        village.place(new Frame(stage.middle, Direction.EAST));
        village.helped(7000);
        village.grows();
        village.help();
        village.bring(12);
        village.boarDies(7000);
        Village kept = Village.load(village.save(new CompoundTag(), stage.level.registryAccess()), stage.level.registryAccess());
        helper.assertTrue(kept.place().equals(village.place()) && kept.size() == Size.WALL && kept.helps() && kept.stones() == 12 && kept.boarDead() && kept.plants(Level.TICKS_PER_DAY) && !kept.doomed(Long.MAX_VALUE), "something is forgotten: " + kept.save(new CompoundTag(), stage.level.registryAccess()));
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "village_field", timeoutTicks = LONG)
    public static void theBoarDigsInTheFieldAndOnceHeIsGoneItGrowsAgain(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.NORTH, Size.SMALL);
        Village fresh = new Village();
        fresh.place(town.frame);
        fresh.made();
        fresh.makeField();
        fresh.makeRoad(town.frame.origin());
        town.stage.level.getServer().overworld().getDataStorage().set(Village.NAME, fresh);
        ServerPlayer player = town.player("Ansel", town.byTheDesk());
        player.setInvulnerable(true);
        long before = wheat(town);
        town.stage.when(() -> !town.stage.near(BoarKing.class).isEmpty(), () -> town.stage.after(60, () -> {
            helper.assertTrue(town.stage.near(BoarKing.class).size() == 1, "there is more than one");
            town.stage.near(BoarKing.class).getFirst().kill();
            helper.assertTrue(town.stage.near(ItemEntity.class).stream().filter(item -> item.getItem().is(Things.OLD_LANCE.get())).count() == 1 && fresh.boarDead(), "he leaves no lance");
            town.stage.level.setDayTime(MORNING);
            town.stage.after(60, () -> {
                helper.assertTrue(wheat(town) > before * 3 / 2, "the field lies as he left it: " + before + " and " + wheat(town));
                helper.assertTrue(town.stage.near(BoarKing.class).isEmpty(), "he comes back");
                helper.succeed();
            });
        }));
    }

    private static long wheat(Town town) {
        BlockPos field = Plan.field(town.frame);
        return BlockPos.betweenClosedStream(field.offset(-20, -6, -20), field.offset(20, 6, 20)).filter(at -> town.stage.level.getBlockState(at).getBlock() instanceof CropBlock).count();
    }
}
