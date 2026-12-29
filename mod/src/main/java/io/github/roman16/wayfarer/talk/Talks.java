package io.github.roman16.wayfarer.talk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Talks {
    private static final int NARRATED_TICKS = 100;
    private static final Map<Talk, Set<UUID>> running = new HashMap<>();

    private Talks() {}

    public record Heard(Component by, int colour, Component text, int ticks) implements CustomPacketPayload {
        public static final Type<Heard> TYPE = new Type<>(Wayfarer.id("heard"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Heard> STREAM_CODEC = StreamCodec.composite(ComponentSerialization.STREAM_CODEC, Heard::by, ByteBufCodecs.INT,
                Heard::colour, ComponentSerialization.STREAM_CODEC, Heard::text, ByteBufCodecs.VAR_INT, Heard::ticks, Heard::new);

        @Override
        public Type<Heard> type() {
            return TYPE;
        }
    }

    public record Offered(List<Component> answers) implements CustomPacketPayload {
        public static final Type<Offered> TYPE = new Type<>(Wayfarer.id("offered"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Offered> STREAM_CODEC = ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list())
                .map(Offered::new, Offered::answers);

        @Override
        public Type<Offered> type() {
            return TYPE;
        }
    }

    public record Pick(int index) implements CustomPacketPayload {
        public static final Type<Pick> TYPE = new Type<>(Wayfarer.id("pick"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Pick> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Pick::index, Pick::new);

        @Override
        public Type<Pick> type() {
            return TYPE;
        }
    }

    public static void start(Talk talk) {
        stop(talk.about());
        running.put(talk, new HashSet<>());
    }

    public static void stop(Entity about) {
        for (Talk talk : List.copyOf(running.keySet())) {
            if (talk.about() == about) {
                running.remove(talk).forEach(player -> close(about, player));
            }
        }
    }

    public static boolean about(Entity entity) {
        return running.keySet().stream().anyMatch(talk -> talk.about() == entity);
    }

    public static void narrate(MinecraftServer server, String key, Object... with) {
        PacketDistributor.sendToAllPlayers(new Heard(Voice.NARRATOR.named(), Voice.NARRATOR.colour(), Component.translatable(key, with), NARRATED_TICKS));
    }

    private static List<ServerPlayer> audience(Talk talk) {
        Entity about = talk.about();
        double reach = talk.reach();
        return about.level() instanceof ServerLevel level
                ? level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.distanceToSqr(about) <= reach * reach) : List.of();
    }

    static void hear(Talk talk, Talk.Line line) {
        audience(talk).forEach(player -> PacketDistributor.sendToPlayer(player, heard(line)));
    }

    static void offer(Talk talk) {
        Offered offered = offered(talk);
        audience(talk).forEach(player -> PacketDistributor.sendToPlayer(player, offered));
    }

    static void chosen(Talk talk, ServerPlayer by, Component answer) {
        List<ServerPlayer> audience = audience(talk);
        for (ServerPlayer player : audience) {
            PacketDistributor.sendToPlayer(player, new Offered(List.of()));
            if (audience.size() > 1) {
                PacketDistributor.sendToPlayer(player, new Heard(by.getDisplayName(), Voice.NARRATOR.colour(), answer, Balance.get().talk().leastTicks()));
            }
        }
    }

    private static Heard heard(Talk.Line line) {
        return new Heard(line.by().named(), line.by().colour(), line.text(), line.ticks());
    }

    private static Offered offered(Talk talk) {
        return new Offered(talk.standing().stream().map(Talk.Answer::text).toList());
    }

    private static void close(Entity about, UUID player) {
        if (about.getServer() != null && about.getServer().getPlayerList().getPlayer(player) != null) {
            PacketDistributor.sendToPlayer(about.getServer().getPlayerList().getPlayer(player), new Offered(List.of()));
        }
    }

    private static boolean tick(Talk talk, Set<UUID> present) {
        Set<UUID> now = new HashSet<>();
        for (ServerPlayer player : audience(talk)) {
            now.add(player.getUUID());
            if (!present.contains(player.getUUID()) && !talk.standing().isEmpty()) {
                PacketDistributor.sendToPlayer(player, offered(talk));
            }
        }
        present.stream().filter(player -> !now.contains(player)).forEach(player -> close(talk.about(), player));
        present.clear();
        present.addAll(now);
        if (!now.isEmpty()) {
            talk.tick();
        }
        return talk.over() || talk.about().isRemoved();
    }

    public static void picked(Pick pick, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            answer(player, pick.index());
        }
    }

    public static void answer(ServerPlayer player, int index) {
        running.keySet().stream().filter(talk -> !talk.standing().isEmpty() && audience(talk).contains(player)).findFirst().ifPresent(talk -> talk.pick(player, index));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        for (Talk talk : new ArrayList<>(running.keySet())) {
            Set<UUID> present = running.get(talk);
            if (present != null && tick(talk, present)) {
                running.remove(talk);
                present.forEach(player -> close(talk.about(), player));
            }
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        silence();
    }

    public static void silence() {
        running.clear();
    }
}
