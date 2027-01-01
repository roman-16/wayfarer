package io.github.roman16.wayfarer.trip;

import static io.github.roman16.wayfarer.trip.Stage.count;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.walk.BoarKing;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class SixthWalkTests {
    private static final int LONG = 6000;
    private static final int SHORT = 1200;

    private SixthWalkTests() {}

    private static BoarKing boar(Stage stage) {
        return Works.spawn(stage.level, Things.BOAR_KING.get(), stage.at(0, 0), 0, boar -> boar.digs(stage.middle.above(), 1));
    }

    private static float hurts(BoarKing boar, ServerPlayer player) {
        float before = boar.getHealth();
        boar.invulnerableTime = 0;
        boar.hurt(player.damageSources().playerAttack(player), 10);
        return before - boar.getHealth();
    }

    @GameTest(template = "empty", batch = "boar_tree", timeoutTicks = LONG)
    public static void hisTusksStickInTheTreeWhoeverStoodBeforeItLeaves(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        for (int up = 0; up < 5; up++) {
            stage.level.setBlockAndUpdate(BlockPos.containing(stage.at(0, 14)).above(up), Blocks.OAK_LOG.defaultBlockState());
        }
        BoarKing boar = boar(stage);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 12), 0);
        stage.when(() -> boar.stance() == BoarKing.Stance.CHARGES, () -> {
            helper.assertTrue(hurts(boar, player) <= 2.5f, "a blade cuts through his bristles");
            player.setPos(stage.at(5, 12));
        });
        stage.when(() -> boar.stance() == BoarKing.Stance.STUCK, () -> {
            helper.assertTrue(player.getHealth() == player.getMaxHealth(), "he hits whoever jumped aside");
            helper.assertTrue(hurts(boar, player) >= 9.5f, "he cannot be hurt while he is stuck");
            stage.when(() -> boar.stance() != BoarKing.Stance.STUCK, () -> stage.when(() -> boar.stance() == BoarKing.Stance.PAWS, helper::succeed));
        });
    }

    @GameTest(template = "empty", batch = "boar_open", timeoutTicks = LONG)
    public static void whoStaysInHisWayIsThrownAndWhoRunsFarIsLetGo(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        BoarKing boar = boar(stage);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 12), 0);
        stage.when(() -> player.getHealth() < player.getMaxHealth(), () -> {
            helper.assertTrue(boar.stance() == BoarKing.Stance.CHARGES || boar.stance() == BoarKing.Stance.SKIDS, "something else hurts: " + player.getLastDamageSource());
            hurts(boar, player);
            player.setPos(stage.at(0, 70));
            stage.when(() -> boar.stance() == BoarKing.Stance.DIGS && boar.getHealth() == boar.getMaxHealth() && boar.position().distanceTo(stage.at(0, 0)) < 24, helper::succeed);
        });
    }

    private static float strikes(Stage stage, ServerPlayer player, LivingEntity target, Item weapon) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
        target.invulnerableTime = 0;
        target.setHealth(target.getMaxHealth());
        target.hurt(stage.level.damageSources().playerAttack(player), 8);
        return target.getMaxHealth() - target.getHealth();
    }

    @GameTest(template = "empty", batch = "lance", timeoutTicks = SHORT)
    public static void theLanceHitsHardestAtAGallop(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        Husk husk = Works.spawn(stage.level, EntityType.HUSK, stage.at(10, 0), 0, target -> {
            target.setNoAi(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            target.setHealth(100);
        });
        float onFoot = strikes(stage, player, husk, Things.OLD_LANCE.get());
        Horse horse = Works.spawn(stage.level, EntityType.HORSE, stage.at(0, 0), 0, made -> {
            made.setTamed(true);
            made.setNoAi(true);
        });
        player.startRiding(horse, true);
        double[] out = {0};
        boolean[] gallops = {false};
        stage.each(() -> {
            if (gallops[0] && player.getVehicle() == horse) {
                out[0] += 0.45;
                horse.setPos(stage.at(0, out[0]));
                horse.positionRider(player);
            }
        });
        stage.after(20, () -> {
            float stands = strikes(stage, player, husk, Things.OLD_LANCE.get());
            gallops[0] = true;
            stage.after(40, () -> {
                float galloping = strikes(stage, player, husk, Things.OLD_LANCE.get());
                helper.assertTrue(Math.abs(onFoot - stands) < 0.5f && galloping > onFoot * 2.5f, "on foot " + onFoot + ", on a standing horse " + stands + ", at a gallop " + galloping);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "smithy", timeoutTicks = SHORT)
    public static void theDiaryLiesInTheSmithyAndTheTipInItsTroughHurtsADragonMost(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        Way.build(stage.level, stage.trip, Trip.Kind.SMITHY, new Trip.Station(stage.middle, Direction.EAST, false));
        Trip.Station station = stage.trip.station(Trip.Kind.SMITHY).orElseThrow();
        helper.assertTrue(stage.level.getBlockEntity(Smithy.lectern(station)) instanceof LecternBlockEntity lectern && lectern.getBook().get(DataComponents.WRITTEN_BOOK_CONTENT).pages().size() == 5, "there is no diary");
        BlockPos trough = Smithy.trough(station);
        ServerPlayer player = stage.player("Ansel", Vec3.atBottomCenterOf(trough).add(0, 0, 1.5), 180);
        for (int each = 0; each < 2; each++) {
            player.gameMode.useItemOn(player, stage.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(trough), Direction.UP, trough, false));
        }
        helper.assertTrue(count(player, Things.KNIFE_TIP.get()) == 1, "the trough holds " + count(player, Things.KNIFE_TIP.get()));
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(stage.level);
        float tip = strikes(stage, player, dragon, Things.KNIFE_TIP.get());
        for (Item weapon : List.of(Things.GIANTS_HAMMER.get(), Things.LONGSWORD.get(), Things.OLD_LANCE.get())) {
            helper.assertTrue(tip >= strikes(stage, player, dragon, weapon) * Balance.get().knifeTip().dragon() * 0.9f, "the tip does " + tip + " to a dragon");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "village_walk", timeoutTicks = LONG)
    public static void theVillageGoesUpOutOfSightOfWhoeverWalksThere(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        BlockPos seen = stage.middle.offset(0, 0, 100);
        stage.trip.station(Trip.Kind.VILLAGE, new Trip.Station(seen, Direction.SOUTH, false));
        stage.when(() -> stage.trip.station(Trip.Kind.VILLAGE).filter(station -> station.at().equals(seen)).isEmpty(), () -> {
            helper.assertFalse(stage.village.save(new CompoundTag(), stage.level.registryAccess()).contains("middle"), "it goes up before the player's eyes");
            BlockPos far = stage.middle.offset(0, 0, 320);
            stage.trip.station(Trip.Kind.VILLAGE, new Trip.Station(far, Direction.SOUTH, false));
            stage.when(() -> stage.village.save(new CompoundTag(), stage.level.registryAccess()).getBoolean("made"), () -> {
                helper.assertTrue(stage.trip.station(Trip.Kind.VILLAGE).filter(Trip.Station::raised).isPresent() && player.isAlive(), "the walk forgets where the village stands");
                helper.succeed();
            });
        });
    }
}
