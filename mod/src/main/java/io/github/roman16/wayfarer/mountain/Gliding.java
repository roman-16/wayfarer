package io.github.roman16.wayfarer.mountain;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.jungle.Rope;
import io.netty.buffer.ByteBuf;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Gliding {
    private static final Set<UUID> gliding = new HashSet<>();

    private Gliding() {}

    public record Glides(boolean now) implements CustomPacketPayload {
        public static final Type<Glides> TYPE = new Type<>(Wayfarer.id("glides"));
        public static final StreamCodec<ByteBuf, Glides> STREAM_CODEC = ByteBufCodecs.BOOL.map(Glides::new, Glides::now);

        @Override
        public Type<Glides> type() {
            return TYPE;
        }
    }

    public record Shown(int player, boolean now) implements CustomPacketPayload {
        public static final Type<Shown> TYPE = new Type<>(Wayfarer.id("glider"));
        public static final StreamCodec<ByteBuf, Shown> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Shown::player, ByteBufCodecs.BOOL, Shown::now, Shown::new);

        @Override
        public Type<Shown> type() {
            return TYPE;
        }
    }

    public static boolean may(Player player, boolean gift) {
        return gift && !player.onGround() && !player.isInWater() && !player.isInLava() && !player.isPassenger() && !player.isFallFlying() && !player.getAbilities().flying && !player.isSpectator() && !player.isSleeping()
                && !player.getItemBySlot(EquipmentSlot.CHEST).canElytraFly(player);
    }

    public static void heard(Glides glides, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            glide(player, glides.now() && Mountains.of(player.server).gift());
        }
    }

    static void glide(ServerPlayer player, boolean now) {
        if (now ? gliding.add(player.getUUID()) : gliding.remove(player.getUUID())) {
            PacketDistributor.sendToPlayersTrackingEntity(player, new Shown(player.getId(), now));
        }
    }

    public static boolean glides(ServerPlayer player) {
        return gliding.contains(player.getUUID());
    }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && glides(player)) {
            player.resetFallDistance();
            ((Rope.Floating) player.connection).wayfarer$held();
            if (!may(player, true)) {
                glide(player, false);
            }
        }
    }

    @SubscribeEvent
    static void seen(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer glider && event.getEntity() instanceof ServerPlayer watcher) {
            PacketDistributor.sendToPlayer(watcher, new Shown(glider.getId(), glides(glider)));
        }
    }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        gliding.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        gliding.clear();
    }
}
