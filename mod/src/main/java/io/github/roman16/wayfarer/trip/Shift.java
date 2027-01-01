package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.people.Rounds;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class Shift {
    private static final int DAWN = 23000;
    private static final int DUSK = 13000;
    private static final int HAMMER_TICKS = 7;

    private final int all;
    private final List<BlockPos> laid = new ArrayList<>();
    private final Deque<Map.Entry<BlockPos, BlockState>> left;

    public Shift(ServerLevel level, Sketch sketch, Comparator<BlockPos> order) {
        left = new ArrayDeque<>(sketch.blocks().entrySet().stream().filter(next -> differs(level, next.getKey(), next.getValue())).sorted(Map.Entry.comparingByKey(order)).toList());
        all = left.size();
    }

    private static boolean differs(ServerLevel level, BlockPos at, BlockState state) {
        return !level.getBlockState(at).is(state.getBlock()) && !(level.getBlockEntity(at) instanceof Container box && !box.isEmpty());
    }

    public static double share(ServerLevel level, long since) {
        long now = level.getDayTime();
        long time = Rounds.time(level);
        if (now / Level.TICKS_PER_DAY > since / Level.TICKS_PER_DAY || time >= DAWN) {
            return 1;
        }
        long from = Math.max(DUSK, since % Level.TICKS_PER_DAY);
        return (double) (time - from) / (DAWN - from);
    }

    public boolean lay(ServerLevel level, double share, int most) {
        int placed = 0;
        while (!left.isEmpty() && laid.size() < Math.ceil(all * share) && placed++ < most) {
            Map.Entry<BlockPos, BlockState> next = left.poll();
            lay(level, next.getKey(), next.getValue());
            laid.add(next.getKey());
        }
        if (!left.isEmpty()) {
            return false;
        }
        Sketch.join(level, laid);
        return true;
    }

    public void hammer(ServerLevel level) {
        if (level.getGameTime() % HAMMER_TICKS == 0 && !laid.isEmpty()) {
            BlockPos at = laid.getLast();
            SoundType sound = level.getBlockState(at).getSoundType(level, at, null);
            level.playSound(null, at, level.isEmptyBlock(at) ? SoundEvents.STONE_BREAK : sound.getPlaceSound(), SoundSource.BLOCKS, 1, 0.8f + level.random.nextFloat() * 0.3f);
        }
    }

    private static void lay(ServerLevel level, BlockPos at, BlockState state) {
        if (!state.getCollisionShape(level, at).isEmpty()) {
            level.getEntitiesOfClass(LivingEntity.class, new AABB(at)).forEach(stands -> stands.teleportTo(stands.getX(), at.getY() + 1, stands.getZ()));
        }
        level.setBlock(at, state, Works.FLAGS);
    }
}
