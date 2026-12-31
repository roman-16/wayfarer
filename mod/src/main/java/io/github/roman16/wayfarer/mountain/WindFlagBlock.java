package io.github.roman16.wayfarer.mountain;

import com.mojang.serialization.MapCodec;
import io.github.roman16.wayfarer.Things;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WindFlagBlock extends BaseEntityBlock {
    public static final int CLOTHS = 5;
    public static final IntegerProperty CLOTH = IntegerProperty.create("cloth", 0, CLOTHS - 1);
    private static final MapCodec<WindFlagBlock> CODEC = simpleCodec(WindFlagBlock::new);
    private static final VoxelShape SHAPE = Block.box(6.5, 0, 6.5, 9.5, 16, 9.5);

    public WindFlagBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CLOTH, 0));
    }

    public static final class Cloth extends BlockEntity {
        public Cloth(BlockPos at, BlockState state) {
            super(Things.WIND_FLAG_CLOTH.get(), at, state);
        }
    }

    @Override
    protected MapCodec<WindFlagBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CLOTH);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos at, BlockState state) {
        return new Cloth(at, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos at, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(CLOTH, context.getLevel().getRandom().nextInt(CLOTHS));
    }
}
