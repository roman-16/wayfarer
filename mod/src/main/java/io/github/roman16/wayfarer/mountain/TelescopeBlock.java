package io.github.roman16.wayfarer.mountain;

import com.mojang.serialization.MapCodec;
import io.github.roman16.wayfarer.trip.Trip;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class TelescopeBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<TelescopeBlock> CODEC = simpleCodec(TelescopeBlock::new);
    private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 14, 12);

    public TelescopeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<TelescopeBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos at, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos at, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer looker && Mountains.of(looker.server).library().filter(peak -> Library.eyepiece(peak.frame()).equals(at)).isPresent()) {
            Trip.of(looker.server).say(Librarian.LOOKED);
            looker.displayClientMessage(Component.translatable("telescope.wayfarer.leave", Component.keybind("key.sneak")), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
