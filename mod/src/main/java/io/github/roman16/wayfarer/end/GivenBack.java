package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.burned.BurnedTown;
import io.github.roman16.wayfarer.castle.Castle;
import io.github.roman16.wayfarer.coast.Coast;
import io.github.roman16.wayfarer.desert.Desert;
import io.github.roman16.wayfarer.gift.Flight;
import io.github.roman16.wayfarer.jungle.Jungle;
import io.github.roman16.wayfarer.mountain.Mountains;
import io.github.roman16.wayfarer.region.Bags;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.region.ShardBlock;
import io.github.roman16.wayfarer.region.ShardItem;
import io.github.roman16.wayfarer.snow.Snow;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.trip.Beams;
import io.github.roman16.wayfarer.trip.Land;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class GivenBack {
    private static final Map<String, Supplier<ShardItem>> SHARDS = Map.of(BurnedTown.ID, Things.BURNED_TOWN_SHARD_IN_HAND, Castle.ID, Things.CASTLE_SHARD_IN_HAND::get, Coast.ID, Things.COAST_SHARD_IN_HAND, Desert.ID, Things.DESERT_SHARD_IN_HAND,
            Forest.ID, Things.FOREST_SHARD_IN_HAND, Jungle.ID, Things.JUNGLE_SHARD_IN_HAND, Mountains.ID, Things.MOUNTAINS_SHARD_IN_HAND, Snow.ID, Things.SNOW_SHARD_IN_HAND);
    private static final double NINTH_BLOCKS = 3.4;
    private static final double RING_BLOCKS = 2;
    private static final double STEPS_IN = 1.3;
    private static final int AWAY_BLOCKS = 64;
    private static final int EACH_TICKS = 24;
    private static final int SAYS_TICKS = 20;
    private static Rite rite;

    private GivenBack() {}

    private static final class Rite {
        private final BlockPos fire;
        private final Set<String> lit = new HashSet<>();
        private final Vec3 ninth;
        private final List<ItemEntity> shards = new ArrayList<>();
        private final Set<UUID> stood = new HashSet<>();
        private boolean sees;
        private boolean told;
        private int ticks;

        Rite(BlockPos fire, Vec3 ninth) {
            this.fire = fire;
            this.ninth = ninth;
        }
    }

    static boolean runs() {
        return rite != null;
    }

    public static boolean lights(Region region) {
        return rite != null && rite.lit.contains(region.id());
    }

    static Vec3 ninth() {
        return rite.ninth;
    }

    static void begins(ServerLevel level, BlockPos fire) {
        Vec3 middle = Vec3.atBottomCenterOf(fire);
        Vec3 away = LastEvening.dragon().map(dragon -> middle.subtract(dragon.position())).orElse(new Vec3(0, 0, 1)).multiply(1, 0, 1).normalize();
        Vec3 column = middle.add(away.scale(NINTH_BLOCKS));
        rite = new Rite(fire, Vec3.atBottomCenterOf(Land.ground(level, BlockPos.containing(column).getX(), BlockPos.containing(column).getZ()).above()));
    }

    private static void lays(ServerLevel level, Region region, int place) {
        Vec3 at = Vec3.atBottomCenterOf(rite.fire).add(Vec3.directionFromRotation(0, place * 45).scale(RING_BLOCKS)).add(0, 0.3, 0);
        if (region.shard() != Region.Shard.TAKEN) {
            level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 16, 0.1, 0.1, 0.1, 0.01);
            level.playSound(null, rite.fire, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.PLAYERS, 1.5f, 0.6f);
            return;
        }
        ShardItem shard = SHARDS.get(region.id()).get();
        LastEvening.team(level.getServer()).stream().anyMatch(player -> Bags.takes(player, shard));
        ItemEntity lies = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(shard), 0, 0, 0);
        lies.setNeverPickUp();
        lies.setNoGravity(true);
        lies.setUnlimitedLifetime();
        lies.setInvulnerable(true);
        level.addFreshEntity(lies);
        rite.shards.add(lies);
        rite.lit.add(region.id());
        level.sendParticles(ShardBlock.dust(region.colour()), at.x, at.y + 0.3, at.z, 32, 0.2, 0.4, 0.2, 0.05);
        level.playSound(null, rite.fire, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 2, 0.6f + place * 0.08f);
        Beams.show(level.getServer());
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        if (rite == null) {
            return;
        }
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        if (rite.sees) {
            if (!Flight.sights()) {
                BlockPos fire = rite.fire;
                rite = null;
                Epilogue.begins(level, Ending.Fate.SEES, fire);
            }
            return;
        }
        List<ServerPlayer> team = LastEvening.team(server);
        if (team.stream().noneMatch(player -> player.level() == level && player.position().closerThan(rite.ninth, AWAY_BLOCKS))) {
            stops();
            return;
        }
        rite.ticks++;
        List<Region> regions = Regions.all(server);
        int place = rite.ticks / EACH_TICKS;
        if (place <= regions.size()) {
            if (rite.ticks % EACH_TICKS == 0) {
                lays(level, regions.get(place - 1), place - 1);
            }
            return;
        }
        waits(level, team);
    }

    private static void waits(ServerLevel level, List<ServerPlayer> team) {
        if (!rite.told) {
            rite.told = true;
            Talks.start(Talk.everywhere(Voice.WAYFARER, level.getServer()).say(Voice.DRAGON, "end.wayfarer.ninth").say(Voice.DRAGON, "end.wayfarer.ninth.time"));
        }
        if (rite.ticks % 2 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, rite.ninth.x, rite.ninth.y + 0.1, rite.ninth.z, 1, 0.25, 0, 0.25, 0.03);
        }
        for (ServerPlayer player : team) {
            if (player.level() == level && player.position().subtract(rite.ninth).horizontalDistance() < STEPS_IN && Math.abs(player.getY() - rite.ninth.y) < 2 && rite.stood.add(player.getUUID())) {
                player.playNotifySound(SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 2, 0.5f);
            }
        }
        List<ServerPlayer> missing = team.stream().filter(player -> !rite.stood.contains(player.getUUID())).toList();
        if (missing.isEmpty()) {
            Talks.stop(Voice.WAYFARER);
            rite.sees = true;
            rite.shards.forEach(shard -> glows(level, shard));
            team.forEach(Flight::sees);
        } else if (!rite.stood.isEmpty() && rite.ticks % SAYS_TICKS == 0) {
            team.stream().filter(player -> rite.stood.contains(player.getUUID())).forEach(player -> player.displayClientMessage(Component.translatable("end.wayfarer.waits", ComponentUtils.formatList(missing, ServerPlayer::getDisplayName)), true));
        }
    }

    private static void glows(ServerLevel level, ItemEntity shard) {
        level.sendParticles(ParticleTypes.END_ROD, shard.getX(), shard.getY() + 0.3, shard.getZ(), 24, 0.1, 0.4, 0.1, 0.12);
        shard.discard();
    }

    private static void stops() {
        rite.shards.forEach(shard -> {
            shard.setNoGravity(false);
            shard.setPickUpDelay(0);
        });
        rite = null;
        LastEvening.leaves(() -> {});
    }

    static void forget() {
        rite = null;
    }

    private static void returns(ServerPlayer player) {
        rite.shards.forEach(shard -> player.getInventory().placeItemBackInInventory(shard.getItem().copy()));
        rite = null;
    }

    @SubscribeEvent
    static void stopping(ServerStoppingEvent event) {
        if (rite == null) {
            return;
        }
        if (rite.sees) {
            LastEvening.team(event.getServer()).stream().findFirst().ifPresent(GivenBack::returns);
        } else {
            stops();
        }
    }
}
