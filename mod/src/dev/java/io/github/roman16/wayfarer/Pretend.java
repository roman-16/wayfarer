package io.github.roman16.wayfarer;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.jetbrains.annotations.Nullable;

public final class Pretend {
    private Pretend() {}

    static int join(CommandSourceStack source, String name) {
        MinecraftServer server = source.getServer();
        if (server.getPlayerList().getPlayerByName(name) != null) {
            source.sendFailure(Component.literal("pretend failed: " + name + " is already online"));
            return 0;
        }
        ServerPlayer player = player(server, name);
        source.sendSuccess(() -> Component.literal("%s is online at %.1f %.1f %.1f".formatted(name, player.getX(), player.getY(), player.getZ())), false);
        return 1;
    }

    public static ServerPlayer player(MinecraftServer server, String name) {
        GameProfile profile = new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name);
        ServerPlayer player = new ServerPlayer(server, server.overworld(), profile, ClientInformation.createDefault());
        Silent connection = new Silent();
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, player, new CommonListenerCookie(profile, 0, ClientInformation.createDefault(), false, ConnectionType.NEOFORGE));
        return player;
    }

    public static List<CustomPacketPayload> told(ServerPlayer player) {
        return player.connection.getConnection() instanceof Silent silent ? silent.told : List.of();
    }

    static int leave(CommandSourceStack source, String name) {
        ServerPlayer player = source.getServer().getPlayerList().getPlayerByName(name);
        if (player == null || !(player.connection.getConnection() instanceof Silent)) {
            source.sendFailure(Component.literal("pretend failed: " + name + " is no pretend player online"));
            return 0;
        }
        player.connection.disconnect(Component.literal("left"));
        source.sendSuccess(() -> Component.literal(name + " left"), false);
        return 1;
    }

    private static final class Silent extends Connection {
        private final List<CustomPacketPayload> told = new ArrayList<>();

        Silent() {
            super(PacketFlow.SERVERBOUND);
        }

        @Override
        public void send(Packet<?> packet, @Nullable PacketSendListener listener, boolean flush) {
            if (packet instanceof ClientboundKeepAlivePacket alive && getPacketListener() instanceof ServerCommonPacketListenerImpl common) {
                common.handleKeepAlive(new ServerboundKeepAlivePacket(alive.getId()));
            }
            if (packet instanceof ClientboundCustomPayloadPacket custom) {
                told.add(custom.payload());
            }
            if (listener != null) {
                listener.onSuccess();
            }
        }
    }
}
