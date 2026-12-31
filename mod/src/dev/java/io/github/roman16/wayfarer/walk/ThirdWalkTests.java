package io.github.roman16.wayfarer.walk;

import static io.github.roman16.wayfarer.trip.Stage.count;
import static io.github.roman16.wayfarer.trip.Stage.heard;
import static io.github.roman16.wayfarer.trip.Stage.offered;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Stage;
import io.github.roman16.wayfarer.trip.Works;
import java.util.List;
import java.util.function.DoubleSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Wayfarer.MODID)
@PrefixGameTestTemplate(false)
public final class ThirdWalkTests {
    private static final int LONG = 6000;
    private static final int MORNING = 23400;
    private static final int SHORT = 1200;

    private ThirdWalkTests() {}

    private static DrownedKing king(Stage stage) {
        BlockPos river = stage.ford();
        DrownedKing.rise(stage.level, river);
        return stage.near(DrownedKing.class).getFirst();
    }

    private static void walks(Stage stage, ServerPlayer player, DoubleSupplier pace) {
        stage.each(() -> {
            Vec3 pulled = player.getDeltaMovement();
            player.setPos(player.getX() + pulled.x * 0.5 + pace.getAsDouble(), Math.max(player.getY(), stage.at(0, 0).y), player.getZ() + pulled.z * 0.5);
            player.setDeltaMovement(pulled.multiply(0.6, 0, 0.6));
        });
    }

    @GameTest(template = "empty", batch = "king_pulls", timeoutTicks = LONG)
    public static void theDrownedKingPullsInWhoStandsStillAndStrikes(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        DrownedKing king = king(stage);
        ServerPlayer player = stage.player("Ansel", stage.at(12, 0), 90);
        double before = player.distanceTo(king);
        walks(stage, player, () -> 0);
        stage.when(() -> player.getHealth() < player.getMaxHealth() - 4, () -> {
            helper.assertTrue(player.distanceTo(king) < before - 4 && king.isInWater(), "he strikes from " + player.distanceTo(king) + " blocks away");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "king_ashore", timeoutTicks = LONG)
    public static void whoRunsDragsTheDrownedKingAshoreWhereHeIsWeak(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        DrownedKing king = king(stage);
        ServerPlayer player = stage.player("Ansel", stage.at(10, 0), 90);
        float[] lost = {0};
        stage.after(5, () -> {
            float wet = king.getHealth();
            king.hurt(stage.level.damageSources().playerAttack(player), 8);
            lost[0] = wet - king.getHealth();
        });
        walks(stage, player, () -> king.stance() == DrownedKing.Stance.TUGS ? 0.16 : 0);
        stage.when(() -> king.stance() == DrownedKing.Stance.STRANDED, () -> {
            float inWater = lost[0];
            helper.assertFalse(king.isInWater(), "he falls while he stands in the water");
            king.invulnerableTime = 0;
            float dry = king.getHealth();
            king.hurt(stage.level.damageSources().playerAttack(player), 8);
            helper.assertTrue(dry - king.getHealth() > inWater * 3, "ashore he loses " + (dry - king.getHealth()) + ", in the water " + inWater);
            king.kill();
            DrownedKing.rise(stage.level, stage.trip.ford().orElseThrow());
            stage.near(DrownedKing.class).forEach(DrownedKing::kill);
            stage.after(60, () -> {
                long harpoons = stage.near(ItemEntity.class).stream().filter(item -> item.getItem().is(Things.HARPOON.get())).count() + count(player, Things.HARPOON.get());
                helper.assertTrue(harpoons == 1, harpoons + " harpoons, not one");
                stage.after(100, () -> {
                    helper.assertTrue(stage.near(DrownedKing.class).isEmpty(), "he rises again after he was beaten");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", batch = "king_heals", timeoutTicks = LONG)
    public static void whoRunsAwayFindsTheDrownedKingHealedInHisRiver(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        DrownedKing king = king(stage);
        ServerPlayer player = stage.player("Ansel", stage.at(10, 0), 90);
        stage.after(40, () -> {
            king.setHealth(king.getMaxHealth() / 2);
            player.setPos(stage.at(45, 0));
        });
        stage.after(1000, () -> {
            helper.assertTrue(king.getHealth() == king.getMaxHealth() && king.isInWater() && king.stance() == DrownedKing.Stance.WAITS, "he has " + king.getHealth() + " health and " + king.stance());
            stage.level.setDayTime(Stage.AFTERNOON);
            stage.after(60, () -> {
                helper.assertTrue(stage.near(DrownedKing.class).isEmpty(), "he stands in his river by day");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "harpoon", timeoutTicks = SHORT)
    public static void theHarpoonPullsAnEnemyClose(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), Direction.SOUTH.toYRot());
        Zombie zombie = Works.spawn(stage.level, EntityType.ZOMBIE, stage.at(0, 13), 0, made -> made.setNoAi(false));
        zombie.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        zombie.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Things.HARPOON.get()));
        stage.after(20, () -> {
            player.getMainHandItem().use(stage.level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.getCooldowns().isOnCooldown(Things.HARPOON.get()), "it can be thrown again at once");
        });
        stage.until(() -> helper.assertTrue(zombie.distanceTo(player) < 5, "the zombie stands " + zombie.distanceTo(player) + " blocks away"));
    }

    private static boolean heardStep(ServerPlayer player) {
        return !NeoForge.EVENT_BUS.post(new VanillaGameEvent(player.level(), GameEvent.STEP, player.position(), GameEvent.Context.of(player, Blocks.SAND.defaultBlockState()))).isCanceled();
    }

    @GameTest(template = "empty", batch = "half_stone", timeoutTicks = SHORT)
    public static void whoCarriesTheHalfStoneWalksWithoutASound(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        ServerPlayer friend = stage.player("Berta", stage.at(2, 0), 0);
        helper.assertTrue(heardStep(player), "nobody hears an ordinary step");
        player.getInventory().add(new ItemStack(Things.HALF_STONE_ITEM.get()));
        helper.assertFalse(heardStep(player), "the step is heard all the same");
        helper.assertTrue(heardStep(friend), "the stone silences the friend too");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "meadow", timeoutTicks = SHORT)
    public static void whoFallsIntoTheHoleDiesAndTheirThingsLieAtItsEdge(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.AFTERNOON);
        BlockPos hole = stage.meadow();
        ServerPlayer player = stage.player("Ansel", Vec3.atBottomCenterOf(hole.above()), 0);
        player.getInventory().add(new ItemStack(Things.COAST_SHARD_IN_HAND.get()));
        stage.each(() -> {
            if (player.isAlive()) {
                player.setPos(player.getX(), player.getY() - 0.5, player.getZ());
            }
        });
        stage.when(player::isDeadOrDying, () -> stage.after(100, () -> {
            List<ItemEntity> lying = stage.near(ItemEntity.class).stream().filter(item -> item.getItem().is(Things.COAST_SHARD_IN_HAND.get())).toList();
            helper.assertTrue(lying.size() == 1 && lying.getFirst().getY() >= hole.getY() && Math.hypot(lying.getFirst().getX() - hole.getX(), lying.getFirst().getZ() - hole.getZ()) < Balance.get().meadow().radius() + 5, "the shard lies " + lying.stream().map(ItemEntity::position).toList());
            helper.succeed();
        }));
    }

    private static BlockPos lay(Stage stage, boolean ninth) {
        BlockPos fire = stage.middle.offset(20, 1, 40);
        stage.level.setBlockAndUpdate(fire, Blocks.CAMPFIRE.defaultBlockState());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx != 0 || dz != 0) {
                    stage.level.setBlockAndUpdate(fire.offset(dx, 0, dz), Things.SMALL_STONE.get().defaultBlockState());
                }
            }
        }
        if (ninth) {
            stage.level.setBlockAndUpdate(fire.offset(3, 0, 0), Things.SMALL_STONE.get().defaultBlockState());
        }
        return fire;
    }

    private static LostHorse horse(Stage stage) {
        return stage.near(LostHorse.class).stream().findFirst().orElse(null);
    }

    @GameTest(template = "empty", batch = "lost_horse", timeoutTicks = LONG)
    public static void aFireLaidLikeHisBringsTheHorseAndInTheMorningItComesAlong(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        stage.desert.take();
        stage.forest.take();
        BlockPos fire = lay(stage, false);
        ServerPlayer player = stage.player("Ansel", Vec3.atBottomCenterOf(fire.offset(-3, 0, 0)), 90);
        helper.assertFalse(LostHorse.laid(stage.level, fire), "eight stones are enough");
        stage.after(120, () -> lay(stage, true));
        stage.when(() -> horse(stage) != null && horse(stage).mood() == LostHorse.Mood.RESTS, () -> {
            helper.assertTrue(heard(player).contains("horse.wayfarer.finds") && horse(stage).blockPosition().closerThan(fire, 9), "it lies far from the fire");
            stage.level.setDayTime(MORNING);
        });
        String come = "horse.wayfarer.ask.come";
        stage.when(() -> horse(stage) != null && horse(stage).mood() == LostHorse.Mood.WAITS, () -> player.setPos(horse(stage).position().add(2, 0, 0)));
        stage.when(() -> offered(player).contains(come), () -> stage.after(2, () -> Talks.answer(player, offered(player).indexOf(come))));
        stage.until(() -> {
            LostHorse horse = horse(stage);
            helper.assertTrue(horse != null && horse.isTamed() && horse.isSaddled() && player.getUUID().equals(horse.getOwnerUUID()), "it does not come along: " + (horse == null ? "gone" : horse.mood() + " tamed " + horse.isTamed() + " saddled " + horse.isSaddled()) + ", heard " + heard(player));
            helper.assertTrue(horse.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.3375, "an ordinary horse can be faster");
        });
    }

    @GameTest(template = "empty", batch = "lost_horse_seeks", timeoutTicks = SHORT)
    public static void whoWalksUpToTheHorseFindsItFartherOn(GameTestHelper helper) {
        Stage stage = new Stage(helper, Stage.NIGHT);
        ServerPlayer player = stage.player("Ansel", stage.at(0, 0), 0);
        helper.assertTrue(LostHorse.stand(stage.level, player, 24), "it finds no place to stand");
        LostHorse first = horse(stage);
        stage.after(20, () -> player.setPos(first.position().add(3, 0, 0)));
        stage.when(first::isRemoved, () -> stage.after(5, () -> {
            helper.assertTrue(horse(stage) != null && horse(stage).distanceTo(player) > 20, "it is gone for good");
            helper.assertTrue(heard(player).contains("horse.wayfarer.clue.1"), "nobody says that it is gone");
            helper.succeed();
        }));
    }
}
