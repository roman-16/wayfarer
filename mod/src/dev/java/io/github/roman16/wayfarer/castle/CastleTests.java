package io.github.roman16.wayfarer.castle;

import static io.github.roman16.wayfarer.trip.Stage.count;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.castle.Castle.Fate;
import io.github.roman16.wayfarer.castle.Castle.Stands;
import io.github.roman16.wayfarer.castle.Court.Hour;
import io.github.roman16.wayfarer.dragon.FlownDragon;
import io.github.roman16.wayfarer.dragon.Scorch;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.gift.Flight;
import io.github.roman16.wayfarer.jungle.Paths;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.people.Rider;
import io.github.roman16.wayfarer.region.Region.Shard;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Campfires;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Stage;
import io.github.roman16.wayfarer.trip.Walkable;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class CastleTests {
    private static final int EVENING = 12000;
    private static final int LATE = 17000;
    private static final int LONG = 9000;
    private static final int MORNING = 500;
    private static final int SHORT = 2400;
    private static final String ASK = "supper.wayfarer.ask.";

    private CastleTests() {}

    private static final class Town {
        private final Castle castle;
        private final Frame frame;
        private final GameTestHelper helper;
        private final Stage stage;

        Town(GameTestHelper helper, int time, Direction front, boolean whole) {
            this.helper = helper;
            this.stage = new Stage(helper, time);
            this.castle = stage.castle;
            this.frame = new Frame(stage.middle, front);
            castle.settle(frame);
            if (whole) {
                Hill.body(stage.level, frame).raise(stage.level, Integer.MAX_VALUE);
                Raisers.town(frame).raise(stage.level, Integer.MAX_VALUE);
            } else {
                Sketch sketch = new Sketch();
                for (int right = -Hill.RINGS[0]; right <= Hill.RINGS[0]; right++) {
                    for (int out = -Hill.RINGS[0]; out <= Hill.RINGS[0]; out++) {
                        sketch.set(frame.at(right, Hill.PLAZA, out), Blocks.STONE);
                    }
                }
                Keep.build(sketch, frame);
                sketch.raise(stage.level, Integer.MAX_VALUE);
            }
            castle.stand(Stands.TOWN);
            stage.trip.say("voice.first");
            stage.truth.know();
        }

        void rises() {
            castle.rise(7, 0);
        }

        Vec3 at(int right, int up, int out) {
            return Vec3.atBottomCenterOf(frame.at(right, Hill.PLAZA + up, out));
        }

        ServerPlayer player(String name, Vec3 at) {
            ServerPlayer player = stage.player(name, at, 0);
            player.setOnGround(true);
            return player;
        }

        Person lord() {
            return stage.person(Who.LORD);
        }

        void says(ServerPlayer player, List<String> keys) {
            if (!keys.isEmpty()) {
                stage.when(() -> offered(player).contains(keys.getFirst()), () -> stage.after(2, () -> {
                    Talks.answer(player, offered(player).indexOf(keys.getFirst()));
                    stage.after(2, () -> says(player, keys.subList(1, keys.size())));
                }));
            }
        }

        void greets(ServerPlayer player, Who who) {
            stage.when(() -> stage.person(who) != null, () -> stage.after(20, () -> Courtiers.greet(stage.person(who), player)));
        }

        void napping(Runnable then) {
            stage.when(() -> Nights.nods() && lord() != null, then);
        }

        long here(Who who) {
            return stage.near(Person.class).stream().filter(person -> person.who() == who).count();
        }
    }

    @GameTest(template = "empty", batch = "castle_reached", timeoutTicks = SHORT)
    public static void everyHouseEveryBedAndTheWholeCastleAreReachedOnFoot(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.NORTH, true);
        ServerLevel level = town.stage.level;
        town.rises();
        Keep.gate(town.frame).forEach(at -> level.setBlock(at, Blocks.AIR.defaultBlockState(), Works.FLAGS));
        BlockPos gate = town.frame.at(0, 1, 97);
        BlockPos court = town.frame.at(0, Hill.PLAZA + 1, 15);
        helper.assertTrue(Walkable.reaches(level, gate, court, 200, 1), "nobody gets from the gate to the court, only to " + Walkable.nearest(level, gate, court, 200).subtract(town.frame.origin()));
        List<String> shut = new ArrayList<>();
        for (House house : House.all()) {
            if (!Walkable.reaches(level, gate, house.step(town.frame), 200, 1)) {
                shut.add("no way to the house at " + house.right() + " " + house.out());
            } else if (!Walkable.reaches(level, house.step(town.frame), house.bed(town.frame), 14, 1.8)) {
                shut.add("no way to the bed in the house at " + house.right() + " " + house.out());
            }
        }
        helper.assertTrue(shut.isEmpty(), shut.size() + " of " + House.all().size() + ": " + shut);
        for (BlockPos goal : List.of(Keep.headOfTable(town.frame).relative(town.frame.right(), 2), Keep.guestBed(town.frame, 0).relative(town.frame.back(), 2), Keep.armchair(town.frame).relative(town.frame.back()), Keep.fireside(town.frame).relative(town.frame.back()), Keep.helmets(town.frame).relative(town.frame.front()), Keep.bench(town.frame).relative(town.frame.front()), Keep.tinCrown(town.frame).relative(town.frame.front()))) {
            BlockPos near = Walkable.nearest(level, court, goal, 40);
            helper.assertTrue(near.closerThan(goal, 1.5), "nobody gets from the court to " + goal.subtract(town.frame.origin()) + ", only to " + near.subtract(town.frame.origin()));
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "castle_day", timeoutTicks = LONG)
    public static void theTownLivesFromTheFirstDayAndTheCastleStaysShut(GameTestHelper helper) {
        Town town = new Town(helper, MORNING, Direction.EAST, true);
        ServerPlayer player = town.player("Ansel", Vec3.atBottomCenterOf(Market.well(town.frame).above(5)));
        town.stage.when(() -> town.here(Who.BAKER) == 1 && town.here(Who.GATEKEEPER) == 1 && town.stage.near(Villager.class).size() == 6, () -> {
            helper.assertTrue(town.lord() == null, "the lord is at home before his beam rises");
            helper.assertTrue(Keep.gate(town.frame).stream().allMatch(at -> town.stage.level.getBlockState(at).is(Blocks.IRON_BARS)), "the castle stands open");
            town.greets(player, Who.STEWARD);
            player.setPos(town.at(4, 1, 15));
            town.stage.when(() -> heard(player).stream().anyMatch(line -> line.startsWith("steward.wayfarer.rests")), () -> {
                player.setPos(town.stage.person(Who.BAKER).position().add(1, 0, 0));
                town.greets(player, Who.BAKER);
                town.says(player, List.of("baker.wayfarer.ask.bread"));
                int had = count(player, Items.BREAD);
                town.stage.when(() -> count(player, Items.BREAD) == had + 4, () -> {
                    helper.assertFalse(offered(player).contains("baker.wayfarer.ask.bread"), "he bakes without end");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "castle_evening", timeoutTicks = LONG)
    public static void everyEveningItCirclesThreeTimesAndBeforeTheTruthTheVoiceIsSilent(GameTestHelper helper) {
        Town town = new Town(helper, 11900, Direction.SOUTH, true);
        Truth nobody = new Truth();
        town.stage.level.getDataStorage().set(Truth.NAME, nobody);
        ServerPlayer player = town.player("Ansel", town.at(0, 1, 18));
        BlockPos fire = town.frame.at(3, Hill.PLAZA + 1, 20);
        town.stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        int[] talks = {0};
        town.stage.when(Vigil::flies, () -> {
            talks[0] = (int) heard(player).stream().filter(line -> line.startsWith("voice.")).count();
            town.stage.when(() -> House.all().stream().flatMap(house -> house.shutters(town.frame).stream()).filter(at -> town.stage.level.getBlockState(at).is(Blocks.SPRUCE_TRAPDOOR)).count() > 300, () -> {
                Person baker = town.stage.person(Who.BAKER);
                helper.assertTrue(baker.position().distanceTo(Vec3.atBottomCenterOf(Keep.show(town.frame))) < 3 && baker.getItemBySlot(EquipmentSlot.HEAD).is(Things.TIN_CROWN_ITEM.get()), "nobody stands on the tower, the baker is at " + baker.blockPosition().subtract(town.frame.origin()));
                helper.assertTrue(heard(player).stream().filter(line -> line.startsWith("voice.")).count() == talks[0], "the voice talks while the dragon is overhead: " + heard(player));
                town.stage.after(3200, () -> helper.assertFalse(Vigil.flies(), "it never leaves, at " + town.stage.level.getDayTime() + " after " + Vigil.circled() + " rounds"));
                town.stage.when(() -> !Vigil.flies(), () -> town.stage.when(() -> House.all().stream().flatMap(house -> house.shutters(town.frame).stream()).noneMatch(at -> town.stage.level.getBlockState(at).is(Blocks.SPRUCE_TRAPDOOR)), () -> {
                    helper.assertTrue(town.stage.near(Scorch.class).isEmpty(), "something burns");
                    helper.succeed();
                }));
            });
        });
    }

    @GameTest(template = "empty", batch = "castle_supper", timeoutTicks = LONG)
    public static void whoTranslatesWellIsHandedTheCrownAndCanAskTheDragonToStay(GameTestHelper helper) {
        Town town = new Town(helper, EVENING, Direction.WEST, false);
        town.rises();
        ServerPlayer player = town.player("Ansel", town.at(2, 1, 2));
        ServerPlayer friend = town.player("Berta", town.at(3, 1, 4));
        town.greets(player, Who.LORD);
        town.says(player, List.of(ASK + "knew", ASK + "light", ASK + "hears", ASK + "smells", ASK + "round.1.dry", ASK + "round.2.true", ASK + "round.3.true", ASK + "round.4.true", ASK + "round.5.true", ASK + "take", "verdict.wayfarer.ask.why", "verdict.wayfarer.ask.stay"));
        town.stage.when(() -> town.castle.shard() == Shard.TAKEN, () -> {
            helper.assertTrue(count(player, Things.CASTLE_SHARD_IN_HAND.get()) == 1 && town.castle.gift() && heard(friend).contains("supper.wayfarer.baker.tells"), "the crown is not handed over, or the friend hears nothing");
            helper.assertTrue(town.castle.fate() == Fate.ASKED, "the dragon has decided at once");
        });
        town.stage.when(() -> town.castle.fate() == Fate.SPARED, () -> {
            helper.assertTrue(town.lord() != null, "he is gone the moment the crown is");
            town.stage.level.setDayTime(Level.TICKS_PER_DAY + Stage.AFTERNOON);
            town.stage.when(() -> town.here(Who.NEW_LORD) == 1 && town.here(Who.NEW_BAKER) == 1 && town.lord() == null && town.here(Who.BAKER) == 0, () -> {
                town.stage.level.setDayTime(Level.TICKS_PER_DAY + EVENING);
                town.stage.when(() -> town.stage.person(Who.NEW_LORD).position().distanceTo(Vec3.atBottomCenterOf(Keep.show(town.frame))) < 2, () -> town.stage.after(20, () -> {
                    Person waves = town.stage.person(Who.NEW_LORD);
                    helper.assertTrue(waves.getItemBySlot(EquipmentSlot.HEAD).is(Things.TIN_CROWN_ITEM.get()) && waves.getMainHandItem().isEmpty(), "the new lord stands on the tower without his crown or with a sword");
                    helper.succeed();
                }));
            });
        });
    }

    @GameTest(template = "empty", batch = "castle_lies", timeoutTicks = LONG)
    public static void whoLiesTwiceIsFoundOutAndBroughtToBed(GameTestHelper helper) {
        Town town = new Town(helper, EVENING, Direction.NORTH, false);
        town.rises();
        ServerPlayer player = town.player("Ansel", town.at(2, 1, 2));
        town.greets(player, Who.LORD);
        town.says(player, List.of(ASK + "soup", ASK + "crown", ASK + "hears", ASK + "silence", ASK + "round.1.lie", ASK + "round.2.lie"));
        town.stage.when(() -> heard(player).contains("supper.wayfarer.stay.beds"), () -> town.stage.when(() -> Nights.guest(town.frame, player.position()), () -> {
            helper.assertTrue(heard(player).contains("supper.wayfarer.found") && town.castle.shard() == Shard.OPEN && town.stage.truth.regard() < 0, "nobody minds the lies");
            town.stage.level.setDayTime(13300);
            town.stage.when(() -> Court.hour(town.stage.level, town.castle) == Hour.NIGHT && Nights.guards(town.stage.level, town.frame).size() == 4, () -> town.stage.after(100, () -> {
                helper.assertTrue(Nights.guest(town.frame, player.position()) && !town.castle.caught(town.stage.level.getDayTime()), "a guest is caught in their own room");
                helper.succeed();
            }));
        }));
    }

    @GameTest(template = "empty", batch = "castle_left", timeoutTicks = LONG)
    public static void whoLeavesHimTheCrownCanComeBackForItTheNextEvening(GameTestHelper helper) {
        Town town = new Town(helper, EVENING, Direction.EAST, false);
        town.rises();
        ServerPlayer player = town.player("Ansel", town.at(2, 1, 2));
        town.greets(player, Who.LORD);
        town.says(player, List.of(ASK + "soup", ASK + "light", ASK + "keep"));
        town.stage.when(() -> town.castle.shard() == Shard.LEFT, () -> {
            helper.assertTrue(town.castle.done() && !town.castle.gift() && town.castle.fate() == Fate.ASKED, "the deal does not stand");
            town.stage.level.setDayTime(Level.TICKS_PER_DAY * 3L + EVENING);
            town.stage.after(200, () -> {
                town.greets(player, Who.LORD);
                town.says(player, List.of(ASK + "hears", ASK + "smells", ASK + "round.1.true", ASK + "round.2.dry", ASK + "round.3.dry", ASK + "round.4.dry", ASK + "round.5.dry", ASK + "take"));
            });
            town.stage.when(() -> town.castle.shard() == Shard.TAKEN, helper::succeed);
        });
    }

    @GameTest(template = "empty", batch = "castle_steal", timeoutTicks = LONG)
    public static void whoPutsSomethingOnHisHeadInTimeHasTheCrownAndNobodyNoticesBeforeBreakfast(GameTestHelper helper) {
        Town town = new Town(helper, LATE, Direction.SOUTH, false);
        town.rises();
        ServerPlayer player = town.player("Ansel", town.at(9, 1, 20));
        player.setShiftKeyDown(true);
        town.napping(() -> {
            Nights.guards(town.stage.level, town.frame).forEach(guard -> guard.moveTo(town.at(-12, 1, 20)));
            player.setPos(town.lord().position().add(0.8, -0.5, 0));
            Courtiers.greet(town.lord(), player);
            helper.assertTrue(heard(player).contains("castle.wayfarer.hair") && town.castle.shard() == Shard.OPEN, "the crown comes off for nothing");
            player.getInventory().add(new ItemStack(Things.TIN_CROWN_ITEM.get()));
            Courtiers.greet(town.lord(), player);
            helper.assertTrue(town.castle.shard() == Shard.TAKEN && count(player, Things.CASTLE_SHARD_IN_HAND.get()) == 1 && count(player, Things.TIN_CROWN_ITEM.get()) == 0, "he keeps it");
            helper.assertTrue(town.lord().getItemBySlot(EquipmentSlot.HEAD).is(Things.TIN_CROWN_ITEM.get()) && Court.hour(town.stage.level, town.castle) == Hour.NIGHT, "somebody notices");
            player.setPos(town.at(0, 1, 23));
            town.stage.when(() -> heard(player).contains("verdict.wayfarer.last"), helper::succeed);
        });
    }

    @GameTest(template = "empty", batch = "castle_dawn", timeoutTicks = LONG)
    public static void whoStillSneaksAboutWhenDayBreaksWakesInTheirOwnBed(GameTestHelper helper) {
        Town town = new Town(helper, 22600, Direction.WEST, false);
        town.castle.sups(22600);
        town.rises();
        ServerPlayer player = town.player("Ansel", town.at(-8, 1 + Keep.STOREY, -8));
        player.setShiftKeyDown(true);
        town.stage.each(() -> Nights.guards(town.stage.level, town.frame).forEach(guard -> guard.moveTo(town.at(-12, 1, 20))));
        town.stage.when(() -> Nights.guest(town.frame, player.position()), () -> {
            helper.assertTrue(town.stage.level.getDayTime() >= 23000 && town.castle.caughtEver(), "it is still night");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "castle_caught", timeoutTicks = LONG)
    public static void whoIsSeenByAGuardWakesInTheirOwnBedAndHearsOfItInTheMorning(GameTestHelper helper) {
        Town town = new Town(helper, LATE, Direction.NORTH, false);
        town.rises();
        ServerPlayer player = town.player("Ansel", town.at(0, 1, 24));
        town.stage.when(() -> Nights.guards(town.stage.level, town.frame).size() == 4, () -> {
            Rider guard = Nights.guards(town.stage.level, town.frame).stream().filter(each -> each.getY() > town.frame.origin().getY() + Keep.floor(1)).findFirst().orElseThrow();
            town.stage.each(() -> {
                if (!town.castle.caught(town.stage.level.getDayTime())) {
                    player.setPos(guard.position().add(Vec3.directionFromRotation(0, guard.getYHeadRot()).scale(2)));
                }
            });
        });
        town.stage.when(() -> town.castle.caught(town.stage.level.getDayTime()), () -> town.stage.when(() -> Nights.guest(town.frame, player.position()), () -> {
            helper.assertTrue(heard(player).contains("guard.wayfarer.bed") && Court.hour(town.stage.level, town.castle) == Hour.AWAKE && player.getHealth() == player.getMaxHealth(), "the guards are not polite");
            town.stage.level.setDayTime(Level.TICKS_PER_DAY + MORNING);
            player.setPos(town.at(1, 1, 16));
            town.stage.after(100, () -> town.greets(player, Who.LORD));
            town.stage.when(() -> heard(player).contains("lord.wayfarer.court.caught"), helper::succeed);
        }));
    }

    @GameTest(template = "empty", batch = "castle_duel", timeoutTicks = LONG)
    public static void threeGoodHitsKnockTheCrownOffAndWhoPicksItUpHasIt(GameTestHelper helper) {
        Town town = new Town(helper, Level.TICKS_PER_DAY + MORNING, Direction.EAST, false);
        town.castle.sups(EVENING);
        town.rises();
        ServerPlayer player = town.player("Ansel", town.at(0, 1, 17));
        ServerPlayer friend = town.player("Berta", town.at(0, 1, 40).add(0, 3, 0));
        friend.setNoGravity(true);
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, LONG, 4));
        town.greets(player, Who.LORD);
        town.says(player, List.of("lord.wayfarer.ask.duel"));
        town.stage.when(() -> Duelist.in(town.stage.level, town.frame).isPresent(), () -> town.stage.after(5, () -> {
            Duelist duelist = Duelist.in(town.stage.level, town.frame).orElseThrow();
            duelist.take(Duelist.Stance.GUARDS);
            Vec3 ahead = Vec3.directionFromRotation(0, duelist.getYRot()).scale(2);
            player.setPos(duelist.position().add(ahead));
            helper.assertFalse(duelist.hurt(player.damageSources().playerAttack(player), 8), "a blow from the front gets past his shield");
            player.setPos(duelist.position().subtract(ahead));
            helper.assertTrue(duelist.hurt(player.damageSources().playerAttack(player), 1) && duelist.slips() == 1 && duelist.stance() == Duelist.Stance.GRABS, "a blow from behind does nothing");
            town.stage.after(10, () -> {
                helper.assertTrue(duelist.hurt(player.damageSources().playerAttack(player), 1) && duelist.stance() == Duelist.Stance.SHOVES, "he is not open while he grabs for it");
                helper.assertFalse(duelist.hurt(player.damageSources().playerAttack(player), 1), "three at once will do");
                town.stage.when(() -> duelist.stance() == Duelist.Stance.OPEN, () -> town.stage.after(2, () -> {
                    helper.assertTrue(duelist.hurt(player.damageSources().playerAttack(player), 1) && !duelist.crowned(), "the crown stays on");
                    helper.assertTrue(town.castle.shard() == Shard.OPEN, "nobody has to pick it up");
                    town.stage.after(40, () -> CrownFall.lying(town.stage.level, town.frame).ifPresent(crown -> friend.setPos(crown.position())));
                    town.stage.when(() -> town.castle.shard() == Shard.TAKEN, () -> {
                        helper.assertTrue(count(friend, Things.CASTLE_SHARD_IN_HAND.get()) + count(player, Things.CASTLE_SHARD_IN_HAND.get()) == 1, "there is not one crown");
                        town.stage.when(() -> Duelist.in(town.stage.level, town.frame).isEmpty() && town.lord() != null, helper::succeed);
                    });
                }));
            });
        }));
    }

    @GameTest(template = "empty", batch = "castle_duel_lost", timeoutTicks = LONG)
    public static void whoLosesWakesAtTheirFireWithEverythingTheyHad(GameTestHelper helper) {
        Town town = new Town(helper, Level.TICKS_PER_DAY + MORNING, Direction.WEST, false);
        town.castle.sups(EVENING);
        town.rises();
        ServerPlayer player = town.player("Ansel", town.at(0, 1, 17));
        BlockPos fire = town.stage.middle.offset(70, 1, 0);
        town.stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        town.stage.rests(player, fire);
        player.getInventory().add(new ItemStack(Items.DIAMOND, 3));
        town.greets(player, Who.LORD);
        town.says(player, List.of("lord.wayfarer.ask.duel"));
        town.stage.when(() -> Duelist.in(town.stage.level, town.frame).isPresent(), () -> town.stage.after(70, () -> {
            Duelist duelist = Duelist.in(town.stage.level, town.frame).orElseThrow();
            player.setHealth(2);
            player.hurt(duelist.damageSources().mobAttack(duelist), 40);
            helper.assertTrue(player.isAlive(), "the duel kills");
            town.stage.when(() -> player.blockPosition().closerThan(fire, 5), () -> {
                helper.assertTrue(count(player, Items.DIAMOND) == 3 && heard(player).contains("duel.wayfarer.lost") && town.castle.shard() == Shard.OPEN, "something is lost for good");
                helper.succeed();
            });
        }));
    }

    @GameTest(template = "empty", batch = "castle_gate", timeoutTicks = LONG)
    public static void theCaptainWhoWasHelpedOpensASideDoorAndBringsBackWhatWasGiven(GameTestHelper helper) {
        Town town = new Town(helper, LATE, Direction.NORTH, false);
        town.rises();
        BlockPos door = Keep.sideDoor(town.frame);
        ServerPlayer player = town.player("Ansel", Vec3.atBottomCenterOf(door.relative(town.frame.left(), 4)));
        town.stage.after(60, () -> {
            helper.assertTrue(town.here(Who.CAPTAIN) == 0, "a captain nobody cut down is here");
            CompoundTag given = new CompoundTag();
            given.putUUID("owner", player.getUUID());
            given.put("item", new ItemStack(Things.LONGSWORD.get()).save(town.stage.level.registryAccess()));
            Paths.helped(town.stage.jungle, given);
        });
        town.stage.when(() -> town.here(Who.CAPTAIN) == 1, () -> {
            helper.assertFalse(town.stage.level.getBlockState(door).getValue(DoorBlock.OPEN), "the side door stands open anyway");
            town.stage.after(20, () -> SideGate.greets(town.stage.person(Who.CAPTAIN), player));
            town.stage.when(() -> town.stage.level.getBlockState(door).getValue(DoorBlock.OPEN), () -> {
                helper.assertTrue(count(player, Things.LONGSWORD.get()) == 1, "he forgot what was given");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "castle_burns", timeoutTicks = LONG)
    public static void whoIsNotListenedToSeesTheCartsLeaveAndTheEmptyTownBurnAndNothingPlayersBuilt(GameTestHelper helper) {
        Town town = new Town(helper, MORNING, Direction.WEST, true);
        town.rises();
        ServerPlayer player = town.player("Ansel", Vec3.atBottomCenterOf(town.frame.at(8, 1, 120)));
        BlockPos home = Market.well(town.frame).above(6);
        town.stage.level.setBlockAndUpdate(home, Blocks.OAK_PLANKS.defaultBlockState());
        BlockPos stall = Exodus.cart(town.stage.level, town.frame, 2).at(1, 2, 1);
        town.stage.level.setBlockAndUpdate(stall, Blocks.OAK_PLANKS.defaultBlockState());
        town.stage.truth.feels(-5);
        Court.hands(player);
        town.says(player, List.of("verdict.wayfarer.ask.stay"));
        town.stage.when(() -> town.castle.fate() == Fate.LEAVING, () -> town.stage.when(() -> Exodus.outside(town.stage.level, town.frame, Who.BAKER).size() == 1 && Exodus.outside(town.stage.level, town.frame, Who.LORD).size() == 1, () -> {
            helper.assertTrue(town.stage.level.getBlockState(stall).is(Blocks.OAK_PLANKS), "a cart stands where a player built");
            helper.assertTrue(heard(player).contains("verdict.wayfarer.no") && town.castle.lived().isEmpty(), "the town lives on");
            helper.assertTrue(Courtiers.all(town.stage.level, town.frame, Who.STEWARD).stream().noneMatch(person -> person.position().closerThan(Vec3.atCenterOf(town.frame.origin()), Hill.REACH)), "somebody is still in there");
            town.stage.level.setDayTime(Level.TICKS_PER_DAY + 14500);
            town.stage.when(() -> heard(player).contains("castle.wayfarer.roar.3"), () -> helper.assertTrue(town.castle.fate() == Fate.LEAVING, "it burns before the third roar"));
            town.stage.when(town.castle::charred, () -> {
                long roofs = House.all().stream().filter(house -> town.stage.level.getBlockState(house.frame(town.frame).at(0, house.tall() + 2, 0)).isAir()).count();
                helper.assertTrue(roofs > House.all().size() * 0.8, "only " + roofs + " roofs are gone");
                helper.assertTrue(town.stage.level.getBlockState(home).is(Blocks.OAK_PLANKS), "what a player built burns");
                helper.assertTrue(player.getHealth() == player.getMaxHealth(), "who watches from the road burns");
                town.stage.when(() -> heard(player).contains("verdict.wayfarer.burned"), helper::succeed);
            });
        }));
    }

    @GameTest(template = "empty", batch = "castle_yard", timeoutTicks = SHORT)
    public static void whoLostTheirVillageToTheSeaSellsFishByTheGate(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.SOUTH, true);
        ServerPlayer player = town.player("Ansel", Vec3.atBottomCenterOf(Market.hearth(town.frame).relative(town.frame.front(), 3)));
        town.stage.after(60, () -> {
            helper.assertTrue(town.here(Who.FISHERWOMAN) == 0, "the families are here although the sea is still out");
            town.stage.coast.take();
        });
        town.stage.when(() -> town.here(Who.FISHERWOMAN) == 1 && town.here(Who.MEASURER) == 1, () -> {
            player.setPos(town.stage.person(Who.FISHERWOMAN).position().add(1, 0, 0));
            town.stage.after(20, () -> Courtiers.fishers(town.stage.person(Who.FISHERWOMAN), player));
            town.stage.when(() -> heard(player).contains("fisherwoman.wayfarer.town"), helper::succeed);
        });
    }

    @GameTest(template = "empty", batch = "castle_fire", timeoutTicks = SHORT)
    public static void nobodyWakesAtTheCastlesOwnFires(GameTestHelper helper) {
        Town town = new Town(helper, Stage.AFTERNOON, Direction.EAST, false);
        ServerPlayer player = town.player("Ansel", town.at(-7, 1, 5));
        town.stage.after(200, () -> {
            helper.assertTrue(Campfires.near(player).isEmpty() && Campfires.last(player).filter(town.castle::indoors).isEmpty(), "the lord's fireplace is a campfire");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "castle_saved", timeoutTicks = SHORT)
    public static void whatHappenedInTheCastleIsStillTrueAfterTheWorldWasClosed(GameTestHelper helper) {
        Town town = new Town(helper, LATE, Direction.NORTH, false);
        town.rises();
        town.castle.catches(LATE);
        town.castle.sups(LATE);
        town.castle.swaps(LATE);
        town.castle.take();
        town.castle.fate(Fate.SPARED, LATE);
        Castle again = Castle.load(town.castle.save(new CompoundTag(), town.stage.level.registryAccess()), town.stage.level.registryAccess());
        helper.assertTrue(again.caught(LATE) && again.supped(LATE) && again.unnoticed(LATE) && again.fate() == Fate.SPARED && again.shard() == Shard.TAKEN && again.risen(LATE) && again.lived().equals(town.castle.lived()), "something is forgotten");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "castle_flight", timeoutTicks = LONG)
    public static void whoLiesDownAtAFireFliesUntilTheSunRisesAndWakesWhereTheyLay(GameTestHelper helper) {
        Stage stage = new Stage(helper, 14000);
        stage.truth.know();
        stage.trip.say("voice.first");
        stage.castle.settle(new Frame(stage.middle.offset(40, 0, 200), Direction.NORTH));
        stage.castle.take();
        stage.castle.give();
        stage.castle.fate(Fate.SPARED, 14000);
        stage.trip.say("voice.gift.castle");
        BlockPos fire = stage.middle.above();
        stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        ServerPlayer player = stage.player("Ansel", stage.at(2, 0), 0);
        stage.rests(player, fire);
        stage.when(() -> offered(player).contains("flight.wayfarer.ask.yes"), () -> stage.after(2, () -> Talks.answer(player, offered(player).indexOf("flight.wayfarer.ask.yes"))));
        stage.when(() -> Flight.flies(player), () -> stage.after(20, () -> {
            helper.assertTrue(player.getY() > stage.middle.getY() + 40, "the dragon sits on the ground");
            player.setShiftKeyDown(true);
            player.hurt(player.damageSources().magic(), 4);
            stage.after(10, () -> {
                helper.assertTrue(Flight.flies(player) && player.getHealth() == player.getMaxHealth(), "who leans over falls off");
                player.setShiftKeyDown(false);
            });
            stage.when(() -> offered(player).contains("flight.wayfarer.ask.place.castle.stands.two"), () -> stage.after(2, () -> Talks.answer(player, 1)));
            stage.when(() -> !Flight.flies(player), () -> stage.after(5, () -> {
                helper.assertTrue(player.blockPosition().closerThan(fire, 5) && stage.near(FlownDragon.class).isEmpty(), "nobody lies by the fire");
                helper.assertTrue(stage.level.getDayTime() % Level.TICKS_PER_DAY >= 23000, "the sun is not up");
                helper.assertTrue(heard(player).contains("flight.wayfarer.place.castle.stands.two") && !Flight.waits(player) && !player.hasEffect(MobEffects.NIGHT_VISION), "it was no night of their own");
                helper.succeed();
            }));
        }));
    }

    @GameTest(template = "empty", batch = "castle_flight_left", timeoutTicks = SHORT)
    public static void whoLeavesTheGameInTheAirStandsByTheFireAndCanFlyAnotherNight(GameTestHelper helper) {
        Stage stage = new Stage(helper, 14000);
        stage.truth.know();
        stage.castle.settle(new Frame(stage.middle.offset(40, 0, 200), Direction.NORTH));
        stage.castle.take();
        stage.castle.give();
        BlockPos fire = stage.middle.above();
        stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        ServerPlayer player = stage.player("Ansel", stage.at(2, 0), 0);
        stage.rests(player, fire);
        Flight.begins(player);
        stage.when(() -> Flight.flies(player), () -> stage.after(20, () -> {
            player.connection.disconnect(Component.literal("gone"));
            stage.after(5, () -> {
                helper.assertTrue(player.blockPosition().closerThan(fire, 5) && stage.near(FlownDragon.class).isEmpty() && Flight.waits(player), "the night is lost, at " + player.blockPosition().subtract(fire));
                helper.succeed();
            });
        }));
    }
}
