package io.github.roman16.wayfarer.coast;

import static io.github.roman16.wayfarer.trip.Stage.AFTERNOON;
import static io.github.roman16.wayfarer.trip.Stage.count;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Shards;
import io.github.roman16.wayfarer.trip.Stage;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class CoastTests {
    private static final int LONG = 6000;
    private static final int SHORT = 1200;
    private static final int[] BEDS = {3, 2, 2, 2};

    private CoastTests() {}

    @GameTest(template = "empty", batch = "coast_stands", timeoutTicks = SHORT)
    public static void theSeaStandsAroundTheVillageWhateverIsPouredOrDug(GameTestHelper helper) {
        Bay bay = new Bay(helper, AFTERNOON);
        bay.stage.player("Ansel", bay.below(10), 0);
        helper.assertTrue(bay.wet() == 0, bay.wet() + " blocks of water stand in the village");
        BlockPos poured = BlockPos.containing(bay.hollow.line(18, 4));
        bay.level.setBlockAndUpdate(poured, Blocks.WATER.defaultBlockState());
        Direction side = bay.hollow.gate().getClockWise();
        BlockPos wall = bay.hollow.middle().relative(side, (int) bay.hollow.wall(side) - 1);
        for (int down = 0; down < 2; down++) {
            bay.level.destroyBlock(wall.below(down), false);
        }
        bay.level.setBlockAndUpdate(wall.above().relative(side, 2), Blocks.STONE.defaultBlockState());
        bay.level.destroyBlock(wall.above().relative(side, 2), false);
        bay.stage.after(200, () -> {
            helper.assertTrue(bay.wet() <= 1, "the sea ran in, " + bay.wet() + " blocks of it");
            helper.assertTrue(bay.level.getFluidState(wall).isEmpty() && bay.level.getFluidState(wall.below()).isEmpty(), "water runs into what was dug at the wall");
            helper.assertFalse(bay.level.getFluidState(wall.above().relative(side, 2)).isEmpty(), "the sea leaves a hole where a block was broken");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "coast_once", timeoutTicks = LONG)
    public static void whoTakesTheShardAtOnceLetsTheSeaInAndEverybodyGetsOut(GameTestHelper helper) {
        Bay bay = new Bay(helper, AFTERNOON);
        ServerPlayer player = bay.stage.player("Ansel", bay.below(3), 0);
        bay.stage.rests(player, Harbour.fire(bay.hollow));
        Tide.touch(bay.level, Harbour.shard(bay.hollow), player);
        helper.assertTrue(bay.coast.shard() == Region.Shard.OPEN && heard(player).contains("coast.wayfarer.trembles"), "one touch is enough, without a warning");
        bay.stage.after(20, () -> {
            Tide.touch(bay.level, Harbour.shard(bay.hollow), player);
            helper.assertTrue(bay.coast.shard() == Region.Shard.TAKEN && player.getMainHandItem().is(Things.COAST_SHARD_IN_HAND.get()), "the shard is not in the hand");
            helper.assertFalse(bay.coast.gift(), "the gift is there before the shard is out of the village");
            player.setPos(Vec3.atBottomCenterOf(Harbour.fire(bay.hollow).offset(1, 0, 1)));
            bay.stage.after(120, () -> player.setPos(bay.hollow.line(-40, 0).add(0, Hollow.SEA - bay.hollow.middle().getY() + 1, 0)));
        });
        bay.stage.when(bay.coast::drowned, () -> {
            helper.assertTrue(bay.air() == 0, bay.air() + " blocks of air are left in the sea");
            bay.stage.after(20, () -> {
                helper.assertTrue(bay.folk().size() == Family.everyone().size() && bay.folk().stream().allMatch(person -> person.getY() > Hollow.SEA), "somebody is still in the sea: " + bay.folk().stream().filter(person -> person.getY() <= Hollow.SEA).map(Person::who).toList());
                helper.assertTrue(bay.coast.gift(), "nobody learns to breathe under water");
                helper.assertTrue(bay.stage.wakes(player).getY() > Hollow.SEA, "who dies now wakes at a fire under water");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "coast_left", timeoutTicks = SHORT)
    public static void whoLeavesTheShardLeavesTheVillageAsItIs(GameTestHelper helper) {
        Bay bay = new Bay(helper, AFTERNOON);
        ServerPlayer player = bay.stage.player("Ansel", bay.below(6), 0);
        bay.stage.when(bay.coast::shardSeen, () -> {
            Shards.leave(bay.level.getServer(), bay.coast);
            bay.stage.after(200, () -> {
                helper.assertTrue(bay.wet() == 0 && bay.level.getBlockState(Harbour.shard(bay.hollow)).is(Things.COAST_SHARD.get()), "the village changes though the shard is left");
                helper.succeed();
            });
        });
    }

    private static void answers(Bay bay, ServerPlayer player, String answer) {
        bay.stage.each(() -> {
            if (offered(player).contains(answer)) {
                Talks.answer(player, offered(player).indexOf(answer));
            }
        });
    }

    private static void houses(Bay bay, ServerPlayer player, int most) {
        answers(bay, player, "measurer.wayfarer.ask.ours");
        for (int each = 0; each < most; each++) {
            Cliffs.house(bay.level, bay.plot(each), BEDS[each]);
        }
    }

    @GameTest(template = "empty", batch = "coast_moved", timeoutTicks = LONG)
    public static void fourHousesOnTheCliffMoveTheWholeVillage(GameTestHelper helper) {
        Bay bay = new Bay(helper, AFTERNOON);
        ServerPlayer player = bay.stage.player("Ansel", bay.above(0), 0);
        houses(bay, player, 4);
        bay.stage.when(bay.coast::everyoneMoved, () -> player.setPos(Vec3.atBottomCenterOf(bay.coast.home(Family.HERS).orElseThrow().step())));
        bay.stage.when(() -> bay.coast.everyoneMoved() && bay.stage.trip.said("coast.all"), () -> {
            helper.assertTrue(bay.folk().stream().allMatch(person -> person.getY() > Hollow.SEA), "somebody still lives below");
            helper.assertTrue(heard(player).contains("coast.wayfarer.crooked") && heard(player).contains("coast.wayfarer.dry"), "the first family says nothing about its house");
            player.setPos(bay.below(3));
            bay.take(player);
        });
        bay.stage.when(bay.coast::drowned, () -> {
            player.setPos(bay.above(0));
            bay.stage.when(() -> bay.stage.trip.said("coast.after") && bay.coast.isSettled(), () -> {
                helper.assertTrue(heard(player).contains("fisherwoman.wayfarer.wet") && !heard(player).contains("fisherwoman.wayfarer.leave"), "they mourn although nobody lost their home");
                helper.assertTrue(heard(player).stream().filter("measurer.wayfarer.moved"::equals).count() < 2, "Grandpa repeats himself");
                helper.assertTrue(List.of(Family.values()).stream().allMatch(bay.coast::moved), "a hut replaces a house the player built");
                helper.succeed();
            });
            bay.stage.when(() -> bay.stage.trip.said("coast.after") && heard(player).contains("child.wayfarer.still"), () -> player.setPos(bay.above(0).add(80, 0, 0)));
        });
    }

    @GameTest(template = "empty", batch = "coast_blocked", timeoutTicks = LONG)
    public static void whoIsStoppedOnTheWayUpStillArrivesAtTheNewHouse(GameTestHelper helper) {
        Bay bay = new Bay(helper, AFTERNOON);
        Hollow hollow = bay.hollow;
        for (int aside = -36; aside <= 36; aside++) {
            for (int up = -4; up < 10; up++) {
                BlockPos wall = BlockPos.containing(hollow.line(hollow.shore() + 2, aside)).atY(Hollow.SEA + up);
                bay.level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            }
        }
        ServerPlayer player = bay.stage.player("Ansel", bay.above(0), 0);
        houses(bay, player, 1);
        bay.stage.until(() -> helper.assertTrue(heard(player).contains("child.wayfarer.arrives"), "they stand at " + bay.folk().stream().map(person -> person.who() + " " + person.blockPosition().toShortString()).toList()));
    }

    @GameTest(template = "empty", batch = "coast_half", timeoutTicks = LONG)
    public static void aMoveThatIsHalfDoneKeepsTheHousesAndGivesTheOthersHuts(GameTestHelper helper) {
        Bay bay = new Bay(helper, AFTERNOON);
        ServerPlayer player = bay.stage.player("Ansel", bay.above(0), 0);
        houses(bay, player, 1);
        bay.stage.when(() -> bay.coast.moved(Family.CHILDS), () -> {
            player.setPos(bay.below(3));
            bay.take(player);
        });
        bay.stage.when(bay.coast::drowned, () -> {
            player.setPos(bay.above(0));
            bay.stage.when(() -> bay.stage.trip.said("coast.after"), () -> player.setPos(bay.above(0).add(80, 0, 0)));
            bay.stage.when(bay.coast::isSettled, () -> {
                helper.assertTrue(bay.coast.moved(Family.CHILDS) && bay.level.getBlockState(bay.plot(0).offset(0, 0, 2)).is(Blocks.SPRUCE_DOOR), "the finished house is gone");
                helper.assertTrue(List.of(Family.BUILDERS, Family.HERS, Family.TWINS).stream().allMatch(family -> bay.coast.home(family).filter(home -> home.built() && House.look(bay.level, home.beds().getFirst()).verdict() == House.Verdict.STANDS).isPresent()), "a family has no hut to sleep in");
                helper.assertTrue(bay.coast.pond().isPresent(), "the child digs no pond");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "coast_reload", timeoutTicks = LONG)
    public static void aWorldThatIsClosedWhileTheSeaComesInGoesOnFromThere(GameTestHelper helper) {
        Bay bay = new Bay(helper, AFTERNOON);
        ServerPlayer player = bay.stage.player("Ansel", bay.below(3), 0);
        bay.take(player);
        bay.stage.when(() -> bay.coast.fallen() > 0.3, () -> {
            double fallen = bay.coast.fallen();
            Coast again = Coast.load(bay.coast.save(new CompoundTag(), bay.level.registryAccess()), bay.level.registryAccess());
            Tide.stopped(null);
            Rounds.forget();
            bay.level.getDataStorage().set(Coast.NAME, again);
            helper.assertTrue(again.fallen() == fallen && again.made() && again.hollow().equals(bay.coast.hollow()), "the world forgets how far the sea has come");
            bay.stage.when(again::drowned, () -> {
                helper.assertTrue(bay.air() == 0, bay.air() + " blocks of air are left in the sea");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "coast_houses", timeoutTicks = SHORT)
    public static void aHouseNeedsADoorARoofAndBeds(GameTestHelper helper) {
        Bay bay = new Bay(helper, AFTERNOON);
        BlockPos middle = bay.plot(0);
        BlockPos bed = middle.offset(-2, 0, -2);
        Cliffs.house(bay.level, middle, 2);
        House whole = House.look(bay.level, bed);
        helper.assertTrue(whole.verdict() == House.Verdict.STANDS && whole.beds().size() == 2, "a plain house counts as " + whole);
        verdict(bay, middle, bed, "a hole in the roof", House.Verdict.HOLE, middle.offset(1, 3, 0), Blocks.AIR);
        verdict(bay, middle, bed, "a missing pane", House.Verdict.STANDS, middle.offset(-2, 1, -3), Blocks.AIR);
        verdict(bay, middle, bed, "a roof of leaves", House.Verdict.STANDS, middle.offset(1, 3, 0), Blocks.OAK_LEAVES);
        verdict(bay, middle, bed, "a roof of slabs", House.Verdict.STANDS, middle.offset(1, 3, 0), Blocks.OAK_SLAB);
        Cliffs.house(bay.level, middle, 2);
        BlockPos door = middle.offset(0, 0, 2);
        bay.level.setBlock(door.above(), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        bay.level.setBlock(door, Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        helper.assertTrue(House.look(bay.level, bed).verdict() == House.Verdict.NO_DOOR, "a house without a door counts");
        Cliffs.house(bay.level, middle, 2);
        for (int z = -2; z <= 1; z++) {
            for (int y = 0; y < 3; y++) {
                bay.level.setBlockAndUpdate(middle.offset(-1, y, z), Blocks.OAK_PLANKS.defaultBlockState());
            }
        }
        bay.level.setBlock(middle.offset(-1, 0, 0), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        bay.level.setBlock(middle.offset(-1, 1, 0), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        House rooms = House.look(bay.level, bed);
        helper.assertTrue(rooms.verdict() == House.Verdict.STANDS && rooms.beds().size() == 2, "a house of two rooms counts as " + rooms);
        helper.succeed();
    }

    private static void verdict(Bay bay, BlockPos middle, BlockPos bed, String what, House.Verdict wanted, BlockPos at, Block block) {
        Cliffs.house(bay.level, middle, 2);
        bay.level.setBlock(at, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        House found = House.look(bay.level, bed);
        bay.helper.assertTrue(found.verdict() == wanted, "a house with " + what + " counts as " + found.verdict());
    }

    @GameTest(template = "empty", batch = "coast_guide", timeoutTicks = LONG)
    public static void grandpaSaysWhatAHouseStillLacksAndComplainsWhenOneIsTornDown(GameTestHelper helper) {
        Bay bay = new Bay(helper, AFTERNOON);
        ServerPlayer player = bay.stage.player("Ansel", bay.above(0), 0);
        answers(bay, player, "measurer.wayfarer.ask.ours");
        Cliffs.house(bay.level, bay.plot(0), 1);
        bay.stage.when(() -> heard(player).contains("measurer.wayfarer.lacks.beds"), () -> {
            helper.assertTrue(bay.coast.waiting().size() == 4, "a family moves in with one bed");
            Cliffs.house(bay.level, bay.plot(0), 2);
        });
        bay.stage.when(() -> bay.coast.waiting().size() == 3, () -> {
            Family family = List.of(Family.values()).stream().filter(bay.coast::moved).findFirst().orElseThrow();
            helper.assertTrue(family.beds() == 2, "three people move into two beds");
            bay.level.setBlockAndUpdate(bay.plot(0).offset(1, 3, 0), Blocks.AIR.defaultBlockState());
            bay.stage.when(() -> bay.stage.trip.said("coast.moved." + family) && Folk.find(bay.level, bay.hollow, family.folk().getFirst()).filter(person -> !Talks.about(person)).isPresent(), () -> {
                Person first = Folk.find(bay.level, bay.hollow, family.folk().getFirst()).orElseThrow();
                player.setPos(first.position().add(1, 0, 0));
                Speech.greet(first, player);
                bay.stage.until(() -> helper.assertTrue(heard(player).stream().anyMatch(line -> line.endsWith(".hole")) && bay.coast.moved(family), "nobody minds the hole in the roof"));
            });
        });
    }

    @GameTest(template = "empty", batch = "coast_mine", timeoutTicks = LONG)
    public static void grandpaAsksAndAHouseThatIsMineStaysMineUntilItIsOffered(GameTestHelper helper) {
        Bay bay = new Bay(helper, AFTERNOON);
        ServerPlayer player = bay.stage.player("Ansel", bay.above(0), 0);
        answers(bay, player, "measurer.wayfarer.ask.mine");
        Cliffs.house(bay.level, bay.plot(0), 2);
        bay.stage.when(() -> heard(player).contains("measurer.wayfarer.mine"), () -> bay.stage.after(400, () -> {
            helper.assertTrue(bay.coast.waiting().size() == 4 && heard(player).stream().filter("measurer.wayfarer.straight"::equals).count() == 1, "somebody moves in, or he asks again");
            Coast again = Coast.load(bay.coast.save(new CompoundTag(), bay.level.registryAccess()), bay.level.registryAccess());
            helper.assertTrue(again.refused().equals(bay.coast.refused()) && again.refused().size() == 2, "a reload forgets whose house it is");
            Person old = Folk.find(bay.level, bay.hollow, Who.MEASURER).orElseThrow();
            player.setPos(old.position().add(1, 0, 0));
            Speech.greet(old, player);
            answers(bay, player, "measurer.wayfarer.ask.after_all");
            bay.stage.when(() -> heard(player).stream().filter("measurer.wayfarer.straight"::equals).count() == 2, helper::succeed);
        }));
    }

    @GameTest(template = "empty", batch = "coast_bertha", timeoutTicks = LONG)
    public static void berthaIsFetchedOnceAndTheRodIsThanks(GameTestHelper helper) {
        Bay bay = new Bay(helper, AFTERNOON);
        ServerPlayer player = bay.stage.player("Ansel", bay.below(3), 0);
        bay.take(player);
        bay.hurry();
        bay.stage.when(() -> bay.coast.drowned() && Bertha.near(bay.level).isPresent(), () -> {
            bay.stage.trip.say("coast.after");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Bertha bertha = Bertha.near(bay.level).orElseThrow();
            helper.assertFalse(bertha.interact(player, InteractionHand.MAIN_HAND).consumesAction(), "Bertha is caught without a bucket");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            bertha.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(bertha.isRemoved() && player.getMainHandItem().is(Things.BERTHA_BUCKET.get()), "the bucket stays empty");
            bay.level.setDayTime(AFTERNOON + 24000);
            player.setPos(bay.above(0).add(80, 0, 0));
        });
        bay.stage.when(bay.coast::isSettled, () -> {
            helper.assertTrue(Bertha.near(bay.level).isEmpty(), "a second Bertha swims while the first is in the bucket");
            Person child = Folk.find(bay.level, bay.hollow, Who.CHILD).orElseThrow();
            player.setPos(child.position().add(1, 0, 0));
            Speech.greet(child, player);
        });
        bay.stage.when(() -> count(player, Things.HER_ROD.get()) == 1, () -> {
            helper.assertTrue(bay.coast.berthaBack() && count(player, Things.BERTHA_BUCKET.get()) == 0 && count(player, Items.BUCKET) == 1, "Bertha is given and kept");
            player.getInventory().add(new ItemStack(Things.BERTHA_BUCKET.get()));
            Person child = Folk.find(bay.level, bay.hollow, Who.CHILD).orElseThrow();
            bay.stage.when(() -> !Talks.about(child), () -> {
                Speech.greet(child, player);
                bay.stage.after(200, () -> {
                    helper.assertTrue(count(player, Things.HER_ROD.get()) == 1, "a second Bertha earns a second rod");
                    helper.assertTrue(bay.stage.near(Bertha.class).size() == 1, "not one Bertha but " + bay.stage.near(Bertha.class).size() + " swim in the pond");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "coast_breath", timeoutTicks = SHORT)
    public static void theCoastsGiftLetsTheWholeTeamBreatheUnderWater(GameTestHelper helper) {
        Bay bay = new Bay(helper, AFTERNOON);
        Vec3 deep = bay.hollow.line(-34, 0);
        ServerPlayer player = bay.stage.player("Ansel", deep, 0);
        ServerPlayer friend = bay.stage.player("Berta", deep.add(1, 0, 0), 0);
        bay.stage.each(() -> {
            player.setPos(deep);
            friend.setPos(deep.add(1, 0, 0));
        });
        bay.stage.after(200, () -> {
            helper.assertTrue(friend.getAirSupply() < friend.getMaxAirSupply() / 2, "they breathe under water before the shard is taken");
            bay.coast.take();
            bay.coast.give();
        });
        bay.stage.after(700, () -> {
            helper.assertTrue(List.of(player, friend).stream().allMatch(diver -> diver.getAirSupply() == diver.getMaxAirSupply() && diver.getHealth() == diver.getMaxHealth()), "somebody still drowns");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "coast_supper", timeoutTicks = LONG)
    public static void supperIsForEverybodyAtTheTable(GameTestHelper helper) {
        Bay bay = new Bay(helper, Folk.SUPPER);
        ServerPlayer player = bay.stage.player("Ansel", bay.below(5), 0);
        player.getFoodData().setFoodLevel(4);
        bay.stage.when(() -> player.getFoodData().getFoodLevel() > 12, () -> {
            helper.assertTrue(heard(player).contains("cook.wayfarer.sit"), "nobody calls them to the table");
            helper.assertTrue(Bertha.near(bay.level).isPresent(), "Bertha does not come in the evening");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "coast_keep", timeoutTicks = SHORT)
    public static void theFishermanTakesTheAnswerThatTheShardStays(GameTestHelper helper) {
        Bay bay = new Bay(helper, AFTERNOON);
        bay.coast.seeShard();
        ServerPlayer player = bay.stage.player("Ansel", bay.below(18), 0);
        String keep = "fisherman.wayfarer.ask.keep";
        bay.stage.when(() -> bay.folk().size() == Family.everyone().size(), () -> {
            Person fisherman = Folk.find(bay.level, bay.hollow, Who.FISHERMAN).orElseThrow();
            player.setPos(fisherman.position().add(1, 0, 0));
        });
        bay.stage.when(() -> offered(player).contains(keep), () -> bay.stage.after(2, () -> Talks.answer(player, offered(player).indexOf(keep))));
        bay.stage.until(() -> helper.assertTrue(bay.coast.shard() == Region.Shard.LEFT && Optional.of(bay.wet()).filter(wet -> wet == 0).isPresent(), "the shard is not left"));
    }

    private static boolean bites(ServerPlayer player) {
        return player.fishing != null && ObfuscationReflectionHelper.<Integer, FishingHook>getPrivateValue(FishingHook.class, player.fishing, "nibble") > 0;
    }

    @GameTest(template = "empty", batch = "coast_rod", timeoutTicks = SHORT)
    public static void fishBiteHerRodWithinSeconds(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        for (BlockPos at : BlockPos.betweenClosed(stage.middle.offset(-6, -1, 2), stage.middle.offset(6, 0, 14))) {
            stage.level.setBlockAndUpdate(at, Blocks.WATER.defaultBlockState());
        }
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.HER_ROD.get()));
        stage.after(10, () -> player.getMainHandItem().use(stage.level, player, InteractionHand.MAIN_HAND));
        stage.when(() -> bites(player), helper::succeed);
        stage.after(260, () -> helper.fail("nothing bites in 12 seconds, " + (player.fishing == null ? "the hook is gone" : "the hook is at " + player.fishing.position())));
    }
}
