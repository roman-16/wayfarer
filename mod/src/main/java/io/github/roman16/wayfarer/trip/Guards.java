package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Rider;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.walk.HalfStone;
import io.github.roman16.wayfarer.walk.RidersCoatItem;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Guards {
    private static final double CHAIR = 0.5;
    private static final double HALF_VIEW_DEGREES = 60;
    private static final double SLEEPS = 0.5;
    private static final double WALLS = 0.5;
    private static final float ALARMED = 1;
    private static final float CALMS = 0.04f;
    private static final float WARY = 0.45f;
    private static final int CHASE_BLOCKS = 56;
    private static final int CHECK_TICKS = 5;
    private static final int DAY_ENDS = 13000;
    private static final int HOUSE_BLOCKS = 40;
    private static final int LISTENS_TICKS = 50;
    private static final int NEAR_BLOCKS = 96;
    private static final int RESTS_TICKS = 60;

    private static final Map<UUID, Integer> listening = new HashMap<>();
    private static final Map<UUID, Float> wary = new HashMap<>();
    private static boolean alarmed;
    private static int round;
    private static int rests;

    private Guards() {}

    static List<Rider> all(ServerLevel level, BlockPos house) {
        return level.getEntitiesOfClass(Rider.class, new AABB(house).inflate(NEAR_BLOCKS), rider -> rider.isAlive() && rider.getTags().contains(Cellar.GUARDS));
    }

    static boolean alarmed() {
        return alarmed;
    }

    public static void alarm(ServerLevel level, Player by) {
        Trip.of(level.getServer()).station(Trip.Kind.CELLAR).ifPresent(station -> {
            boolean fresh = !alarmed;
            alarmed = true;
            List<Rider> guards = all(level, station.at());
            guards.stream().filter(guard -> !by.isCreative() && (guard.getTarget() == null || !guard.angry())).forEach(guard -> guard.fight(by));
            if (fresh && !guards.isEmpty()) {
                Rider first = guards.stream().min(Comparator.comparingDouble(guard -> guard.distanceToSqr(by))).orElseThrow();
                level.playSound(null, first.blockPosition(), SoundEvents.PILLAGER_CELEBRATE, SoundSource.HOSTILE, 2, 0.8f);
                Talks.stop(first);
                Talks.start(Talk.with(first).reach(HOUSE_BLOCKS).say(Voice.RIDER, "guard.wayfarer.there"));
            }
        });
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS != 0) {
            return;
        }
        ServerLevel level = server.overworld();
        Trip.of(server).station(Trip.Kind.CELLAR).filter(Trip.Station::raised).filter(station -> level.isPositionEntityTicking(station.at())).ifPresent(station -> {
            if (level.getNearestPlayer(station.at().getX(), station.at().getY(), station.at().getZ(), NEAR_BLOCKS, false) == null) {
                return;
            }
            List<Rider> guards = all(level, station.at());
            Runaways.attend(level, station, guards);
            if (guards.isEmpty()) {
                alarmed = false;
            } else if (alarmed) {
                chase(level, station, guards);
            } else {
                watch(level, station, guards);
            }
        });
    }

    private static List<ServerPlayer> intruders(ServerLevel level, BlockPos house, int blocks) {
        return level.getPlayers(player -> player.isAlive() && !player.isSpectator() && !player.isCreative() && player.blockPosition().closerThan(house, blocks));
    }

    private static void chase(ServerLevel level, Trip.Station station, List<Rider> guards) {
        List<ServerPlayer> near = intruders(level, station.at(), CHASE_BLOCKS);
        if (near.isEmpty()) {
            alarmed = false;
            wary.clear();
            guards.forEach(guard -> {
                guard.calm();
                guard.setHealth(guard.getMaxHealth());
            });
            return;
        }
        for (Rider guard : guards) {
            if (guard.getTarget() == null || !guard.getTarget().isAlive() || !guard.getTarget().blockPosition().closerThan(station.at(), CHASE_BLOCKS)) {
                near.stream().min(Comparator.comparingDouble(guard::distanceToSqr)).ifPresent(guard::fight);
            }
        }
    }

    private static void watch(ServerLevel level, Trip.Station station, List<Rider> guards) {
        Frame frame = Cellar.frame(station);
        List<ServerPlayer> near = intruders(level, station.at(), HOUSE_BLOCKS).stream().filter(player -> !RidersCoatItem.worn(player)).toList();
        int now = level.getServer().getTickCount();
        for (int each = 0; each < guards.size(); each++) {
            Rider guard = guards.get(each);
            float before = wary.getOrDefault(guard.getUUID(), 0f);
            float most = 0;
            ServerPlayer noticed = null;
            for (ServerPlayer player : near) {
                float notices = notices(level, guard, guard.isSleeping(), player);
                if (notices > most) {
                    most = notices;
                    noticed = player;
                }
            }
            float after = noticed == null ? Math.max(0, before - CALMS) : Math.min(ALARMED, before + most);
            wary.put(guard.getUUID(), after);
            if (after >= ALARMED && noticed != null) {
                alarm(level, noticed);
                return;
            }
            if (noticed != null && before < WARY && after >= WARY) {
                listening.put(guard.getUUID(), now + LISTENS_TICKS);
                Talks.start(Talk.with(guard).say(Voice.RIDER, "guard.wayfarer.who"));
            }
            if (listening.getOrDefault(guard.getUUID(), 0) > now) {
                guard.halt();
                if (noticed != null && !guard.isSleeping()) {
                    guard.getLookControl().setLookAt(noticed, 40, 40);
                }
            } else {
                posts(level, frame, guard);
            }
        }
    }

    public static float notices(ServerLevel level, LivingEntity guard, boolean sleeps, ServerPlayer player) {
        double away = guard.distanceTo(player);
        boolean sees = guard.hasLineOfSight(player);
        Balance.Guards balance = Balance.get().guards();
        Vec3 to = player.position().subtract(guard.position()).multiply(1, 0, 1).normalize();
        double off = Math.toDegrees(Math.acos(Mth.clamp(to.dot(Vec3.directionFromRotation(0, guard.getYHeadRot())), -1, 1)));
        boolean day = Math.floorMod(level.getDayTime(), (long) Level.TICKS_PER_DAY) < DAY_ENDS;
        double view = sleeps || !sees || off > HALF_VIEW_DEGREES ? 0 : player.isCrouching() ? balance.seesSneaking() : day ? balance.seesByDay() : balance.seesByNight();
        double hearing = HalfStone.carried(player) || player.isCrouching() || !moves(player) ? 0 : player.isSprinting() ? balance.hearsRunning() : balance.hearsWalking();
        hearing *= (sleeps ? SLEEPS : 1) * (sees ? 1 : WALLS);
        double reach = Math.max(view, hearing);
        return away >= reach ? 0 : (float) (balance.quick() * (0.25 + 0.75 * (1 - away / reach)));
    }

    private static boolean moves(ServerPlayer player) {
        return player.getKnownMovement().horizontalDistanceSqr() > 1.0E-3;
    }

    private static void posts(ServerLevel level, Frame frame, Rider guard) {
        if (guard.isSleeping()) {
            return;
        }
        Post post = Post.of(guard);
        if (post == Post.ROUNDS) {
            Vec3 to = Cellar.feet(level, Cellar.rounds(frame).get(round % Cellar.rounds(frame).size()));
            if (guard.position().closerThan(to, 2)) {
                guard.halt();
                rests += CHECK_TICKS;
                if (rests >= RESTS_TICKS) {
                    rests = 0;
                    round++;
                }
            } else {
                guard.walk(to);
            }
            return;
        }
        Vec3 at = post == Post.PORCH ? Cellar.feet(level, Cellar.porch(frame)) : post == Post.TABLE ? Vec3.atBottomCenterOf(Cellar.seat(frame)) : Vec3.atBottomCenterOf(Cellar.bed(frame).relative(frame.right()));
        Direction looks = post == Post.BED ? frame.left() : frame.front();
        if (guard.position().closerThan(at, 1.6)) {
            guard.halt();
            Vec3 ahead = guard.getEyePosition().add(Vec3.atLowerCornerOf(looks.getNormal()).scale(4));
            guard.getLookControl().setLookAt(ahead.x, ahead.y, ahead.z);
            guard.setYBodyRot(looks.toYRot());
            if (post == Post.TABLE && !guard.sits()) {
                guard.sit(true);
                guard.moveTo(at.x, at.y + CHAIR, at.z, looks.toYRot(), 0);
            }
        } else {
            guard.sit(false);
            guard.walk(at);
        }
    }

    enum Post {
        BED,
        PORCH,
        ROUNDS,
        TABLE;

        String tag() {
            return "wayfarer.post." + name().toLowerCase(Locale.ROOT);
        }

        static Post of(Rider guard) {
            return Arrays.stream(values()).filter(post -> guard.getTags().contains(post.tag())).findFirst().orElse(PORCH);
        }
    }

    static void forget() {
        alarmed = false;
        listening.clear();
        rests = 0;
        round = 0;
        wary.clear();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
