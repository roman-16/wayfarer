package io.github.roman16.wayfarer.dragon;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

public final class PassingDragon extends Entity {
    private static final TicketType<ChunkPos> TICKET = TicketType.create("wayfarer_dragon", Comparator.comparingLong(ChunkPos::toLong), 40);
    private static final double CLIMB = 0.6;
    private static final double SPAN = 6;
    private static final int AWAKE_CHUNKS = 3;
    public static final int AWAKE_TICKS = 10;
    private static final int CHUNK = 16;
    private static final int DIVE_BLOCKS = 96;
    private static final int EDGE_CHUNKS = 2;
    private static final int FLAP_TICKS = 24;
    private static final int LEAST_BLOCKS = 64;
    private static final int LOOK_AHEAD = 32;

    private double low = SPAN * 2;
    private double reach;
    private Vec3 way = new Vec3(0, 0, 1);
    private Vec3 over = Vec3.ZERO;
    private boolean greets;
    private boolean past;
    private boolean seen;
    private boolean burned;
    private Runnable passed = () -> {};

    public PassingDragon(EntityType<? extends PassingDragon> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
    }

    public static PassingDragon fly(ServerLevel level, Vec3 over, Vec3 way, Runnable passed) {
        Balance.Dragon balance = Balance.get().dragon();
        PassingDragon dragon = new PassingDragon(Things.PASSING_DRAGON.get(), level);
        dragon.way = way;
        dragon.over = over;
        dragon.passed = passed;
        dragon.reach = Mth.clamp((level.getServer().getPlayerList().getViewDistance() - EDGE_CHUNKS) * CHUNK, LEAST_BLOCKS, balance.flightBlocks());
        Vec3 from = over.subtract(way.scale(dragon.reach));
        dragon.moveTo(from.x, over.y + balance.flightHeight(), from.z, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), 0);
        awake(level, dragon.chunkPosition());
        level.addFreshEntity(dragon);
        return dragon;
    }

    public static PassingDragon greet(ServerLevel level, Vec3 over, Vec3 way, Runnable passed) {
        PassingDragon dragon = fly(level, over, way, passed);
        dragon.greets = true;
        return dragon;
    }

    public static void raid(ServerLevel level, Vec3 from, Vec3 way, double low, Runnable reached) {
        PassingDragon dragon = fly(level, from, way, reached);
        dragon.seen = true;
        dragon.burned = true;
        dragon.low = low;
    }

    public static void awake(ServerLevel level, ChunkPos chunk) {
        level.getChunkSource().addRegionTicket(TICKET, chunk, AWAKE_CHUNKS, chunk);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    private static boolean exposed(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && player.level().canSeeSky(BlockPos.containing(player.getEyePosition()));
    }

    private double along() {
        return position().subtract(over).dot(way);
    }

    private List<ServerPlayer> below(ServerLevel level) {
        double reach = Balance.get().dragon().seesBlocks();
        return level.getPlayers(player -> exposed(player) && player.position().subtract(over).horizontalDistance() <= reach);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (tickCount % AWAKE_TICKS == 0) {
            awake(level, chunkPosition());
        }
        Balance.Dragon balance = Balance.get().dragon();
        double along = along();
        if (!seen && !greets && along > -DIVE_BLOCKS && along < 0) {
            seen = !below(level).isEmpty();
            if (seen) {
                level.playSound(null, BlockPos.containing(over), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 5, 0.8f);
            }
        }
        Vec3 next = position().add(way.scale(balance.speed()));
        double ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(next.x + way.x * LOOK_AHEAD), Mth.floor(next.z + way.z * LOOK_AHEAD));
        double wanted = Math.max(ground, over.y) + (seen && along < low ? balance.diveHeight() : balance.flightHeight());
        setPos(next.x, getY() + Mth.clamp(wanted - getY(), -CLIMB, CLIMB), next.z);
        if (tickCount % FLAP_TICKS == 0) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE, 5, 0.8f + random.nextFloat() * 0.3f);
        }
        if (seen && !burned && along > -SPAN * 3) {
            burned = true;
            burn(level, balance);
        }
        if (along >= 0 && !past) {
            past = true;
            passed.run();
            if (greets) {
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 6, 1);
            }
        }
        if (along > reach) {
            discard();
        }
    }

    private void burn(ServerLevel level, Balance.Dragon balance) {
        for (ServerPlayer player : below(level)) {
            level.playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 4, 0.8f);
            for (int each = 0; each < balance.scorches(); each++) {
                Vec3 at = player.position().add(way.scale((each - balance.scorches() / 2.0) * SPAN * 0.75));
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
                Scorch scorch = new Scorch(Things.SCORCH.get(), level);
                scorch.setPos(at.x, y, at.z);
                level.addFreshEntity(scorch);
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
