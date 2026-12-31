package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

final class Treetops {
    private static final int APART = 17;
    private static final int COVERS = 10;
    private static final int HIGH = 9;
    private static final int TALL = 24;
    private static final int TREES = 3;

    private Treetops() {}

    static BlockPos raise(ServerLevel level, Trip.Station station) {
        BlockPos base = Land.ground(level, station.at().getX(), station.at().getZ());
        List<BlockPos> perches = new ArrayList<>();
        for (int each = 0; each < TREES; each++) {
            Vec3 off = each == 0 ? Vec3.ZERO : Vec3.directionFromRotation(0, station.facing().toYRot() + (each == 1 ? 50 : -50)).scale(APART);
            BlockPos foot = Land.ground(level, (int) Math.floor(base.getX() + off.x), (int) Math.floor(base.getZ() + off.z)).above();
            perches.add(tree(level, foot, each));
        }
        covers(level, base, station.facing());
        Works.spawn(level, Things.TREE_ARCHER.get(), Vec3.atBottomCenterOf(perches.getFirst()), station.facing().getOpposite().toYRot(), archer -> archer.perch(perches, level.getServer().getPlayerCount()));
        return base;
    }

    private static BlockPos tree(ServerLevel level, BlockPos foot, int each) {
        Works.clear(level, foot, 3, TALL);
        int high = HIGH + each;
        BlockState trunk = Blocks.OAK_LOG.defaultBlockState();
        Works.foot(level, foot, trunk);
        for (int up = 0; up < high + 6; up++) {
            Works.set(level, foot.above(up), trunk);
            if (up < 2) {
                for (Direction way : Direction.Plane.HORIZONTAL) {
                    if (Works.mix(foot.relative(way, up + 1), 3) > up) {
                        BlockPos root = foot.relative(way).above(up);
                        Works.set(level, root, Blocks.OAK_WOOD);
                        Works.foot(level, root, trunk);
                    }
                }
            }
        }
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                for (int dy = 3; dy <= 8; dy++) {
                    double wide = dy < 5 ? 4.6 : dy < 7 ? 4 : 2.6;
                    BlockPos at = foot.offset(dx, high + dy, dz);
                    if (Math.hypot(dx, dz) + Works.mix(at, 3) * 0.4 < wide && level.getBlockState(at).canBeReplaced()) {
                        Works.set(level, at, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                    }
                }
                BlockPos plank = foot.offset(dx, high - 1, dz);
                if (Math.max(Math.abs(dx), Math.abs(dz)) == 1) {
                    Works.set(level, plank, Works.mix(plank, 3) == 0 ? Blocks.STRIPPED_OAK_WOOD : Blocks.SPRUCE_PLANKS);
                } else if (Math.abs(dx) + Math.abs(dz) == 2 && dx * dz == 0) {
                    Works.set(level, plank, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, dx == 0 ? Direction.Axis.Z : Direction.Axis.X));
                }
            }
        }
        Works.set(level, foot.offset(-1, high, -1), Blocks.BARREL);
        return foot.offset(1, high, 0);
    }

    private static void covers(ServerLevel level, BlockPos base, Direction facing) {
        for (int each = 0; each < COVERS; each++) {
            BlockPos seed = base.offset(each * 7, 3, each * 13);
            Vec3 way = Vec3.directionFromRotation(0, facing.getOpposite().toYRot() + (each % 5 - 2) * 26 + Works.mix(seed, 12)).scale(9 + each * 2.6);
            BlockPos at = Land.ground(level, (int) Math.floor(base.getX() + way.x), (int) Math.floor(base.getZ() + way.z)).above();
            if (!level.getBlockState(at).canBeReplaced() || !level.getFluidState(at).isEmpty()) {
                continue;
            }
            if (each % 3 == 0) {
                for (int up = 0; up < 5 + Works.mix(seed, 3); up++) {
                    Works.set(level, at.above(up), up == 0 ? Blocks.OAK_WOOD : Blocks.OAK_LOG);
                }
            } else {
                for (BlockPos stone : BlockPos.betweenClosed(at.offset(-1, 0, 0), at.offset(each % 2, 1 + each % 3 / 2, 1))) {
                    if (level.getBlockState(stone).canBeReplaced() && (Works.mix(stone, 4) != 0 || stone.getY() == at.getY())) {
                        Works.set(level, stone, Works.mix(stone, 3) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE);
                        Works.foot(level, stone, Blocks.COBBLESTONE.defaultBlockState());
                    }
                }
            }
        }
    }
}
