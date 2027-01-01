package io.github.roman16.wayfarer.jungle;

import static io.github.roman16.wayfarer.trip.Stage.count;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Stage;
import io.github.roman16.wayfarer.trip.Works;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class JungleTests {
    private static final int LONG = 6000;
    private static final int SHORT = 1200;
    private static final int WORLDS = 512;
    private static final String KEEP = "old_sloth.wayfarer.ask.keep";

    private JungleTests() {}

    @GameTest(template = "empty", batch = "temple_paths")
    public static void inEveryWorldFirmSlabsLeadThroughTheCrackedFloorButNeverStraight(GameTestHelper helper) {
        for (int world = 0; world < WORLDS; world++) {
            Grounds grounds = new Grounds(new BlockPos(world * 97, 70, world * -53), Direction.NORTH);
            for (int room : new int[] {0, Slabs.LAST}) {
                Set<Slabs.Slab> loose = Slabs.loose(grounds, room);
                Set<Integer> reached = new HashSet<>(Set.of(0, 1, 2, 3));
                for (int row = 1; row < Slabs.rows(room); row++) {
                    Set<Integer> next = new HashSet<>();
                    for (int column : reached) {
                        for (int step = column; step >= 0 && !loose.contains(new Slabs.Slab(room, row, step)); step--) {
                            next.add(step);
                        }
                        for (int step = column; step < 4 && !loose.contains(new Slabs.Slab(room, row, step)); step++) {
                            next.add(step);
                        }
                    }
                    helper.assertFalse(next.isEmpty(), "no way leads past row " + row + " of room " + room + " in world " + world);
                    reached = next;
                }
                for (int column = 0; column < 4; column++) {
                    int straight = column;
                    helper.assertTrue(loose.stream().anyMatch(slab -> slab.column() == straight), "column " + column + " of room " + room + " holds all the way in world " + world);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "temple_stands", timeoutTicks = LONG)
    public static void theTempleCanBeWalkedWhicheverWayItLooks(GameTestHelper helper) {
        for (Direction front : Direction.Plane.HORIZONTAL) {
            Glade glade = new Glade(helper, front);
            for (int room = 0; room <= Grounds.ROOMS; room++) {
                BlockPos start = BlockPos.containing(glade.grounds.start(room));
                helper.assertTrue(Stage.stands(glade.level, start), "nobody can stand before room " + room + " of a temple that looks " + front);
            }
            helper.assertTrue(Stage.stands(glade.level, BlockPos.containing(glade.top())), "nobody can stand at the top of a temple that looks " + front);
            helper.assertTrue(glade.level.getBlockState(glade.grounds.shard()).is(Things.JUNGLE_SHARD.get()), "no shard stands on a temple that looks " + front);
            for (int room = 0; room < Grounds.ROOMS; room++) {
                for (int along : Temple.rings(room, false)) {
                    helper.assertTrue(glade.level.getBlockState(Temple.ring(glade.grounds, room, along)).is(Rope.HOLDS), "a ring is missing in room " + room + " of a temple that looks " + front);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "temple_slab", timeoutTicks = SHORT)
    public static void whoFallsIsSpatOutIntoTheMudAndStartsAgainAtTheSameRoom(GameTestHelper helper) {
        Glade glade = new Glade(helper);
        Slabs.Slab loose = Slabs.loose(glade.grounds, Slabs.LAST).iterator().next();
        ServerPlayer player = glade.player("Ansel", glade.before());
        List<BlockPos> blocks = Slabs.blocks(glade.grounds, loose);
        glade.stage.when(() -> !Crowd.all(glade.level, glade.grounds).isEmpty(), () -> player.setPos(Slabs.middle(glade.grounds, loose)));
        glade.stage.when(() -> glade.level.isEmptyBlock(blocks.getFirst()), () -> player.setPos(player.position().subtract(0, 4, 0)));
        glade.stage.when(() -> glade.muddy(player), () -> {
            helper.assertTrue(heard(player).stream().anyMatch(line -> line.startsWith("jungle.wayfarer.falls.3")), "nobody laughs: " + heard(player));
            helper.assertTrue(player.getHealth() == player.getMaxHealth(), "the fall hurts");
            player.setPos(glade.before());
            glade.stage.after(5, () -> player.setPos(glade.grounds.at(0, Grounds.DOOR, 2, Grounds.EDGE)));
            glade.stage.when(() -> glade.room(player) == Slabs.LAST, () -> glade.stage.when(() -> blocks.stream().noneMatch(glade.level::isEmptyBlock), helper::succeed));
        });
    }

    @GameTest(template = "empty", batch = "temple_mouth", timeoutTicks = SHORT)
    public static void whoWalksOutOfTheMouthIsNotSwallowed(GameTestHelper helper) {
        Glade glade = new Glade(helper);
        ServerPlayer player = glade.player("Ansel", glade.in(1, 24, 24));
        glade.stage.after(5, () -> player.setPos(glade.grounds.at(0, Grounds.DOOR, 2, Grounds.LANE + 1)));
        glade.stage.after(40, () -> {
            helper.assertTrue(glade.room(player) != 1 && glade.jungle.reached(player.getUUID()) == 1, "on the way out the mouth swallows, and they stand before room " + glade.room(player));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "temple_heads", timeoutTicks = LONG)
    public static void whenTheDrumsStopTheHeadsBlowBackOnlyWhoMoves(GameTestHelper helper) {
        Glade glade = new Glade(helper);
        ServerPlayer runs = glade.player("Ansel", glade.in(1, 0, 22));
        ServerPlayer waits = glade.player("Berta", glade.in(1, 3, 25));
        glade.stage.each(() -> runs.setPos(runs.position().add(0, 0, glade.stage.helper.getTick() % 2 == 0 ? 0.1 : -0.1)));
        glade.stage.when(() -> heard(runs).stream().anyMatch(line -> line.startsWith("jungle.wayfarer.falls.1")), () -> {
            helper.assertTrue(Drums.looks(), "a head blows while the drums play");
            Vec3 back = runs.getDeltaMovement();
            Vec3 start = Vec3.atLowerCornerOf(glade.grounds.side(1).right().getNormal());
            helper.assertTrue(back.dot(start) > 0.7, "the mover flies " + back);
            helper.assertTrue(waits.getDeltaMovement().horizontalDistance() < 0.1, "who stands still flies too");
            helper.assertTrue(Temple.eyes(glade.grounds, 1).stream().allMatch(eye -> glade.level.getBlockState(eye).equals(Temple.lid(true))), "the eyes are closed");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "temple_help", timeoutTicks = SHORT)
    public static void whoKeepsFallingInTheSameRoomIsHelped(GameTestHelper helper) {
        Glade glade = new Glade(helper);
        ServerPlayer player = glade.player("Ansel", glade.before());
        BlockPos ring = Temple.ring(glade.grounds, 2, 3);
        for (int fall = 1; fall <= Balance.get().temple().helpFalls(); fall++) {
            helper.assertFalse(glade.level.getBlockState(ring).is(Rope.HOLDS), "more rings hang after " + (fall - 1) + " falls");
            Course.fails(glade.level, glade.jungle, glade.grounds, player, 2);
            Course.fails(glade.level, glade.jungle, glade.grounds, player, 0);
        }
        helper.assertTrue(glade.level.getBlockState(ring).is(Rope.HOLDS), "no more rings hang");
        Predicate<Slabs.Slab> flowers = slab -> Slabs.blocks(glade.grounds, slab).stream().anyMatch(at -> glade.level.getBlockState(at.above()).is(Things.PETALS.get()));
        helper.assertTrue(Slabs.firm(glade.grounds, 0).stream().allMatch(flowers) && Slabs.loose(glade.grounds, 0).stream().noneMatch(flowers), "the flowers do not show the way");
        for (int fall = 0; fall < Balance.get().temple().helpFalls(); fall++) {
            Course.fails(glade.level, glade.jungle, glade.grounds, player, 2);
        }
        helper.assertTrue(IntStream.rangeClosed(Temple.PIT_TO, Temple.PIT_FROM).allMatch(along -> !glade.level.isEmptyBlock(BlockPos.containing(glade.in(2, along, Grounds.DOOR + 3)).below())), "no plank leads over the pit");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "rope_holds", timeoutTicks = SHORT)
    public static void theRopeHoldsOnRingsAloneUntilTheShardIsWon(GameTestHelper helper) {
        Glade glade = new Glade(helper);
        ServerPlayer player = glade.player("Ansel", glade.in(2, 13, Grounds.DOOR));
        BlockPos ring = Temple.ring(glade.grounds, 2, 7);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(ring));
        helper.assertTrue(Rope.aim(glade.level, player).filter(hit -> hit.getBlockPos().equals(ring)).isPresent(), "it does not hold on the ring");
        player.setXRot(80);
        helper.assertTrue(Rope.aim(glade.level, player).isEmpty(), "it holds on the floor");
        glade.jungle.take();
        glade.jungle.give();
        helper.assertTrue(Rope.aim(glade.level, player).isPresent(), "with the shard it still holds on rings alone");
        player.setXRot(-89);
        helper.assertTrue(Rope.aim(glade.level, player).isEmpty(), "it holds on the sky");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "rope_ledge", timeoutTicks = SHORT)
    public static void whoIsPulledUpToAnEdgeFindsItAndUnderARoofNothing(GameTestHelper helper) {
        Glade glade = new Glade(helper);
        BlockPos foot = BlockPos.containing(glade.stage.at(200, 0)).above(2);
        BlockPos.betweenClosed(foot, foot.above(6)).forEach(at -> glade.level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState()));
        helper.assertTrue(Rope.ledge(glade.level, side(foot.above(6))).equals(OptionalInt.of(foot.getY() + 7)), "the edge above the highest block is not found");
        helper.assertTrue(Rope.ledge(glade.level, side(foot.above(4))).equals(OptionalInt.of(foot.getY() + 7)), "the edge two blocks further up is not found");
        helper.assertTrue(Rope.ledge(glade.level, side(foot)).isEmpty(), "an edge far above counts");
        glade.level.setBlockAndUpdate(foot.above(8).south(), Blocks.STONE.defaultBlockState());
        helper.assertTrue(Rope.ledge(glade.level, side(foot.above(6))).isEmpty(), "whoever is pulled up hits their head on a roof");
        helper.succeed();
    }

    private static BlockHitResult side(BlockPos at) {
        return new BlockHitResult(Vec3.atCenterOf(at).add(0, 0, 0.5), Direction.SOUTH, at, false);
    }

    @GameTest(template = "empty", batch = "rope_lets_go", timeoutTicks = SHORT)
    public static void aRopeComesLooseWithTheBlockItHoldsOn(GameTestHelper helper) {
        Glade glade = new Glade(helper);
        ServerPlayer player = glade.player("Ansel", glade.in(2, 13, Grounds.DOOR));
        BlockPos ring = Temple.ring(glade.grounds, 2, 7);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(ring));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.ROPE_IN_HAND.get()));
        player.gameMode.useItem(player, glade.level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        glade.stage.after(10, () -> {
            helper.assertTrue(Rope.held(player) && glade.stage.near(Rope.class).size() == 1, "nobody hangs on the rope");
            glade.level.removeBlock(ring, false);
            glade.stage.after(5, () -> {
                helper.assertTrue(!Rope.held(player) && glade.stage.near(Rope.class).isEmpty(), "it still holds");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "temple_door", timeoutTicks = SHORT)
    public static void alonePlayersOpenTheLastDoorWithAnyBlock(GameTestHelper helper) {
        Glade glade = new Glade(helper);
        BlockPos door = Temple.door(glade.grounds).getFirst();
        glade.player("Ansel", Vec3.atBottomCenterOf(Temple.stone(glade.grounds, Temple.STONES[0]).above()));
        glade.stage.after(60, () -> {
            helper.assertFalse(glade.level.isEmptyBlock(door), "one stone is enough");
            glade.level.setBlockAndUpdate(Temple.stone(glade.grounds, Temple.STONES[1]).above(), Blocks.DIRT.defaultBlockState());
            glade.stage.until(() -> helper.assertTrue(glade.level.isEmptyBlock(door) && glade.jungle.doorOpen(), "the door stays shut"));
        });
    }

    @GameTest(template = "empty", batch = "temple_captain", timeoutTicks = LONG)
    public static void theCaptainCutOutOfHisNetWalksAheadAndStandsOnTheOtherStone(GameTestHelper helper) {
        Glade glade = new Glade(helper);
        ServerPlayer player = glade.player("Ansel", glade.grounds.start(2));
        glade.answers(player, "captain.wayfarer.ask.cut");
        glade.stage.when(() -> glade.jungle.captain() == Jungle.Captive.FREE, () -> glade.stage.after(200, () -> {
            helper.assertTrue(Temple.net(glade.grounds).stream().allMatch(glade.level::isEmptyBlock), "the net still hangs");
            player.setPos(glade.grounds.start(Slabs.LAST));
            glade.stage.after(20, () -> player.setPos(Vec3.atBottomCenterOf(Temple.stone(glade.grounds, Temple.STONES[0]).above())));
        }));
        glade.stage.when(glade.jungle::doorOpen, () -> glade.stage.when(() -> Folk.find(glade.level, glade.grounds, Who.CAPTAIN).filter(captain -> glade.grounds.onTop(captain.position())).isPresent(), helper::succeed));
    }

    private static ItemStack sword() {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal("Biter"));
        return sword;
    }

    @GameTest(template = "empty", batch = "temple_price", timeoutTicks = LONG)
    public static void theThreeMostUsedThingsAreNamedAndTheChosenOneIsKeptAsItWas(GameTestHelper helper) {
        Glade glade = new Glade(helper);
        ServerPlayer player = glade.player("Ansel", glade.before());
        Item[] used = {Items.IRON_SWORD, Items.IRON_AXE, Items.SHIELD, Items.FISHING_ROD};
        for (int each = 0; each < used.length; each++) {
            player.getInventory().add(used[each] == Items.IRON_SWORD ? sword() : new ItemStack(used[each]));
            player.awardStat(Stats.ITEM_USED.get(used[each]), 40 - each * 10);
        }
        player.getInventory().add(new ItemStack(Things.ROPE_IN_HAND.get()));
        player.awardStat(Stats.ITEM_USED.get(Things.ROPE_IN_HAND.get()), 500);
        player.getInventory().add(new ItemStack(Items.BREAD, 9));
        player.awardStat(Stats.ITEM_USED.get(Items.BREAD), 500);
        for (String home : List.of("nomadictents:tiny_yurt", "nomadictents:golden_mallet", "sophisticatedbackpacks:backpack")) {
            Item item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(home)).orElseThrow();
            player.getInventory().add(new ItemStack(item));
            player.awardStat(Stats.ITEM_USED.get(item), 500);
        }
        List<Component> names = Price.dearest(glade.level, glade.grounds).stream().map(Price.Dear::name).toList();
        helper.assertTrue(names.size() == 3 && names.getFirst().getString().equals("Biter"), "they name " + names);
        helper.assertFalse(names.stream().anyMatch(name -> name.equals(new ItemStack(Items.FISHING_ROD).getHoverName())), "they name what is used least");
        player.setPos(glade.top());
        glade.answers(player, "Biter");
        glade.stage.when(glade.jungle::taken, () -> glade.stage.after(5, () -> {
            helper.assertTrue(count(player, Items.IRON_SWORD) == 1 && count(player, Items.IRON_AXE) == 1, "the wrong thing is gone");
            helper.assertTrue(count(player, Things.JUNGLE_SHARD_IN_HAND.get()) == 1 && glade.jungle.gift(), "no shard and no gift");
            ItemStack given = ItemStack.parse(glade.level.registryAccess(), Jungle.load(glade.jungle.save(new CompoundTag(), glade.level.registryAccess()), glade.level.registryAccess()).given().orElseThrow().getCompound("item")).orElseThrow();
            helper.assertTrue(ItemStack.matches(given, sword()), "what comes back one day is " + given);
            glade.stage.when(() -> heard(player).contains("gift.wayfarer.jungle"), () -> {
                helper.assertFalse(Folk.find(glade.level, glade.grounds, Who.OLD_SLOTH).filter(Talks::about).isPresent(), "the gift is told over his thanks");
                helper.succeed();
            });
        }));
    }

    @GameTest(template = "empty", batch = "temple_horse", timeoutTicks = LONG)
    public static void aHorseIsNamedAndStaysWithItsName(GameTestHelper helper) {
        Glade glade = new Glade(helper);
        ServerPlayer player = glade.player("Ansel", glade.before());
        Horse horse = Works.spawn(glade.level, EntityType.HORSE, glade.before().add(3, 0, 0), 0, made -> {
            made.setTamed(true);
            made.setOwnerUUID(player.getUUID());
            made.setCustomName(Component.literal("Mango"));
        });
        player.awardStat(Stats.HORSE_ONE_CM, 200_000);
        glade.stage.after(5, () -> player.setPos(glade.top()));
        glade.answers(player, "Mango");
        glade.stage.when(glade.jungle::taken, () -> {
            helper.assertTrue(heard(player).contains("old_sloth.wayfarer.horse"), "they say nothing about the horse: " + heard(player));
            helper.assertTrue(glade.jungle.given().orElseThrow().getCompound("horse").toString().contains("Mango"), "its name is lost");
            helper.assertTrue(horse.isAlive() && !horse.isVehicle(), "it is gone at once");
            glade.stage.players.forEach(gone -> gone.setPos(glade.stage.at(300, 0)));
            glade.stage.when(horse::isRemoved, helper::succeed);
        });
    }

    @GameTest(template = "empty", batch = "temple_team", timeoutTicks = LONG)
    public static void aTeamGivesOnlyWhatEverybodyAgreesOn(GameTestHelper helper) {
        Glade glade = new Glade(helper);
        ServerPlayer player = glade.player("Ansel", glade.top());
        ServerPlayer friend = glade.player("Berta", glade.before());
        friend.getInventory().add(sword());
        friend.awardStat(Stats.ITEM_USED.get(Items.IRON_SWORD), 40);
        String whose = "old_sloth.wayfarer.ask.whose";
        String agree = "old_sloth.wayfarer.ask.agree";
        String never = "old_sloth.wayfarer.ask.never";
        glade.answers(player, whose);
        glade.stage.when(() -> offered(player).contains(agree) && offered(friend).contains(agree), () -> {
            Talks.answer(player, 0);
            glade.stage.after(20, () -> {
                helper.assertFalse(glade.jungle.taken(), "one voice is enough");
                helper.assertTrue(offered(friend).contains(never), "the friend is no longer asked");
                Talks.answer(friend, 1);
                glade.stage.when(() -> offered(friend).contains(whose), () -> glade.stage.after(2, () -> {
                    helper.assertTrue(count(friend, Items.IRON_SWORD) == 2, "the sword is gone after a no");
                    Talks.answer(friend, offered(friend).indexOf(whose));
                    glade.stage.after(5, () -> glade.stage.when(() -> offered(player).contains(agree) && offered(friend).contains(agree), () -> {
                        Talks.answer(friend, 0);
                        glade.stage.after(5, () -> Talks.answer(player, 0));
                    }));
                }));
            });
        });
        glade.stage.when(glade.jungle::taken, () -> glade.stage.after(2, () -> {
            helper.assertTrue(count(friend, Items.IRON_SWORD) == 1 && count(player, Things.JUNGLE_SHARD_IN_HAND.get()) == 1, "who stands at the top has no shard");
            helper.succeed();
        }));
    }

    @GameTest(template = "empty", batch = "temple_keep", timeoutTicks = LONG)
    public static void whoCannotPartWithAnythingLeavesTheShardAndTheFestivalGoesOn(GameTestHelper helper) {
        Glade glade = new Glade(helper);
        ServerPlayer player = glade.player("Ansel", glade.top());
        player.getInventory().add(sword());
        glade.answers(player, KEEP);
        glade.stage.when(glade.jungle::done, () -> glade.stage.after(5, () -> {
            helper.assertTrue(glade.jungle.shard() == Region.Shard.LEFT && count(player, Items.IRON_SWORD) == 2 && !glade.jungle.gift(), "something is taken or given all the same");
            player.setPos(glade.stage.at(300, 0));
            glade.stage.after(100, () -> {
                helper.assertTrue(glade.jungle.festival().isPresent() && glade.level.getBlockState(glade.grounds.shard()).is(Things.JUNGLE_SHARD.get()), "the festival is over");
                helper.succeed();
            });
        }));
    }

    @GameTest(template = "empty", batch = "temple_over", timeoutTicks = LONG)
    public static void onceEverybodyHasLeftTheFestivalIsOverAndTheChildStillHasARope(GameTestHelper helper) {
        Glade glade = new Glade(helper);
        ServerPlayer player = glade.player("Ansel", glade.before());
        glade.stage.when(() -> count(player, Things.ROPE_IN_HAND.get()) == 1 && !Crowd.all(glade.level, glade.grounds).isEmpty(), () -> {
            player.getInventory().clearContent();
            glade.jungle.captain(Jungle.Captive.FREE);
            glade.jungle.take();
            player.setPos(glade.stage.at(300, 0));
            glade.stage.when(() -> glade.jungle.festival().isEmpty(), () -> {
                helper.assertTrue(Crowd.all(glade.level, glade.grounds).isEmpty() && Folk.find(glade.level, glade.grounds, Who.CAPTAIN).isEmpty(), "somebody still sits there");
                helper.assertTrue(glade.stage.trip.said("captain.freed"), "nobody remembers that the captain was freed");
                Person slept = new Person(Things.PERSON.get(), glade.level);
                slept.who(Who.WATCHER);
                slept.setPos(glade.top());
                glade.level.addLegacyChunkEntities(Stream.of(slept));
                helper.assertTrue(Crowd.all(glade.level, glade.grounds).isEmpty(), "who was not loaded when the festival ended sits there for ever");
                player.setPos(glade.before());
                Person child = Folk.find(glade.level, glade.grounds, Who.ROPE_CHILD).orElseThrow();
                Talks.silence();
                Revels.greet(child, player);
                glade.stage.until(() -> helper.assertTrue(count(player, Things.ROPE_IN_HAND.get()) == 1, "whoever lost their rope gets none"));
            });
        });
    }

    @GameTest(template = "empty", batch = "temple_wall", timeoutTicks = LONG)
    public static void whoDigsThroughAWallIsWhistledAtAndItCounts(GameTestHelper helper) {
        Glade glade = new Glade(helper);
        ServerPlayer player = glade.player("Ansel", glade.grounds.at(1, 0, 1, Grounds.EDGE + 3));
        player.getInventory().add(sword());
        glade.stage.when(() -> !Crowd.all(glade.level, glade.grounds).isEmpty(), () -> {
            player.gameMode.destroyBlock(glade.grounds.side(1).at(0, 2, Grounds.EDGE + 1));
            glade.stage.when(() -> heard(player).contains("jungle.wayfarer.caught"), () -> player.setPos(glade.top()));
        });
        glade.stage.when(() -> heard(player).contains("old_sloth.wayfarer.wall"), helper::succeed);
        glade.stage.when(() -> heard(player).contains("old_sloth.wayfarer.through"), () -> helper.fail("nobody noticed"));
    }

    @GameTest(template = "empty", batch = "temple_kept", timeoutTicks = SHORT)
    public static void leavingTheGameKeepsTheRoomTheFallsAndTheCaptain(GameTestHelper helper) {
        Glade glade = new Glade(helper);
        UUID player = UUID.randomUUID();
        glade.jungle.reach(player, 2);
        glade.jungle.falls(2, 2);
        glade.jungle.captain(Jungle.Captive.FREE);
        glade.jungle.openDoor();
        Jungle again = Jungle.load(glade.jungle.save(new CompoundTag(), glade.level.registryAccess()), glade.level.registryAccess());
        helper.assertTrue(again.reached(player) == 2 && again.falls(2) == 2 && again.captain() == Jungle.Captive.FREE && again.doorOpen() && again.festival().equals(glade.jungle.festival()), "something is forgotten");
        helper.succeed();
    }
}
