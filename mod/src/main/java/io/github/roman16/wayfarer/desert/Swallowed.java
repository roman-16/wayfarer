package io.github.roman16.wayfarer.desert;

import io.github.roman16.wayfarer.trip.Works;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;

final class Swallowed {
    private static final int BED = 2;
    private static final int LONG = 7;

    private Swallowed() {}

    static Optional<BlockState> at(int x, int y, int z) {
        BlockPos wagon = Inside.wagon();
        return wagon(x - wagon.getX(), y - wagon.getY(), z - wagon.getZ()).or(() -> litter(x, y, z));
    }

    private static Optional<BlockState> wagon(int x, int y, int z) {
        if (x < 0 || x > LONG || Math.abs(z) > BED + 1 || y < 0 || y > 5) {
            return Optional.empty();
        }
        boolean torn = x > 4 + (z + y) % 2;
        boolean wall = Math.abs(z) == BED;
        if (Math.abs(z) == BED + 1) {
            boolean wheel = x == 1 && y <= 1;
            return wheel ? Optional.of(Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, z > 0 ? Direction.SOUTH : Direction.NORTH)) : Optional.empty();
        }
        return Optional.ofNullable(switch (y) {
            case 0 -> z == 0 && x < 6 || wall && x == 1 ? Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X) : null;
            case 1 -> x < 7 - Math.abs(z) ? Blocks.SPRUCE_PLANKS.defaultBlockState() : null;
            case 2 -> wall && !torn ? Blocks.SPRUCE_FENCE.defaultBlockState() : x == 0 && z == 1 ? Blocks.LANTERN.defaultBlockState() : x == 2 && z == 1 ? Blocks.BARREL.defaultBlockState()
                    : x == 3 && z == 1 ? Blocks.HAY_BLOCK.defaultBlockState() : x == 1 || x == 2 && z == 0 ? Blocks.ORANGE_CARPET.defaultBlockState() : null;
            case 3, 4 -> wall && !torn ? (x % 2 == 0 ? Blocks.WHITE_WOOL : Blocks.ORANGE_WOOL).defaultBlockState() : null;
            case 5 -> !wall && !torn ? (x % 2 == 0 ? Blocks.WHITE_WOOL : Blocks.ORANGE_WOOL).defaultBlockState() : null;
            default -> null;
        });
    }

    private static Optional<BlockState> litter(int x, int y, int z) {
        if (y != Inside.floor(x, z) + 1 || x < 14 || x > Inside.WOUND - 8 || x > Inside.LAKE_FROM - 2 && x < Inside.LAKE_TO + 2) {
            return Optional.empty();
        }
        return Optional.ofNullable(switch (Works.mix(new BlockPos(x, y, z), 211)) {
            case 0, 1 -> Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, Math.floorMod(x + z, 16));
            case 2, 3, 4 -> Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
            case 5 -> Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
            case 6 -> Blocks.DEAD_BUSH.defaultBlockState();
            case 7 -> Blocks.STRIPPED_ACACIA_WOOD.defaultBlockState();
            case 8 -> Blocks.DECORATED_POT.defaultBlockState();
            case 9, 10, 11, 12 -> Blocks.RED_CARPET.defaultBlockState();
            default -> null;
        });
    }
}
