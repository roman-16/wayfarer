package io.github.roman16.wayfarer.desert;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Shards;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Wound {
    static final int SEEN_BLOCKS = 14;
    private static final double GUST = 1.1;
    private static final double GUST_BLOCKS = 9;
    private static final int PULLS = 3;
    private static final int REARS_TICKS = 70;
    private static final int REST_TICKS = 50;
    private static final int SHAKES_EVERY = 20;
    private static int rearing;
    private static long rests;

    private Wound() {}

    public record Shake(float strength, int ticks) implements CustomPacketPayload {
        public static final Type<Shake> TYPE = new Type<>(Wayfarer.id("shake"));
        public static final StreamCodec<ByteBuf, Shake> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Shake::strength, ByteBufCodecs.VAR_INT, Shake::ticks, Shake::new);

        @Override
        public Type<Shake> type() {
            return TYPE;
        }
    }

    public static void pull(ServerLevel level, BlockPos at, Player by) {
        MinecraftServer server = level.getServer();
        Desert desert = Desert.of(server);
        if (desert.shard() == Region.Shard.TAKEN || level.getGameTime() < rests) {
            return;
        }
        desert.seeShard();
        desert.pull();
        Sleep.look(server.overworld(), desert);
        rests = level.getGameTime() + REST_TICKS;
        level.playSound(null, at, Things.WORM_FLINCHES.get(), SoundSource.HOSTILE, 4, 0.9f + desert.pulls() * 0.05f);
        boolean out = desert.pulls() >= PULLS;
        PacketDistributor.sendToPlayersInDimension(level, new Shake(out ? 3 : 1.5f, 30));
        if (!out) {
            level.players().stream().filter(player -> player.blockPosition().closerThan(at, GUST_BLOCKS)).forEach(player -> {
                player.setDeltaMovement(-GUST, 0.3, 0);
                player.hurtMarked = true;
            });
            Talks.narrate(level.players(), "worm.wayfarer.pull." + desert.pulls());
            return;
        }
        Shards.grab(level, at, by, desert, Things.DESERT_SHARD_IN_HAND.get());
        rearing = REARS_TICKS;
        Talks.narrate(level.players(), "worm.wayfarer.rears");
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Desert desert = Desert.of(server);
        if (desert.shard() != Region.Shard.TAKEN || desert.bed().isPresent() || desert.middle().isEmpty()) {
            return;
        }
        rearing = Math.max(0, rearing - 1);
        Optional<Desert.Bed> bed = rearing > 0 ? Optional.empty() : Sleep.bed(server.overworld(), desert);
        if (bed.isEmpty()) {
            if (server.getTickCount() % SHAKES_EVERY == 0) {
                Belly.level(server).ifPresent(inside -> PacketDistributor.sendToPlayersInDimension(inside, new Shake(3, SHAKES_EVERY * 2)));
            }
            return;
        }
        desert.lieDown(bed.get());
        Worm.body().ifPresent(SandWorm::discard);
        Belly.level(server).ifPresent(inside -> List.copyOf(inside.players()).forEach(Belly::spitOut));
        desert.give();
        desert.show(server);
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        rearing = 0;
        rests = 0;
    }
}
