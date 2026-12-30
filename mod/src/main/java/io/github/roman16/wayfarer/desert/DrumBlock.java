package io.github.roman16.wayfarer.desert;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.property.Properties;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class DrumBlock extends Block {
    static final int BEATS = 63;
    static final IntegerProperty BEAT = IntegerProperty.create("beat", 0, BEATS);
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 11, 13);
    private static final int BEAT_TICKS = 10;
    private static final int LURED_TICKS = 30;
    private static final double LURED_PACE = 1.1;
    private static final Map<GlobalPos, Long> beating = new HashMap<>();

    public DrumBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BEAT, BEATS));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BEAT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BEAT, 0);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos at, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos at, BlockState before, boolean moved) {
        if (!before.is(this) && state.getValue(BEAT) < BEATS) {
            level.scheduleTick(at, this, BEAT_TICKS);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos at, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            level.setBlock(at, state.setValue(BEAT, 0), UPDATE_CLIENTS);
            level.scheduleTick(at, this, BEAT_TICKS);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos at, RandomSource random) {
        int beat = state.getValue(BEAT);
        if (beat >= BEATS) {
            beating.remove(GlobalPos.of(level.dimension(), at));
            return;
        }
        level.setBlock(at, state.setValue(BEAT, beat + 1), UPDATE_CLIENTS);
        level.scheduleTick(at, this, BEAT_TICKS);
        level.playSound(null, at, Things.DRUM_BEATS.get(), SoundSource.BLOCKS, 4, beat % 4 == 0 ? 0.8f : 1);
        beating.put(GlobalPos.of(level.dimension(), at.immutable()), level.getGameTime());
        if (level.dimension() == Level.OVERWORLD && level.getBlockState(at.below()).is(Hearing.GROUND)) {
            Worm.hear(level, Vec3.atBottomCenterOf(at), Balance.get().worm().drumBlocks(), true);
        }
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(at).inflate(Balance.get().worm().lureBlocks()), DrumBlock::follows)) {
            mob.setTarget(null);
            mob.getNavigation().moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, LURED_PACE);
        }
    }

    private static boolean follows(Mob mob) {
        return mob instanceof Enemy && !mob.getType().is(Tags.EntityTypes.BOSSES);
    }

    @SubscribeEvent
    static void lured(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() == null || !(event.getEntity() instanceof Mob mob) || !follows(mob) || mob.level().isClientSide()) {
            return;
        }
        long now = mob.level().getGameTime();
        beating.values().removeIf(last -> now - last > LURED_TICKS || last > now);
        boolean near = beating.keySet().stream().anyMatch(drum -> drum.dimension() == mob.level().dimension() && drum.pos().closerToCenterThan(mob.position(), Balance.get().worm().lureBlocks()));
        if (near) {
            event.setCanceled(true);
        }
    }

    static void fling(ServerLevel level, Vec3 from, double reach) {
        BlockPos.betweenClosedStream(new AABB(BlockPos.containing(from)).inflate(reach, reach, reach)).filter(at -> level.getBlockState(at).is(Things.DRUM.get())).map(BlockPos::immutable).findFirst().ifPresent(at -> {
            level.removeBlock(at, false);
            ItemEntity drum = new ItemEntity(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, new ItemStack(Things.DRUM.get()));
            drum.setDeltaMovement(level.getRandom().nextGaussian() * 0.2, 0.9, level.getRandom().nextGaussian() * 0.2);
            drum.setUnlimitedLifetime();
            level.addFreshEntity(drum);
        });
    }
}
