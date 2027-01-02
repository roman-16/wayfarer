package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.castle.Castle;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Beams;
import io.github.roman16.wayfarer.trip.Campfires;
import io.github.roman16.wayfarer.trip.Dark;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Epilogue {
    private static final int DARK_TICKS = 24;
    private static final int JOINED_TICKS = 40;
    private static final int MORNING = 400;
    private static final int TURNS_TICKS = 22;
    private static final Map<UUID, Integer> joining = new HashMap<>();
    private static Turn turn;

    private Epilogue() {}

    private static final class Turn {
        private final Ending.Fate fate;
        private final BlockPos fire;
        private int ticks;

        Turn(Ending.Fate fate, BlockPos fire) {
            this.fate = fate;
            this.fire = fire;
        }
    }

    public record Told(List<Component> pages) implements CustomPacketPayload {
        public static final Type<Told> TYPE = new Type<>(Wayfarer.id("told"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Told> STREAM_CODEC = ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()).map(Told::new, Told::pages);

        @Override
        public Type<Told> type() {
            return TYPE;
        }
    }

    public record Read() implements CustomPacketPayload {
        public static final Type<Read> TYPE = new Type<>(Wayfarer.id("read"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Read> STREAM_CODEC = StreamCodec.unit(new Read());

        @Override
        public Type<Read> type() {
            return TYPE;
        }
    }

    static boolean runs() {
        return turn != null;
    }

    static void begins(ServerLevel level, Ending.Fate fate, BlockPos fire) {
        turn = new Turn(fate, fire);
        level.getServer().getPlayerList().getPlayers().forEach(player -> PacketDistributor.sendToPlayer(player, new Dark(DARK_TICKS, false)));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        joining.replaceAll((id, ticks) -> ticks - 1);
        joining.entrySet().removeIf(entry -> {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null && entry.getValue() <= 0) {
                tells(player);
            }
            return player == null || entry.getValue() <= 0;
        });
        if (turn == null) {
            return;
        }
        turn.ticks++;
        if (turn.ticks == TURNS_TICKS) {
            turns(server.overworld(), turn.fate, turn.fire);
        } else if (turn.ticks > DARK_TICKS * 2) {
            turn = null;
        }
    }

    private static void turns(ServerLevel level, Ending.Fate fate, BlockPos fire) {
        MinecraftServer server = level.getServer();
        Ending.of(server).decide(fate, Pages.of(server, fate));
        Talks.silence();
        LastEvening.vanishes();
        LastFight.forget();
        Castle.of(server).stays(level.getDayTime());
        level.setDayTime((level.getDayTime() / Level.TICKS_PER_DAY + 1) * Level.TICKS_PER_DAY + MORNING);
        level.setWeatherParameters(Level.TICKS_PER_DAY, 0, false, false);
        List<ServerPlayer> there = server.getPlayerList().getPlayers().stream().filter(player -> !player.isSpectator()).toList();
        level.getChunkAt(fire);
        there.forEach(player -> wakes(level, player, fire));
        switch (fate) {
            case SEES -> OldThings.buries(level, fire, there.stream().filter(ServerPlayer::isAlive).toList());
            case KILLED -> Losses.begins(level, fire);
            default -> {}
        }
        Beams.show(server);
        server.getPlayerList().getPlayers().forEach(Epilogue::tells);
    }

    private static void wakes(ServerLevel level, ServerPlayer player, BlockPos fire) {
        if (!player.isAlive()) {
            return;
        }
        player.stopRiding();
        player.ejectPassengers();
        Vec3 at = Campfires.beside(level, fire).orElse(player.position());
        player.teleportTo(level, at.x, at.y, at.z, player.getYRot(), 0);
        player.resetFallDistance();
        player.clearFire();
        player.setHealth(player.getMaxHealth());
    }

    private static void tells(ServerPlayer player) {
        Component dragon = Truth.of(player.server).name();
        PacketDistributor.sendToPlayer(player, new Told(Ending.of(player.server).pages().stream().map(page -> (Component) Component.translatable(page, dragon)).toList()));
    }

    public static void read(Read read, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            reads(player);
        }
    }

    static void reads(ServerPlayer player) {
        Ending ending = Ending.of(player.server);
        ending.reads(player.getUUID());
        if (ending.keeps(player.getUUID())) {
            Talks.narrate(List.of(player), "end.wayfarer.grave");
        }
    }

    @SubscribeEvent
    static void unhurt(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Ending.of(player.server).unread(player.getUUID())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Ending.of(player.server).unread(player.getUUID())) {
            joining.put(player.getUUID(), JOINED_TICKS);
        }
    }

    static void forget() {
        joining.clear();
        turn = null;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
