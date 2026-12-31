package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Meadow {
    private static final double TRUNK = 1.6;
    private static final int CLEARED = 16;
    private static final int CROWN = 5;
    private static final int DEEP = 16;
    private static final int FENCE = 15;
    private static final int MOWN = 7;
    private static final int TALL = 24;
    private static final int TREE = 9;

    private static volatile Optional<BlockPos> known = Optional.empty();

    private Meadow() {}

    public record Seen(Optional<BlockPos> hole) implements CustomPacketPayload {
        public static final Type<Seen> TYPE = new Type<>(Wayfarer.id("meadow"));
        public static final StreamCodec<ByteBuf, Seen> STREAM_CODEC = ByteBufCodecs.optional(BlockPos.STREAM_CODEC).map(Seen::new, Seen::hole);

        @Override
        public Type<Seen> type() {
            return TYPE;
        }
    }

    public static void know(Optional<BlockPos> hole) {
        known = hole;
    }

    public static boolean silent(BlockPos at) {
        return known.filter(hole -> hole.closerThan(at, Balance.get().meadow().silentBlocks())).isPresent();
    }

    private static Optional<BlockPos> hole(MinecraftServer server) {
        return Trip.of(server).station(Trip.Kind.MEADOW).filter(Trip.Station::raised).map(Trip.Station::at);
    }

    private static boolean gone(BlockPos middle, BlockPos at) {
        return Math.hypot(at.getX() - middle.getX(), at.getZ() - middle.getZ()) < Balance.get().meadow().radius() + 0.5;
    }

    static BlockPos raise(ServerLevel level, Trip.Station station) {
        BlockPos middle = Land.ground(level, station.at().getX(), station.at().getZ());
        Direction side = station.facing().getClockWise();
        int radius = Balance.get().meadow().radius();
        Works.clear(level, middle.above(), CLEARED, TALL);
        mow(level, middle, radius + MOWN);
        fence(level, middle, station.facing());
        tree(level, middle, middle.relative(side, radius + 1));
        for (int dx = -radius - 2; dx <= radius + 2; dx++) {
            for (int dz = -radius - 2; dz <= radius + 2; dz++) {
                BlockPos column = middle.offset(dx, 0, dz);
                int top = Land.ground(level, column.getX(), column.getZ()).getY();
                if (gone(middle, column)) {
                    for (int y = Math.max(top, middle.getY()) + TALL; y > middle.getY() - DEEP; y--) {
                        if (!level.isEmptyBlock(column.atY(y))) {
                            Works.set(level, column.atY(y), Blocks.AIR);
                        }
                    }
                    for (int down = 0; down < 2; down++) {
                        Works.set(level, column.atY(middle.getY() - DEEP - down), Things.NOTHING.get().defaultBlockState());
                    }
                } else {
                    wall(level, column, top, middle.getY() - DEEP - 1);
                }
            }
        }
        BlockPos stone = middle.relative(side, -radius - 1);
        Works.set(level, Land.ground(level, stone.getX(), stone.getZ()).above(), Things.HALF_STONE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, side));
        PacketDistributor.sendToAllPlayers(new Seen(Optional.of(middle)));
        return middle;
    }

    private static void mow(ServerLevel level, BlockPos middle, int reach) {
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                BlockPos ground = Land.ground(level, middle.getX() + dx, middle.getZ() + dz);
                if (Math.hypot(dx, dz) > reach + Works.mix(ground, 3)) {
                    continue;
                }
                for (int up = 2; up >= 1; up--) {
                    BlockState plant = level.getBlockState(ground.above(up));
                    if (!plant.isAir() && plant.getFluidState().isEmpty() && plant.getCollisionShape(level, ground.above(up)).isEmpty()) {
                        Works.set(level, ground.above(up), Blocks.AIR);
                    }
                }
            }
        }
    }

    private static void wall(ServerLevel level, BlockPos column, int top, int bottom) {
        for (int y = top; y >= bottom; y--) {
            BlockState state = level.getBlockState(column.atY(y));
            if (y < top && (Works.hollow(state) || !state.isCollisionShapeFullBlock(level, column.atY(y)))) {
                Works.set(level, column.atY(y), top - y < 4 ? Blocks.DIRT : Blocks.STONE);
            }
        }
    }

    private static void tree(ServerLevel level, BlockPos middle, BlockPos near) {
        BlockPos foot = Land.ground(level, near.getX(), near.getZ()).above();
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int dx = -CROWN; dx <= CROWN; dx++) {
            for (int dz = -CROWN; dz <= CROWN; dz++) {
                for (int up = -1; up <= TREE + CROWN; up++) {
                    BlockPos at = foot.offset(dx, up, dz);
                    double out = Math.hypot(dx, dz);
                    double crown = Math.sqrt(dx * dx + dz * dz + Math.pow((up - TREE) * 1.35, 2)) + Works.mix(at, 3) * 0.35;
                    if (gone(middle, at)) {
                        continue;
                    }
                    if (up <= TREE && out < (up < 1 ? TRUNK + 0.6 : TRUNK - up * 0.05)) {
                        Works.set(level, at, Blocks.OAK_WOOD);
                    } else if (crown < CROWN && level.getBlockState(at).canBeReplaced()) {
                        Works.set(level, at, leaves);
                    }
                }
            }
        }
        Direction branch = Direction.getNearest(near.getX() - middle.getX(), 0, near.getZ() - middle.getZ()).getClockWise();
        for (int out = 1; out <= 3; out++) {
            Works.set(level, foot.above(TREE - 3 + out / 2).relative(branch, out + 1), Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, branch.getAxis()));
        }
    }

    private static void fence(ServerLevel level, BlockPos middle, Direction along) {
        for (int step = -FENCE; step <= FENCE; step++) {
            BlockPos at = middle.relative(along, step).relative(along.getClockWise(), 2);
            if (gone(middle, at) || Works.mix(at, 9) == 0) {
                continue;
            }
            BlockPos foot = Land.ground(level, at.getX(), at.getZ()).above();
            Works.join(level, foot, Blocks.OAK_FENCE.defaultBlockState());
        }
        for (int step = -FENCE; step <= FENCE; step++) {
            BlockPos at = middle.relative(along, step).relative(along.getClockWise(), 2);
            BlockPos foot = Land.ground(level, at.getX(), at.getZ());
            if (level.getBlockState(foot).is(Blocks.OAK_FENCE)) {
                Works.join(level, foot, Blocks.OAK_FENCE.defaultBlockState());
            }
        }
    }

    public static Optional<BlockPos> edge(ServerLevel level, BlockPos from) {
        int radius = Balance.get().meadow().radius();
        return hole(level.getServer()).filter(middle -> Math.hypot(middle.getX() - from.getX(), middle.getZ() - from.getZ()) < radius + 2)
                .flatMap(middle -> BlockPos.betweenClosedStream(middle.offset(-radius - 3, 0, -radius - 3), middle.offset(radius + 3, 0, radius + 3)).filter(at -> !gone(middle, at)).map(at -> Land.ground(level, at.getX(), at.getZ()).above())
                        .filter(at -> level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getFluidState(at).isEmpty()).min(Comparator.comparingDouble(at -> Math.hypot(at.getX() - from.getX(), at.getZ() - from.getZ()))));
    }

    @SubscribeEvent
    static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new Seen(hole(player.server)));
        }
    }

    @SubscribeEvent
    static void spawns(FinalizeSpawnEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && event.getSpawnType() == MobSpawnType.NATURAL
                && hole(level.getServer()).filter(middle -> middle.closerThan(event.getEntity().blockPosition(), Balance.get().meadow().silentBlocks())).isPresent()) {
            event.setSpawnCancelled(true);
        }
    }
}
