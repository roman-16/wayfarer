package io.github.roman16.wayfarer.castle;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CrownBlock extends Block {
    public static final MapCodec<CrownBlock> CODEC = simpleCodec(CrownBlock::new);
    private static final VoxelShape SHAPE = box(3, 0, 3, 13, 6, 13);

    public CrownBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<CrownBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos at, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos at) {
        return canSupportCenter(level, at.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction way, BlockState other, LevelAccessor level, BlockPos at, BlockPos beside) {
        return way == Direction.DOWN && !canSurvive(state, level, at) ? Blocks.AIR.defaultBlockState() : state;
    }
}
