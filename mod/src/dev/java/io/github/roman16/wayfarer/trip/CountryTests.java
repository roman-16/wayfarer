package io.github.roman16.wayfarer.trip;

import static io.github.roman16.wayfarer.trip.Stage.AFTERNOON;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.dragon.Bones;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.walk.SpecialWeapon;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.EndPodiumFeature;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class CountryTests {
    private static final String ASK = "ask.wayfarer.";
    private static final int ARENA = 8;
    private static final int SHORT = 1200;

    private CountryTests() {}

    private static Villager villager(Stage stage, double x, double z) {
        return Works.spawn(stage.level, EntityType.VILLAGER, stage.at(x, z), 0, villager -> villager.setPersistenceRequired());
    }

    private static void picks(ServerPlayer player, String answer) {
        Talks.answer(player, offered(player).indexOf(ASK + answer));
    }

    @GameTest(template = "empty", batch = "country_asks", timeoutTicks = SHORT)
    public static void whoeverSneaksUpToAVillagerIsToldWhatLiesAroundThem(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        Villager villager = villager(stage, 2, 0);
        stage.trip.station(Trip.Kind.BRIDGE, new Trip.Station(stage.middle.offset(0, 0, -700), Direction.NORTH, true));
        player.getInventory().add(new ItemStack(Items.COMPASS));
        helper.assertTrue(CommonHooks.onInteractEntity(player, villager, InteractionHand.MAIN_HAND) == null, "nobody can trade any more");
        stage.when(() -> heard(player).contains(ASK + "told"), () -> {
            player.setShiftKeyDown(true);
            CommonHooks.onInteractEntity(player, villager, InteractionHand.MAIN_HAND);
            stage.when(() -> offered(player).contains(ASK + "ask.near"), () -> {
                helper.assertFalse(offered(player).contains(ASK + "ask.ahead"), "the needle points nowhere, and they speak of it");
                picks(player, "ask.near");
                stage.when(() -> offered(player).contains(ASK + "ask.needle"), () -> {
                    helper.assertTrue(heard(player).contains(ASK + "near.bridge") && heard(player).contains(ASK + "way"), "they say " + heard(player));
                    helper.assertTrue(Math.abs(Math.abs(villager.getYRot()) - 180) < 5, "they look " + villager.getYRot());
                    picks(player, "ask.needle");
                    helper.assertTrue(player.getMainHandItem().has(Things.BEARING.get()), "the needle does not move");
                    stage.after(30, () -> {
                        helper.assertTrue(player.getMainHandItem().has(Things.BEARING.get()), "the needle forgets at once");
                        player.setPos(stage.at(0, -680));
                        stage.when(() -> !player.getMainHandItem().has(Things.BEARING.get()), () -> {
                            player.setPos(stage.at(0, 0));
                            Talks.silence();
                            CommonHooks.onInteractEntity(player, villager, InteractionHand.MAIN_HAND);
                            stage.when(() -> offered(player).contains(ASK + "ask.near"), () -> {
                                picks(player, "ask.near");
                                stage.when(() -> heard(player).contains(ASK + "nothing.here"), helper::succeed);
                            });
                        });
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "country_knows_little", timeoutTicks = SHORT)
    public static void childrenAndGreenRobesKnowLittleAndWhoSleepsSaysNothing(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        player.setShiftKeyDown(true);
        Villager child = villager(stage, 2, 0);
        child.setAge(-24000);
        Villager robe = villager(stage, -2, 0);
        robe.setVillagerData(robe.getVillagerData().setProfession(VillagerProfession.NITWIT));
        Villager sleeper = villager(stage, 0, 2);
        sleeper.startSleeping(sleeper.blockPosition());
        helper.assertTrue(CommonHooks.onInteractEntity(player, sleeper, InteractionHand.MAIN_HAND) == null, "who sleeps answers");
        CommonHooks.onInteractEntity(player, child, InteractionHand.MAIN_HAND);
        stage.when(() -> heard(player).contains(ASK + "child"), () -> {
            Talks.silence();
            CommonHooks.onInteractEntity(player, robe, InteractionHand.MAIN_HAND);
            stage.when(() -> heard(player).contains(ASK + "green_robe"), helper::succeed);
        });
    }

    @GameTest(template = "empty", batch = "country_end", timeoutTicks = SHORT)
    public static void theEndHoldsBonesAnOpenWayHomeAndNoDragon(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        ServerLevel end = stage.level.getServer().getLevel(Level.END);
        for (int x = -ARENA; x <= ARENA; x++) {
            for (int z = -ARENA; z <= ARENA; z++) {
                end.getChunk(x, z);
            }
        }
        player.teleportTo(end, 20, 90, 0, 0, 0);
        player.setNoGravity(true);
        stage.when(() -> stage.trip.said(Bones.SEEN), () -> stage.when(() -> bones(end) > 64, () -> {
            helper.assertTrue(BlockPos.betweenClosedStream(new BlockPos(-3, 40, -3), new BlockPos(3, 90, 3)).anyMatch(at -> end.getBlockState(at).is(Blocks.END_PORTAL)), "the way home is closed");
            BlockPos fountain = EndPodiumFeature.getLocation(BlockPos.ZERO).atY(end.getHeight(Heightmap.Types.MOTION_BLOCKING, 2, 0));
            for (Direction side : Direction.Plane.HORIZONTAL) {
                for (int up = -4; up <= 4; up++) {
                    Vec3 at = Vec3.atBottomCenterOf(fountain.relative(side, 2).above(up));
                    end.addFreshEntity(new EndCrystal(end, at.x, at.y, at.z));
                }
            }
            end.getDragonFight().tryRespawn();
            stage.after(100, () -> {
                helper.assertTrue(end.getDragons().isEmpty(), "there is a second dragon");
                helper.succeed();
            });
        }));
    }

    private static long bones(ServerLevel end) {
        return BlockPos.betweenClosedStream(new BlockPos(-18, 50, -18), new BlockPos(18, 80, 18)).filter(at -> end.getBlockState(at).is(Blocks.BONE_BLOCK)).count();
    }

    @GameTest(template = "empty", batch = "country_calm")
    public static void nothingHostileAppearsByTheFirstFireInTheFirstNight(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        helper.assertFalse(appears(stage, 30), "a zombie appears by the first fire");
        helper.assertTrue(appears(stage, 60), "the whole country is calm");
        stage.level.setDayTime(Level.TICKS_PER_DAY + Stage.NIGHT);
        helper.assertTrue(appears(stage, 30), "the second night is calm too");
        helper.succeed();
    }

    private static boolean appears(Stage stage, double away) {
        Zombie zombie = EntityType.ZOMBIE.create(stage.level);
        zombie.setPos(stage.at(away, 0));
        return EventHooks.checkSpawnPosition(zombie, stage.level, MobSpawnType.NATURAL);
    }

    @GameTest(template = "empty", batch = "country_home", timeoutTicks = SHORT)
    public static void theVoiceNoticesABigHomeOfTheirOwnAndNotAVillage(GameTestHelper helper) {
        Stage stage = new Stage(helper, AFTERNOON);
        stage.trip.say(Company.FIRST);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        BlockPos.betweenClosedStream(stage.middle.offset(4, 1, -8), stage.middle.offset(12, 15, 8)).forEach(at -> stage.level.setBlock(at, Blocks.SPRUCE_PLANKS.defaultBlockState(), Works.FLAGS));
        player.setRespawnPosition(Level.OVERWORLD, stage.middle.above(), 0, true, false);
        Villager neighbour = villager(stage, -6, 0);
        stage.each(() -> stage.trip.speaks(-SHORT * 100L));
        stage.after(200, () -> {
            helper.assertFalse(heard(player).contains("walk.wayfarer.home"), "it takes a village for their home");
            neighbour.discard();
            stage.when(() -> heard(player).contains("walk.wayfarer.home"), helper::succeed);
        });
    }

    @GameTest(template = "empty", batch = "country_weapons")
    public static void specialWeaponsNeverBreakAndTakeWhatASwordOrABowTakes(GameTestHelper helper) {
        for (Item weapon : List.of(Things.GIANTS_HAMMER.get(), Things.HARPOON.get(), Things.KNIFE_TIP.get(), Things.LONGSWORD.get(), Things.OLD_LANCE.get(), Things.SHORT_BLADE.get(), Things.WOLF_FANG.get())) {
            takes(helper, weapon, List.of(Enchantments.SHARPNESS, Enchantments.LOOTING, Enchantments.FIRE_ASPECT), List.of(Enchantments.SWEEPING_EDGE, Enchantments.MENDING, Enchantments.UNBREAKING, Enchantments.POWER));
        }
        ServerPlayer player = new Stage(helper, AFTERNOON).player("Ansel", Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)), 0);
        for (Item weapon : List.of(Items.STONE_SWORD, Items.IRON_AXE, Things.GIANTS_HAMMER.get(), Things.HARPOON.get(), Things.LONGSWORD.get(), Things.OLD_LANCE.get())) {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
            helper.assertTrue(SpecialWeapon.drawnBy(player), "nobody fears " + weapon);
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD));
        helper.assertFalse(SpecialWeapon.drawnBy(player), "they fear bread");
        takes(helper, Things.HER_BOW.get(), List.of(Enchantments.POWER, Enchantments.FLAME, Enchantments.INFINITY), List.of(Enchantments.MENDING, Enchantments.SHARPNESS));
        helper.succeed();
    }

    private static void takes(GameTestHelper helper, Item weapon, List<ResourceKey<Enchantment>> yes, List<ResourceKey<Enchantment>> no) {
        ItemStack stack = new ItemStack(weapon);
        helper.assertTrue(stack.isEnchantable() && !stack.isDamageableItem(), weapon + " cannot be enchanted, or breaks");
        yes.forEach(key -> helper.assertTrue(stack.supportsEnchantment(holder(helper, key)) && stack.isPrimaryItemFor(holder(helper, key)), weapon + " does not take " + key.location()));
        no.forEach(key -> helper.assertFalse(stack.supportsEnchantment(holder(helper, key)) || stack.isPrimaryItemFor(holder(helper, key)), weapon + " takes " + key.location()));
    }

    private static Holder<Enchantment> holder(GameTestHelper helper, ResourceKey<Enchantment> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }
}
