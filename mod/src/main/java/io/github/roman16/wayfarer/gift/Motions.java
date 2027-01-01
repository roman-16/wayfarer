package io.github.roman16.wayfarer.gift;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.mountain.Mountains;
import io.github.roman16.wayfarer.snow.Snow;
import io.netty.buffer.ByteBuf;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Motions {
    private static final Map<Motion, Set<UUID>> moving = new EnumMap<>(Map.of(Motion.GLIDES, new HashSet<>(), Motion.SLIDES, new HashSet<>()));

    private Motions() {}

    public enum Motion {
        GLIDES,
        SLIDES;

        private static final StreamCodec<ByteBuf, Motion> STREAM_CODEC = ByteBufCodecs.idMapper(index -> values()[index], Motion::ordinal);
    }

    public record Moves(Motion motion, boolean now) implements CustomPacketPayload {
        public static final Type<Moves> TYPE = new Type<>(Wayfarer.id("moves"));
        public static final StreamCodec<ByteBuf, Moves> STREAM_CODEC = StreamCodec.composite(Motion.STREAM_CODEC, Moves::motion, ByteBufCodecs.BOOL, Moves::now, Moves::new);

        @Override
        public Type<Moves> type() {
            return TYPE;
        }
    }

    public record Shown(int player, Motion motion, boolean now) implements CustomPacketPayload {
        public static final Type<Shown> TYPE = new Type<>(Wayfarer.id("mover"));
        public static final StreamCodec<ByteBuf, Shown> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Shown::player, Motion.STREAM_CODEC, Shown::motion, ByteBufCodecs.BOOL, Shown::now, Shown::new);

        @Override
        public Type<Shown> type() {
            return TYPE;
        }
    }

    private static boolean learned(ServerPlayer player, Motion motion) {
        return switch (motion) {
            case GLIDES -> Mountains.of(player.server).gift();
            case SLIDES -> Snow.of(player.server).gift();
        };
    }

    public static void heard(Moves moves, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            set(player, moves.motion(), moves.now() && learned(player, moves.motion()));
        }
    }

    public static void set(ServerPlayer player, Motion motion, boolean now) {
        if (now ? moving.get(motion).add(player.getUUID()) : moving.get(motion).remove(player.getUUID())) {
            if (motion == Motion.SLIDES) {
                Sliding.sits(player, now);
            }
            PacketDistributor.sendToPlayersTrackingEntity(player, new Shown(player.getId(), motion, now));
        }
    }

    public static boolean does(ServerPlayer player, Motion motion) {
        return moving.get(motion).contains(player.getUUID());
    }

    @SubscribeEvent
    static void seen(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer mover && event.getEntity() instanceof ServerPlayer watcher) {
            for (Motion motion : Motion.values()) {
                PacketDistributor.sendToPlayer(watcher, new Shown(mover.getId(), motion, does(mover, motion)));
            }
        }
    }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        moving.values().forEach(movers -> movers.remove(event.getEntity().getUUID()));
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        moving.values().forEach(Set::clear);
    }
}
