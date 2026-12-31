package io.github.roman16.wayfarer.jungle;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.trip.Works;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Drums {
    private static final double STILL = 0.03;
    private static final int BEAT_TICKS = 10;
    private static final int GRACE_TICKS = 12;
    private static final int HURRY_TICKS = 30;
    private static final int LOOKS_TICKS = 50;
    private static final int MOVED_TICKS = 3;
    private static final int PLAYS_LEAST = 60;
    private static final int PLAYS_MOST = 130;
    private static final int SHOUTS_TICKS = 16;
    private static final int STAGES_BLOCKS = 64;

    private static final Map<UUID, Integer> moved = new HashMap<>();
    private static final Map<UUID, Vec3> stood = new HashMap<>();
    private static boolean chicken;
    private static boolean looks;
    private static int since;
    private static int until = PLAYS_LEAST;

    private Drums() {}

    static boolean looks() {
        return looks;
    }

    private static boolean watched(Grounds grounds, ServerPlayer player) {
        return !Jungle.of(player.server).taken() && grounds.room(player.position()).filter(room -> !Temple.heads(room).isEmpty()).filter(room -> room != Slabs.LAST || grounds.local(room, player.position()).along() > Temple.LAST_PIT_FROM + 0.5).isPresent();
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Jungle jungle = Jungle.of(server);
        if (jungle.festival().isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        Grounds grounds = jungle.festival().get();
        List<ServerPlayer> players = Course.players(level, grounds, STAGES_BLOCKS);
        if (players.isEmpty()) {
            return;
        }
        List<ServerPlayer> watched = players.stream().filter(player -> watched(grounds, player)).toList();
        since++;
        if (looks) {
            look(level, jungle, grounds, watched);
            if (since >= LOOKS_TICKS) {
                turn(level, grounds, false);
            }
            return;
        }
        boolean hurries = !watched.isEmpty() && until - since <= HURRY_TICKS;
        int every = hurries ? BEAT_TICKS / 2 : BEAT_TICKS;
        if (since % every == 0) {
            beat(level, grounds, since / every);
        }
        if (watched.isEmpty()) {
            since = Math.min(since, until - HURRY_TICKS);
            return;
        }
        if (!chicken && watched.stream().anyMatch(player -> grounds.room(player.position()).orElse(0) == 1)) {
            chicken = true;
            Vec3 at = grounds.at(1, Grounds.HALF - 6, Grounds.floor(1) + 1, Grounds.DOOR);
            Works.spawn(level, EntityType.CHICKEN, at, grounds.startYaw(1), hen -> hen.addTag("wayfarer.hen"));
            until = since + HURRY_TICKS;
        }
        if (until - since == SHOUTS_TICKS && watched.stream().anyMatch(player -> grounds.room(player.position()).filter(jungle::helped).isPresent())) {
            Revels.shout(level, grounds, watched.getFirst(), "now");
        }
        if (since >= until) {
            turn(level, grounds, true);
        }
    }

    private static void beat(ServerLevel level, Grounds grounds, int count) {
        for (int room = 0; room < Grounds.ROOMS; room++) {
            BlockPos drum = Temple.drum(grounds, room);
            boolean strong = count % 4 == 0;
            level.playSound(null, drum, Things.DRUM_BEATS.get(), SoundSource.RECORDS, 3, strong ? 0.6f : count % 4 == 3 ? 1.1f : 0.85f);
            if (strong) {
                level.sendParticles(ParticleTypes.NOTE, drum.getX() + 0.5, drum.getY() + 1.3, drum.getZ() + 0.5, 1, 0.2, 0.1, 0.2, 1);
            }
        }
    }

    private static void turn(ServerLevel level, Grounds grounds, boolean open) {
        looks = open;
        since = 0;
        until = PLAYS_LEAST + level.getRandom().nextInt(PLAYS_MOST - PLAYS_LEAST);
        moved.clear();
        stood.clear();
        for (int room = 0; room < Grounds.ROOMS; room++) {
            Temple.eyes(grounds, room).stream().filter(at -> level.getBlockState(at).is(Temple.lid(!open).getBlock())).forEach(at -> level.setBlock(at, Temple.lid(open), Works.FLAGS));
        }
        if (open) {
            level.playSound(null, grounds.base().above(Grounds.TOP), Things.HEADS_WAKE.get(), SoundSource.BLOCKS, 4, 1);
        }
    }

    private static void look(ServerLevel level, Jungle jungle, Grounds grounds, List<ServerPlayer> watched) {
        if (since < GRACE_TICKS) {
            return;
        }
        level.getEntitiesOfClass(Chicken.class, new AABB(grounds.base()).inflate(Grounds.LANE), hen -> hen.getTags().contains("wayfarer.hen") && since == GRACE_TICKS + 1).forEach(hen -> {
            hen.setDeltaMovement(Vec3.atLowerCornerOf(grounds.side(1).right().getNormal()).scale(1.6).add(0, 0.9, 0));
            hen.hurtMarked = true;
            hen.removeTag("wayfarer.hen");
            level.playSound(null, hen.blockPosition(), Things.HEAD_BLOWS.get(), SoundSource.BLOCKS, 2, 1.2f);
            Crowd.feel(level, grounds, Crowd.Mood.LAUGHS);
        });
        for (ServerPlayer player : watched) {
            Vec3 before = stood.put(player.getUUID(), player.position());
            if (before == null || player.isCreative()) {
                continue;
            }
            boolean moves = before.distanceTo(player.position()) > STILL;
            int ticks = moves ? moved.merge(player.getUUID(), 1, Integer::sum) : 0;
            if (ticks >= MOVED_TICKS) {
                moved.put(player.getUUID(), -LOOKS_TICKS);
                Course.blow(level, jungle, grounds, player, grounds.room(player.position()).orElse(1));
            }
        }
    }

    static void forget() {
        chicken = false;
        looks = false;
        moved.clear();
        since = 0;
        stood.clear();
        until = PLAYS_LEAST;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
