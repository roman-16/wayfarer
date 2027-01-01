package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.town.Forest;
import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Beams {
    private static final int CHECK_TICKS = 20;
    private static List<Beam> shown = List.of();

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
        long time = server.overworld().getDayTime();
        return Trip.of(server).begun() ? Regions.all(server).stream().filter(region -> region.beamStands(time)).flatMap(region -> region.beam().map(at -> new Beam(region.id(), at, region.colour())).stream()).toList() : List.of();
    }

    static BlockPos first(MinecraftServer server) {
        return Forest.of(server).beam().orElseGet(() -> Trip.of(server).begin());
    }

    static Optional<BlockPos> goal(ServerPlayer player) {
        List<Region> open = Regions.all(player.server).stream().filter(region -> region.lit(player.server.overworld().getDayTime())).toList();
        Optional<String> kept = Compasses.kept(player);
        return open.stream().filter(region -> kept.filter(region.id()::equals).isPresent()).findFirst()
                .or(() -> open.stream().min(Comparator.comparingDouble(region -> region.beam().orElseThrow().distToCenterSqr(player.position())))).flatMap(Region::beam);
    }

    public static float strength(Level level) {
        return strength(level, level.getDayTime());
    }

    public static boolean glass(Player player) {
        return player.isHolding(Things.BEAM_GLASS_ITEM.get());
    }

    public static float strength(Level level, long dayTime) {
        return strength(level, dayTime, false);
    }

    public static float strength(Level level, long dayTime, boolean glass) {
        Balance.Beam balance = Balance.get().beam();
        long time = Math.floorMod(dayTime, (long) Level.TICKS_PER_DAY);
        float rising = (time - balance.duskTicks()) / (float) balance.fadeTicks();
        float setting = (balance.dawnTicks() - time) / (float) balance.fadeTicks();
        return Mth.clamp(Math.min(rising, setting), 0, 1) * (glass ? 1 : 1 - level.getRainLevel(1));
    }

    static void show(MinecraftServer server) {
        shown = open(server);
        PacketDistributor.sendToAllPlayers(new Shown(shown));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS == 0 && !open(server).equals(shown)) {
            show(server);
        }
    }

    @SubscribeEvent
    static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new Shown(open(player.server)));
        }
    }
}
