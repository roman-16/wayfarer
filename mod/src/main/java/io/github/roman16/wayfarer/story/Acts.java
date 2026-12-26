package io.github.roman16.wayfarer.story;

import io.github.roman16.wayfarer.Wayfarer;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Acts {
    private static final String FINALE = "finale";
    private static final int CHECK_TICKS = 20;
    private static String shared = "";

    private Acts() {}

    public record Current(String act) implements CustomPacketPayload {
        public static final Type<Current> TYPE = new Type<>(Wayfarer.id("act"));
        public static final StreamCodec<ByteBuf, Current> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Current::act, Current::new);
        public static final Current NONE = new Current("");

        @Override
        public Type<Current> type() {
            return TYPE;
        }
    }

    private static String act(MinecraftServer server) {
        return Engine.running(server) ? Engine.main(server).map(active -> active.quest().act()).orElse(FINALE) : "";
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS != 0) {
            return;
        }
        String act = act(server);
        if (!act.equals(shared)) {
            shared = act;
            PacketDistributor.sendToAllPlayers(new Current(act));
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new Current(act(player.server)));
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        shared = "";
    }
}
