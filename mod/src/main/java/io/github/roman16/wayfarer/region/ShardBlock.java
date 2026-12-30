package io.github.roman16.wayfarer.region;

import java.util.function.IntSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.property.Properties;

public final class ShardBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 15, 12);
    private static final int SPARKLES = 3;

    private final IntSupplier colour;
    private final Touched touched;

    public ShardBlock(Properties properties, IntSupplier colour, Touched touched) {
        super(properties);
        this.colour = colour;
        this.touched = touched;
    }

    public interface Touched {
        void by(ServerLevel level, BlockPos at, Player player);
    }

    public static DustParticleOptions dust(int colour) {
        return new DustParticleOptions(Vec3.fromRGB24(colour).toVector3f(), 1.5f);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            touched.by(server, pos, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(SPARKLES) == 0) {
            level.addParticle(dust(colour.getAsInt()), pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(), 0, 0, 0);
        }
    }
}
