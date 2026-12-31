package io.github.roman16.wayfarer.jungle;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.trip.Dark;
import io.github.roman16.wayfarer.trip.Works;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Course {
    private static final double BLOWS = 1.5;
    private static final double BLOWS_UP = 0.45;
    private static final double SPITS = 0.85;
    private static final double SPITS_UP = 0.32;
    private static final double WARNS_BLOCKS = 3.2;
    private static final double SUNK = 2.5;
    private static final int BACK_TICKS = 100;
    private static final int BRIDGED = 2;
    private static final int CRUMBLE_TICKS = 14;
    private static final int DARK_TICKS = 10;
    private static final int GIVES_TICKS = 7;
    private static final int NEAR_BLOCKS = 64;
    private static final int STANDS_TICKS = 20;

    private static final Map<Slabs.Slab, Integer> back = new HashMap<>();
    private static final Map<Slabs.Slab, Integer> giving = new HashMap<>();
    private static final Map<UUID, Going> going = new HashMap<>();
    private static final Set<Integer> shown = new HashSet<>();
    private static final Set<UUID> out = new HashSet<>();

    private Course() {}

    private record Going(Vec3 to, float yaw, Vec3 speed, int at) {}

    static List<ServerPlayer> players(ServerLevel level, Grounds grounds, int blocks) {
        return level.getPlayers(player -> player.isAlive() && !player.isSpectator() && grounds.near(player.blockPosition(), blocks));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        arrive(server);
        Jungle jungle = Jungle.of(server);
        if (jungle.festival().isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        Grounds grounds = jungle.festival().get();
        List<ServerPlayer> players = players(level, grounds, NEAR_BLOCKS);
        if (players.isEmpty()) {
            return;
        }
        int now = server.getTickCount();
        slabs(level, grounds, now);
        for (ServerPlayer player : players) {
            if (!going.containsKey(player.getUUID())) {
                follow(level, jungle, grounds, player, now);
            }
        }
        if (!jungle.doorOpen() && now % STANDS_TICKS == 0) {
            stones(level, jungle, grounds);
        }
    }

    private static void follow(ServerLevel level, Jungle jungle, Grounds grounds, ServerPlayer player, int now) {
        Vec3 at = player.position();
        if (grounds.throat(at)) {
            int reached = jungle.reached(player.getUUID());
            if (out.remove(player.getUUID()) && reached > 0) {
                go(player, grounds.start(reached), grounds.startYaw(reached), Vec3.ZERO);
                level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.BLOCKS, 2, 0.5f);
            }
            return;
        }
        if (grounds.before(at)) {
            out.add(player.getUUID());
            return;
        }
        out.remove(player.getUUID());
        if (grounds.onTop(at)) {
            jungle.reach(player.getUUID(), Grounds.ROOMS);
        }
        grounds.corner(at).ifPresent(corner -> jungle.reach(player.getUUID(), corner));
        grounds.room(at).ifPresent(room -> {
            if (at.y < grounds.base().getY() + Grounds.floor(room) - SUNK) {
                falls(level, jungle, grounds, player, room);
            } else if (Slabs.rows(room) > 0) {
                treads(level, grounds, player, room, now);
            }
        });
    }

    private static void treads(ServerLevel level, Grounds grounds, ServerPlayer player, int room, int now) {
        Set<Slabs.Slab> loose = Slabs.loose(grounds, room);
        if (shown.add(room)) {
            loose.stream().min(Comparator.comparingDouble(slab -> Slabs.middle(grounds, slab).distanceToSqr(player.position().add(Vec3.atLowerCornerOf(grounds.side(room).left().getNormal()).scale(3))))).ifPresent(slab -> {
                giving.put(slab, now + GIVES_TICKS * 3);
                crumble(level, grounds, slab, 1.4f);
            });
        }
        if (now % CRUMBLE_TICKS == 0) {
            loose.stream().filter(slab -> !back.containsKey(slab) && Slabs.middle(grounds, slab).distanceTo(player.position()) < WARNS_BLOCKS).forEach(slab -> crumble(level, grounds, slab, 0.7f));
        }
        if (player.onGround() && !player.isCreative()) {
            Slabs.under(grounds, player.position()).filter(slab -> loose.contains(slab) && !back.containsKey(slab)).ifPresent(slab -> {
                if (giving.putIfAbsent(slab, now + GIVES_TICKS) == null) {
                    crumble(level, grounds, slab, 1.4f);
                }
            });
        }
    }

    private static void crumble(ServerLevel level, Grounds grounds, Slabs.Slab slab, float loud) {
        Vec3 at = Slabs.middle(grounds, slab);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SMOOTH_SANDSTONE.defaultBlockState()), at.x, at.y + 0.05, at.z, 10, 1, 0, 1, 0.02);
        level.sendParticles(ParticleTypes.DUST_PLUME, at.x, at.y + 0.1, at.z, 3, 0.9, 0, 0.9, 0.01);
        level.playSound(null, at.x, at.y, at.z, Things.SLAB_CRACKS.get(), SoundSource.BLOCKS, loud, 0.9f + level.getRandom().nextFloat() * 0.2f);
    }

    private static void slabs(ServerLevel level, Grounds grounds, int now) {
        giving.entrySet().removeIf(entry -> {
            if (entry.getValue() > now) {
                return false;
            }
            for (BlockPos at : Slabs.blocks(grounds, entry.getKey())) {
                BlockState state = level.getBlockState(at);
                if (!state.isAir()) {
                    level.setBlock(at.above(), Blocks.AIR.defaultBlockState(), Works.FLAGS);
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), Works.FLAGS);
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.05);
                }
            }
            Vec3 at = Slabs.middle(grounds, entry.getKey());
            level.playSound(null, at.x, at.y, at.z, Things.SLAB_FALLS.get(), SoundSource.BLOCKS, 2, 1);
            back.put(entry.getKey(), now + BACK_TICKS);
            return true;
        });
        back.entrySet().removeIf(entry -> {
            Vec3 middle = Slabs.middle(grounds, entry.getKey());
            boolean below = level.getPlayers(player -> player.position().distanceTo(middle) < WARNS_BLOCKS * 2 && player.getY() < middle.y - 0.5).size() > 0;
            if (entry.getValue() > now || below) {
                return false;
            }
            restore(level, grounds, entry.getKey());
            level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.7f, 0.5f);
            return true;
        });
    }

    private static void restore(ServerLevel level, Grounds grounds, Slabs.Slab slab) {
        boolean pale = slab.column() % 2 == slab.row() % 2;
        Slabs.blocks(grounds, slab).stream().filter(at -> level.getBlockState(at).canBeReplaced()).forEach(at -> level.setBlock(at, (pale ? Blocks.SMOOTH_SANDSTONE : Blocks.WHITE_TERRACOTTA).defaultBlockState(), Works.FLAGS));
    }

    private static void falls(ServerLevel level, Jungle jungle, Grounds grounds, ServerPlayer player, int room) {
        Vec3 out = Vec3.atLowerCornerOf(grounds.front().getNormal());
        go(player, grounds.spout(), grounds.front().getOpposite().toYRot(), out.scale(SPITS).add(0, SPITS_UP, 0));
        player.resetFallDistance();
        jungle.reach(player.getUUID(), room);
        fails(level, jungle, grounds, player, room);
    }

    static void fails(ServerLevel level, Jungle jungle, Grounds grounds, ServerPlayer player, int room) {
        int times = jungle.falls(room) + 1;
        jungle.falls(room, times);
        Crowd.feel(level, grounds, Crowd.Mood.LAUGHS);
        boolean helps = times == Balance.get().temple().helpFalls() || times == Balance.get().temple().helpFalls() * BRIDGED;
        if (helps) {
            help(level, grounds, room, times > Balance.get().temple().helpFalls());
        }
        Revels.shout(level, grounds, player, helps ? "helps." + room : "falls." + room + "." + (times - 1) % Revels.FALLS);
    }

    static void help(ServerLevel level, Grounds grounds, int room, boolean again) {
        if (Slabs.rows(room) > 0) {
            Slabs.firm(grounds, room).stream().flatMap(slab -> Slabs.blocks(grounds, slab).stream()).map(BlockPos::above).filter(level::isEmptyBlock).filter(at -> Works.mix(at, 3) != 0)
                    .forEach(at -> level.setBlock(at, Things.PETALS.get().defaultBlockState(), Works.FLAGS));
        }
        if (Temple.rings(room, true).size() > Temple.rings(room, false).size()) {
            Temple.moreRings(grounds, room).raise(level, Integer.MAX_VALUE);
        }
        if (again && !Temple.rings(room, false).isEmpty()) {
            Temple.bridge(grounds, room).raise(level, Integer.MAX_VALUE);
        }
    }

    static void blow(ServerLevel level, Jungle jungle, Grounds grounds, ServerPlayer player, int room) {
        Vec3 way = Vec3.atLowerCornerOf(grounds.side(room).right().getNormal());
        player.stopUsingItem();
        player.setDeltaMovement(way.scale(BLOWS).add(0, BLOWS_UP, 0));
        player.hurtMarked = true;
        level.playSound(null, player.blockPosition(), Things.HEAD_BLOWS.get(), SoundSource.BLOCKS, 2, 1);
        Vec3 from = player.getEyePosition().subtract(way.scale(2));
        level.sendParticles(ParticleTypes.CLOUD, from.x, from.y - 0.4, from.z, 24, 0.5, 0.5, 0.5, 0.1);
        fails(level, jungle, grounds, player, room);
    }

    private static void stones(ServerLevel level, Jungle jungle, Grounds grounds) {
        boolean open = true;
        for (int each : Temple.STONES) {
            BlockPos stone = Temple.stone(grounds, each);
            boolean pressed = !level.isEmptyBlock(stone.above()) || !level.getEntities((Entity) null, new AABB(stone.above()).inflate(0.6, 0, 0.6), entity -> !entity.isSpectator()).isEmpty();
            open &= pressed;
        }
        if (open) {
            jungle.openDoor();
            for (BlockPos at : Temple.door(grounds)) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(at)), at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.05);
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Works.FLAGS);
            }
            level.playSound(null, Temple.door(grounds).getFirst(), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 2, 0.5f);
            level.playSound(null, Temple.door(grounds).getFirst(), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 2, 0.5f);
            Crowd.feel(level, grounds, Crowd.Mood.CHEERS);
        }
    }

    private static void go(ServerPlayer player, Vec3 to, float yaw, Vec3 speed) {
        player.stopUsingItem();
        player.stopRiding();
        going.put(player.getUUID(), new Going(to, yaw, speed, player.server.getTickCount() + DARK_TICKS));
        PacketDistributor.sendToPlayer(player, new Dark(DARK_TICKS, false));
    }

    private static void arrive(MinecraftServer server) {
        going.entrySet().removeIf(entry -> {
            Going way = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null) {
                player.resetFallDistance();
            }
            if (way.at() > server.getTickCount()) {
                return false;
            }
            if (player != null && player.isAlive() && player.level() == server.overworld()) {
                player.teleportTo(server.overworld(), way.to().x, way.to().y, way.to().z, way.yaw(), 0);
                player.setDeltaMovement(way.speed());
                player.hurtMarked = true;
                if (way.speed().lengthSqr() > 0) {
                    server.overworld().playSound(null, player.blockPosition(), Things.HEAD_SPITS.get(), SoundSource.BLOCKS, 2, 1);
                }
            }
            return true;
        });
    }

    static void forget() {
        back.clear();
        giving.clear();
        going.clear();
        out.clear();
        shown.clear();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        going.remove(event.getEntity().getUUID());
        out.remove(event.getEntity().getUUID());
    }
}
