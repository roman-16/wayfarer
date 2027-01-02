package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;

public final class Mound {
    private static final int RING = 8;

    private Mound() {}

    public static void raise(ServerLevel level, BlockPos place, Direction head) {
        for (int along = 0; along <= 2; along++) {
            BlockPos ground = Land.ground(level, place.relative(head, along).getX(), place.relative(head, along).getZ());
            for (Direction aside : new Direction[] {head.getClockWise(), head.getCounterClockWise()}) {
                BlockPos beside = Land.ground(level, ground.relative(aside).getX(), ground.relative(aside).getZ());
                if (Works.mix(beside, 3) != 0 && level.isEmptyBlock(beside.above())) {
                    level.setBlockAndUpdate(beside, Blocks.COARSE_DIRT.defaultBlockState());
                }
            }
            level.setBlockAndUpdate(ground, Blocks.COARSE_DIRT.defaultBlockState());
            Block stone = along == 1 ? Blocks.MOSSY_COBBLESTONE_SLAB : Blocks.COBBLESTONE_SLAB;
            if (along < 2) {
                level.setBlockAndUpdate(ground.above(), stone.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            } else {
                level.setBlockAndUpdate(ground.above(), Blocks.COBBLESTONE_WALL.defaultBlockState());
                level.setBlockAndUpdate(ground.above(2), Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.FLOOR));
            }
        }
    }

    public static void ring(ServerLevel level, BlockPos middle, int wide, Direction ninth) {
        for (int each = 0; each < RING; each++) {
            stone(level, Vec3.atCenterOf(middle).add(Vec3.directionFromRotation(0, each * 360f / RING + 22.5f).scale(wide)));
        }
        stone(level, Vec3.atCenterOf(middle.relative(ninth, wide + 2)));
    }

    private static void stone(ServerLevel level, Vec3 near) {
        BlockPos at = Land.ground(level, BlockPos.containing(near).getX(), BlockPos.containing(near).getZ()).above();
        if (level.getBlockState(at).canBeReplaced() && level.getFluidState(at).isEmpty()) {
            level.setBlockAndUpdate(at, Things.SMALL_STONE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.from2DDataValue(Works.mix(at, 4))));
        }
    }
}
