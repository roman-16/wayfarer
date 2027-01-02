package io.github.roman16.wayfarer.talk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Acquaintances;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Talks {
    private static final int NARRATED_TICKS = 100;
    private static final Map<UUID, Talk> asking = new HashMap<>();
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
        List.copyOf(running.keySet()).stream().filter(Talk::yields).filter(other -> other.audience().isEmpty() || !Collections.disjoint(other.audience(), talk.audience())).map(Talk::about).forEach(Talks::stop);
        running.put(talk, new HashSet<>());
    }

    public static void stop(Object about) {
        for (Talk talk : List.copyOf(running.keySet())) {
            if (talk.about().equals(about)) {
                running.remove(talk).forEach(player -> close(talk, player));
            }
        }
    }

    public static boolean about(Object about) {
        return running.keySet().stream().anyMatch(talk -> talk.about().equals(about));
    }

    public static boolean byAFire() {
        return running.keySet().stream().anyMatch(talk -> talk.yields() && !talk.audience().isEmpty());
    }

    public static boolean hears(ServerPlayer player) {
        return running.keySet().stream().anyMatch(talk -> talk.audience().contains(player));
    }

    public static void narrate(MinecraftServer server, String key) {
        narrate(server.getPlayerList().getPlayers(), key);
    }

    public static void narrate(List<ServerPlayer> players, String key) {
        Heard line = new Heard(Component.empty(), Voice.NARRATOR.colour(), Component.translatable(key), NARRATED_TICKS);
        players.forEach(player -> PacketDistributor.sendToPlayer(player, line));
    }

    static void hear(Talk talk, Talk.Line line) {
        Acquaintances.speaks(talk.server(), talk);
        talk.audience().forEach(player -> PacketDistributor.sendToPlayer(player, heard(line)));
    }

    static void offer(Talk talk) {
        talk.audience().forEach(player -> ask(talk, player));
    }

    private static void ask(Talk talk, ServerPlayer player) {
        asking.put(player.getUUID(), talk);
        PacketDistributor.sendToPlayer(player, new Offered(talk.offers()));
    }

    private static void close(Talk talk, ServerPlayer player) {
        if (asking.remove(player.getUUID(), talk)) {
            running.keySet().stream().filter(other -> other != talk && other.waitsFor(player) && other.audience().contains(player)).findFirst()
                    .ifPresentOrElse(other -> ask(other, player), () -> PacketDistributor.sendToPlayer(player, new Offered(List.of())));
        }
    }

    static void settled(Talk talk) {
        talk.audience().forEach(player -> close(talk, player));
    }

    static void agrees(Talk talk, ServerPlayer by, Component answer) {
        close(talk, by);
        talk.audience().stream().filter(player -> player != by).forEach(player -> PacketDistributor.sendToPlayer(player, new Heard(by.getDisplayName(), Voice.NARRATOR.colour(), answer, Balance.get().talk().leastTicks())));
    }

    static void chosen(Talk talk, ServerPlayer by, Component answer) {
        List<ServerPlayer> audience = talk.audience();
        for (ServerPlayer player : audience) {
            close(talk, player);
            if (audience.size() > 1) {
                PacketDistributor.sendToPlayer(player, new Heard(by.getDisplayName(), Voice.NARRATOR.colour(), answer, Balance.get().talk().leastTicks()));
            }
        }
    }

    private static Heard heard(Talk.Line line) {
        return new Heard(line.by(), line.colour(), line.text(), line.ticks());
    }

    private static void close(Talk talk, UUID id) {
        ServerPlayer player = talk.server().getPlayerList().getPlayer(id);
        if (player != null) {
            close(talk, player);
        }
    }

    private static boolean tick(Talk talk, Set<UUID> present) {
        Set<UUID> now = new HashSet<>();
        for (ServerPlayer player : talk.audience()) {
            now.add(player.getUUID());
            if (!present.contains(player.getUUID()) && talk.waitsFor(player)) {
                ask(talk, player);
            }
        }
        present.stream().filter(player -> !now.contains(player)).forEach(player -> close(talk, player));
        present.clear();
        present.addAll(now);
        if (!now.isEmpty()) {
            talk.tick();
        }
        return talk.over() || talk.gone();
    }

    public static void picked(Pick pick, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            answer(player, pick.index());
        }
    }

    public static void answer(ServerPlayer player, String key) {
        Optional.ofNullable(asking.get(player.getUUID())).map(talk -> talk.place(key)).filter(index -> index >= 0).ifPresent(index -> answer(player, index));
    }

    public static void answer(ServerPlayer player, int index) {
        Optional.ofNullable(asking.get(player.getUUID())).filter(talk -> running.containsKey(talk) && talk.audience().contains(player)).ifPresent(talk -> talk.pick(player, index));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        for (Talk talk : new ArrayList<>(running.keySet())) {
            Set<UUID> present = running.get(talk);
            if (present != null && tick(talk, present)) {
                running.remove(talk);
                present.forEach(player -> close(talk, player));
            }
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        silence();
    }

    public static void silence() {
        asking.clear();
        running.clear();
    }
}
