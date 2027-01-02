package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.end.Ending;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Holes {
    static final int TALL = 24;
    private static final int CHECK_TICKS = 20;
    private static final int DEEP = 16;
    private static final int FEARS_BLOCKS = 8;
    private static final String FEARED = "dragon.hole";

    private static volatile List<BlockPos> known = List.of();

    private Holes() {}

    public record Seen(List<BlockPos> middles) implements CustomPacketPayload {
        public static final Type<Seen> TYPE = new Type<>(Wayfarer.id("holes"));
        public static final StreamCodec<ByteBuf, Seen> STREAM_CODEC = BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()).map(Seen::new, Seen::middles);

        @Override
        public Type<Seen> type() {
            return TYPE;
        }
    }

    public static void know(List<BlockPos> middles) {
        known = middles;
    }

    public static boolean silent(BlockPos at) {
        return known.stream().anyMatch(hole -> hole.closerThan(at, Balance.get().meadow().silentBlocks()));
    }

    static List<BlockPos> all(MinecraftServer server) {
        Trip trip = Trip.of(server);
        return Stream.of(trip.station(Trip.Kind.MEADOW).filter(Trip.Station::raised).map(Trip.Station::at).stream(), trip.station(Trip.Kind.COUNT).filter(Trip.Station::raised).map(Doors::hole).stream(), Ending.of(server).holes().stream()).flatMap(holes -> holes).toList();
    }

    public static void show(MinecraftServer server) {
        PacketDistributor.sendToAllPlayers(new Seen(all(server)));
    }

    static double off(BlockPos middle, BlockPos at) {
        return Math.hypot(at.getX() - middle.getX(), at.getZ() - middle.getZ());
    }

    static boolean gone(BlockPos middle, BlockPos at) {
        return off(middle, at) < Balance.get().meadow().radius() + 0.5;
    }

    public static void cut(ServerLevel level, BlockPos middle) {
        int radius = Balance.get().meadow().radius();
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
                    wall(level, column, Math.min(top, middle.getY()), middle.getY() - DEEP - 1);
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

    public static Optional<BlockPos> edge(ServerLevel level, BlockPos from) {
        int radius = Balance.get().meadow().radius();
        return all(level.getServer()).stream().filter(middle -> off(middle, from) < radius + 2).findFirst()
                .flatMap(middle -> BlockPos.betweenClosedStream(middle.offset(-radius - 3, 0, -radius - 3), middle.offset(radius + 3, 0, radius + 3)).filter(at -> !gone(middle, at)).map(at -> Land.ground(level, at.getX(), at.getZ()).above())
                        .filter(at -> level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getFluidState(at).isEmpty()).min(Comparator.comparingDouble(at -> off(at, from))));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || trip.said(FEARED) || !Truth.of(server).known() || Talks.about(Voice.WAYFARER)) {
            return;
        }
        int near = Balance.get().meadow().radius() + FEARS_BLOCKS;
        boolean there = all(server).stream().anyMatch(hole -> server.overworld().players().stream().anyMatch(player -> player.isAlive() && !player.isSpectator() && !Talks.hears(player) && player.blockPosition().closerThan(hole, near)));
        if (there) {
            trip.say(FEARED);
            Talk talk = Talk.everywhere(Voice.WAYFARER, server).say(Voice.DRAGON, "hole.wayfarer.where").say(Voice.DRAGON, "hole.wayfarer.wind");
            Talks.start(talk.ask(new Answer("hole.wayfarer.ask.missing", () -> talk.say(Voice.DRAGON, "hole.wayfarer.missing").say(Voice.DRAGON, "hole.wayfarer.please")), new Answer("hole.wayfarer.ask.what", () -> talk.say(Voice.DRAGON, "hole.wayfarer.what").say(Voice.DRAGON, "hole.wayfarer.please"))));
        }
    }

    @SubscribeEvent
    static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new Seen(all(player.server)));
        }
    }

    @SubscribeEvent
    static void spawns(FinalizeSpawnEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && event.getSpawnType() == MobSpawnType.NATURAL
                && all(level.getServer()).stream().anyMatch(middle -> middle.closerThan(event.getEntity().blockPosition(), Balance.get().meadow().silentBlocks()))) {
            event.setSpawnCancelled(true);
        }
    }
}
