package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Beams {
    private static final String FOREST = "forest";

    private Beams() {}

    public record Beam(String id, BlockPos at, int colour) {
        private static final StreamCodec<ByteBuf, Beam> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Beam::id, BlockPos.STREAM_CODEC, Beam::at,
                ByteBufCodecs.INT, Beam::colour, Beam::new);
    }

    public record Shown(List<Beam> beams) implements CustomPacketPayload {
        public static final Type<Shown> TYPE = new Type<>(Wayfarer.id("beams"));
        public static final StreamCodec<ByteBuf, Shown> STREAM_CODEC = Beam.STREAM_CODEC.apply(ByteBufCodecs.list()).map(Shown::new, Shown::beams);

        @Override
        public Type<Shown> type() {
            return TYPE;
        }
    }

    static List<Beam> open(MinecraftServer server) {
        Trip trip = Trip.of(server);
        return trip.begun() && !trip.shardTaken() ? List.of(new Beam(FOREST, trip.mine(), Balance.get().beam().colour())) : List.of();
    }

    public static float strength(Level level) {
        Balance.Beam balance = Balance.get().beam();
        long time = Math.floorMod(level.getDayTime(), (long) Level.TICKS_PER_DAY);
        float rising = (time - balance.duskTicks()) / (float) balance.fadeTicks();
        float setting = (balance.dawnTicks() - time) / (float) balance.fadeTicks();
        return Mth.clamp(Math.min(rising, setting), 0, 1) * (1 - level.getRainLevel(1));
    }

    static void show(MinecraftServer server) {
        PacketDistributor.sendToAllPlayers(new Shown(open(server)));
    }

    @SubscribeEvent
    static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new Shown(open(player.server)));
        }
    }
}
