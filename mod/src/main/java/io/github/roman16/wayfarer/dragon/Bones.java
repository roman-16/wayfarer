package io.github.roman16.wayfarer.dragon;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.trip.Trip;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerSpawnPhantomsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Bones {
    public static final String SEEN = "end.bones";
    private static final double ROUND = 14;
    private static final int CHECK_TICKS = 40;
    private static final int CHEST_FROM = 62;
    private static final int CHEST_TO = 138;
    private static final int FINGERS = 3;
    private static final int NECK_FROM = 22;
    private static final int RIBS_EVERY = 12;
    private static final int SEES_BLOCKS = 32;
    private static final int STEP = 2;
    private static final int TAIL_TO = 318;
    private static final int WING = 15;
    private static final int WING_AT = 74;

    private final ServerLevel level;
    private final BlockPos middle;

    private Bones(ServerLevel level, BlockPos middle) {
        this.level = level;
        this.middle = middle;
    }

    public static void lie(ServerLevel level, BlockPos fountain) {
        Bones bones = new Bones(level, fountain);
        bones.spine();
        bones.ribs();
        bones.wing();
        bones.skull();
    }

    private int ground(double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
    }

    private double x(double degrees, double out) {
        return middle.getX() + 0.5 + Mth.cos((float) Math.toRadians(degrees)) * out;
    }

    private double z(double degrees, double out) {
        return middle.getZ() + 0.5 + Mth.sin((float) Math.toRadians(degrees)) * out;
    }

    private void bone(double x, int y, double z, Direction.Axis along) {
        level.setBlock(BlockPos.containing(x, y, z), Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, along), Block.UPDATE_ALL);
    }

    private static Direction.Axis along(double degrees) {
        return Math.abs(Mth.cos((float) Math.toRadians(degrees))) > 0.7 ? Direction.Axis.Z : Direction.Axis.X;
    }

    private static int lifted(double degrees) {
        if (degrees < CHEST_FROM) {
            return (int) Math.round(Mth.map(degrees, NECK_FROM, CHEST_FROM, 1, 4));
        }
        return degrees <= CHEST_TO ? 4 : (int) Math.round(Math.max(0, Mth.map(degrees, CHEST_TO, CHEST_TO + 50, 4, 0)));
    }

    private int floor(double degrees) {
        return ground(x(degrees, ROUND + 4), z(degrees, ROUND + 4));
    }

    private void spine() {
        for (int degrees = NECK_FROM; degrees <= TAIL_TO; degrees += STEP) {
            double x = x(degrees, ROUND);
            double z = z(degrees, ROUND);
            boolean tip = degrees > TAIL_TO - 60;
            if (tip && degrees % (STEP * 3) == 0) {
                continue;
            }
            int y = degrees > CHEST_TO + 40 ? ground(x, z) - (tip ? 1 : 0) : floor(degrees) + lifted(degrees);
            bone(x, y, z, along(degrees));
            if (degrees % 8 == 0 && !tip) {
                bone(x, y + 1, z, Direction.Axis.Y);
            }
        }
    }

    private void ribs() {
        for (int degrees = CHEST_FROM + 2; degrees <= CHEST_TO; degrees += RIBS_EVERY) {
            int top = floor(degrees) + 4;
            for (int side : new int[] {-1, 1}) {
                boolean broken = side > 0 && degrees == CHEST_FROM + 2 + RIBS_EVERY * 4;
                bone(x(degrees, ROUND + side), top, z(degrees, ROUND + side), along(degrees + 90));
                bone(x(degrees, ROUND + side * 2), top, z(degrees, ROUND + side * 2), along(degrees + 90));
                for (int up = 1; up <= (broken ? 1 : 4); up++) {
                    bone(x(degrees, ROUND + side * 3), top - up, z(degrees, ROUND + side * 3), Direction.Axis.Y);
                }
            }
        }
    }

    private void wing() {
        for (int out = 1; out <= WING; out++) {
            double x = x(WING_AT, ROUND + 2 + out);
            double z = z(WING_AT, ROUND + 2 + out);
            bone(x, Math.max(ground(x, z), floor(WING_AT) + 4 - out / 2), z, along(WING_AT + 90));
        }
        for (int finger = 0; finger < FINGERS; finger++) {
            double turn = WING_AT + 100 + finger * 24;
            for (int out = 1; out <= WING - finger * 2; out++) {
                if (out % 5 == 4) {
                    continue;
                }
                double x = x(WING_AT, ROUND + 2 + WING) + Mth.cos((float) Math.toRadians(turn)) * out;
                double z = z(WING_AT, ROUND + 2 + WING) + Mth.sin((float) Math.toRadians(turn)) * out;
                bone(x, ground(x, z) - 1, z, along(turn + 90));
            }
        }
    }

    private void skull() {
        BlockPos at = BlockPos.containing(x(0, ROUND), 0, z(0, ROUND)).south(2);
        BlockPos floor = at.atY(ground(at.getX(), at.getZ()));
        for (int wide = -2; wide <= 2; wide++) {
            for (int up = 0; up <= 4; up++) {
                for (int ahead = 0; ahead <= 8; ahead++) {
                    BlockPos spot = floor.offset(wide, up, -ahead);
                    boolean snout = ahead > 4;
                    boolean shell = snout ? Math.abs(wide) <= 1 && (up == 1 || up == 2) : up >= 1 && (Math.abs(wide) < 2 || up < 4);
                    boolean jaw = up == 0 && Math.abs(wide) <= 1 && ahead >= 2 && ahead <= 7;
                    boolean eye = Math.abs(wide) == 2 && up == 3 && (ahead == 3 || ahead == 4);
                    boolean socket = Math.abs(wide) == 1 && up == 3 && (ahead == 3 || ahead == 4);
                    boolean nostril = Math.abs(wide) == 1 && up == 2 && ahead == 8;
                    if ((shell || jaw) && !eye && !nostril) {
                        level.setBlock(spot, socket ? Blocks.BLACK_CONCRETE.defaultBlockState() : Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z), Block.UPDATE_ALL);
                    }
                }
            }
        }
        for (int side : new int[] {-1, 1}) {
            for (int back = 0; back <= 3; back++) {
                level.setBlock(floor.offset(side * 2, 4 + back / 2, back), Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z), Block.UPDATE_ALL);
            }
        }
    }

    @SubscribeEvent
    static void sees(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % CHECK_TICKS == 0 && player.level().dimension() == Level.END && player.position().horizontalDistance() < SEES_BLOCKS) {
            Trip.of(player.server).say(SEEN);
        }
    }

    @SubscribeEvent
    static void nobodyIsPunishedForWatching(PlayerSpawnPhantomsEvent event) {
        event.setResult(PlayerSpawnPhantomsEvent.Result.DENY);
    }
}
