package io.github.roman16.wayfarer.desert;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Worm {
    static final double DEEP = -7;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final double AROUND_SHARE = 0.75;
    private static final double BENEATH_LIFT = -8.5;
    private static final double BURST_HIGH = 26;
    private static final double BURST_PACE = 0.4;
    private static final double EDGE_SHARE = 1.1;
    private static final double HORSE_AWAY = 32;
    private static final double MOVED = 0.08;
    private static final double SETTLES = 0.2;
    private static final double THERE = 1.5;
    private static final double THROWN_ASIDE = 0.35;
    private static final float COMING_TURN = 6;
    private static final float WANDER_TURN = 1.5f;
    private static final int BREAKS_TICK = 5;
    private static final int BURST_TICKS = 64;
    private static final int CLOSES_TICK = 24;
    private static final int COMPANY_BLOCKS = 256;
    private static final int DEAF_TICKS = 200;
    private static final int DIVES_TICK = 58;
    private static final int GAPES_TICK = 14;
    private static final int LISTENS_TICKS = 40;
    private static final int NEAR_BLOCKS = 176;
    private static final int NEAR_TARGET = 12;
    private static final int SEIZES_TICK = 10;
    private static final int SHOW_FROM = 40;
    private static final int STILL_TICKS = 16;
    private static final int THROWN_TICKS = 100;
    private static final int TICKS_A_SECOND = 20;

    private static final Set<UUID> above = new HashSet<>();
    private static final Map<UUID, Stood> standing = new HashMap<>();
    private static final Map<UUID, Integer> thrown = new HashMap<>();
    private static SandWorm body;
    private static int deaf;
    private static Does does = Does.WANDERS;
    private static int drummed;
    private static Runnable eaten;
    private static double lift = DEEP;
    private static boolean show;
    private static Vec3 target;
    private static int ticks;
    private static Vec3 waypoint;
    private static float yaw;

    private Worm() {}

    enum Does {
        BENEATH,
        BURSTS,
        COMES,
        WANDERS
    }

    private record Stood(Vec3 at, int since) {}

    static Does does() {
        return does;
    }

    static Optional<SandWorm> body() {
        return Optional.ofNullable(body).filter(worm -> !worm.isRemoved());
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Desert desert = Desert.of(server);
        if (desert.middle().isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        thrown.values().removeIf(until -> until < server.getTickCount());
        List<ServerPlayer> near = level.getPlayers(player -> !player.isSpectator() && Math.hypot(player.getX() - desert.x(), player.getZ() - desert.z()) < NEAR_BLOCKS);
        near.forEach(player -> watch(server, player));
        if (desert.bed().isPresent()) {
            sleeps(level, desert, near);
            return;
        }
        if (desert.done() && desert.shard() == Region.Shard.TAKEN) {
            return;
        }
        ticks++;
        switch (does) {
            case BENEATH -> beneath(level, desert);
            case BURSTS -> bursts(level, desert);
            case COMES -> comes(desert);
            case WANDERS -> wanders(level, desert);
        }
        BlockPos column = BlockPos.containing(desert.x(), 0, desert.z());
        if (level.isLoaded(column)) {
            desert.stand(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()));
        }
        embody(level, desert, near);
    }

    private static void watch(MinecraftServer server, ServerPlayer player) {
        Stood stood = standing.get(player.getUUID());
        if (stood == null || player.position().subtract(stood.at()).horizontalDistance() > MOVED) {
            standing.put(player.getUUID(), new Stood(player.position(), server.getTickCount()));
        }
    }

    private static boolean still(ServerPlayer player) {
        Stood stood = standing.get(player.getUUID());
        return stood != null && player.server.getTickCount() - stood.since() >= STILL_TICKS;
    }

    private static void embody(ServerLevel level, Desert desert, List<ServerPlayer> near) {
        Vec3 surface = surface(desert);
        if (near.isEmpty()) {
            body().ifPresent(SandWorm::discard);
            body = null;
            return;
        }
        if (body().isEmpty()) {
            if (!level.isPositionEntityTicking(BlockPos.containing(surface))) {
                return;
            }
            body = new SandWorm(Things.SAND_WORM.get(), level);
            body.follow(surface, yaw, lift, 0);
            level.addFreshEntity(body);
        }
        body.follow(surface, yaw, lift, mouth());
    }

    private static Vec3 surface(Desert desert) {
        return new Vec3(desert.x(), desert.beam().map(BlockPos::getY).orElse(0), desert.z());
    }

    private static float mouth() {
        if (does != Does.BURSTS || show) {
            return 0;
        }
        return ticks < GAPES_TICK ? Mth.clamp(ticks / 6f, 0, 1) : Mth.clamp((CLOSES_TICK - ticks) / (float) (CLOSES_TICK - GAPES_TICK), 0, 1);
    }

    private static void enter(Does next) {
        does = next;
        ticks = 0;
    }

    private static double turn(Desert desert, Vec3 to, double pace, float most) {
        double away = Math.hypot(to.x - desert.x(), to.z - desert.z());
        yaw = Mth.approachDegrees(yaw, Compasses.yaw(new Vec3(desert.x(), 0, desert.z()), to), away < NEAR_TARGET ? most * 3 : most);
        Vec3 way = away < THERE * 3 ? new Vec3(to.x - desert.x(), 0, to.z - desert.z()).normalize() : Vec3.directionFromRotation(0, yaw);
        double step = Math.min(pace, away);
        desert.moveTo(desert.x() + way.x * step, desert.z() + way.z * step);
        return away;
    }

    private static void wanders(ServerLevel level, Desert desert) {
        Balance.Worm balance = Balance.get().worm();
        lift = Mth.approach((float) lift, (float) DEEP, (float) SETTLES);
        if (target != null && ticks > LISTENS_TICKS) {
            enter(Does.COMES);
            return;
        }
        if (waypoint == null || turn(desert, waypoint, balance.wanderSpeed(), WANDER_TURN) < NEAR_TARGET) {
            waypoint = waypoint(level, desert);
        }
        BlockPos here = BlockPos.containing(surface(desert)).below();
        if (ticks > LISTENS_TICKS && level.getRandom().nextInt(balance.leapSeconds() * TICKS_A_SECOND) == 0 && level.isLoaded(here) && level.getBlockState(here).is(Hearing.GROUND)
                && level.getNearestPlayer(desert.x(), here.getY(), desert.z(), NEAR_BLOCKS, false) != null && level.getNearestPlayer(desert.x(), here.getY(), desert.z(), SHOW_FROM, false) == null) {
            show = true;
            enter(Does.BURSTS);
        }
    }

    private static Vec3 waypoint(ServerLevel level, Desert desert) {
        BlockPos middle = desert.middle().orElseThrow();
        int region = Balance.get().desert().regionBlocks();
        double angle = level.getRandom().nextDouble() * Math.PI * 2;
        List<ServerPlayer> guests = level.getPlayers(player -> !player.isSpectator() && desert.holds(player.getX(), player.getZ(), 1));
        if (!guests.isEmpty() && level.getRandom().nextBoolean()) {
            ServerPlayer guest = guests.get(level.getRandom().nextInt(guests.size()));
            return guest.position().add(Math.cos(angle) * COMPANY_BLOCKS / 4, 0, Math.sin(angle) * COMPANY_BLOCKS / 4);
        }
        double out = Math.sqrt(level.getRandom().nextDouble()) * region * AROUND_SHARE;
        return new Vec3(middle.getX() + Math.cos(angle) * out, 0, middle.getZ() + Math.sin(angle) * out);
    }

    private static void comes(Desert desert) {
        lift = Mth.approach((float) lift, (float) DEEP, (float) SETTLES);
        if (turn(desert, target, Balance.get().worm().comeSpeed(), COMING_TURN) < NEAR_TARGET) {
            enter(Does.BENEATH);
        }
    }

    private static void beneath(ServerLevel level, Desert desert) {
        lift = Mth.approach((float) lift, (float) BENEATH_LIFT, (float) SETTLES);
        double away = turn(desert, target, Balance.get().worm().comeSpeed(), COMING_TURN);
        if (away > HORSE_AWAY) {
            enter(Does.COMES);
        } else if (ticks >= Balance.get().worm().beneathTicks()) {
            desert.moveTo(target.x, target.z);
            show = false;
            enter(Does.BURSTS);
            LOGGER.debug("the worm bursts out at {}", BlockPos.containing(target).toShortString());
        } else if (ticks % 4 == 0) {
            Ground.sift(level, target, Balance.get().worm().mouthBlocks());
        }
    }

    private static void bursts(ServerLevel level, Desert desert) {
        if (ticks == 1) {
            target = null;
        }
        lift = BENEATH_LIFT + BURST_HIGH * Math.sin(Math.PI * ticks / BURST_TICKS);
        if (ticks == BREAKS_TICK || ticks == DIVES_TICK) {
            Vec3 at = surface(desert);
            if (ticks == BREAKS_TICK) {
                above.clear();
                level.getEntitiesOfClass(LivingEntity.class, around(at), Hearing::onSand).forEach(entity -> above.add(entity.getUUID()));
            }
            Ground.burst(level, at, ticks == BREAKS_TICK ? Balance.get().worm().mouthBlocks() + 2 : Balance.get().worm().mouthBlocks(), ticks == BREAKS_TICK);
        }
        if (ticks > SEIZES_TICK) {
            Vec3 way = Vec3.directionFromRotation(0, yaw);
            desert.moveTo(desert.x() + way.x * BURST_PACE, desert.z() + way.z * BURST_PACE);
        }
        if (ticks == SEIZES_TICK && !show) {
            target = null;
            seize(level, desert);
        }
        if (ticks >= BURST_TICKS) {
            enter(Does.WANDERS);
        }
    }

    private static AABB around(Vec3 at) {
        double mouth = Balance.get().worm().mouthBlocks();
        return new AABB(BlockPos.containing(at)).inflate(mouth + 1, mouth + 2, mouth + 1);
    }

    private static void seize(ServerLevel level, Desert desert) {
        if (eaten != null) {
            eaten.run();
            eaten = null;
        }
        Vec3 at = surface(desert);
        double mouth = Balance.get().worm().mouthBlocks();
        DrumBlock.fling(level, at, mouth);
        List<ServerPlayer> swallowed = new ArrayList<>();
        for (LivingEntity caught : level.getEntitiesOfClass(LivingEntity.class, around(at), LivingEntity::isAlive)) {
            if (caught.position().subtract(at).horizontalDistance() > mouth || caught instanceof Person || !above.contains(caught.getUUID())) {
                continue;
            }
            if (caught instanceof ServerPlayer player && still(player) && !player.isSpectator()) {
                swallowed.add(player);
            } else if (!(caught instanceof Player player && (player.isCreative() || player.isSpectator()))) {
                toss(level, caught, at);
            }
        }
        if (!swallowed.isEmpty()) {
            Belly.swallow(level, swallowed);
        }
    }

    private static void toss(ServerLevel level, LivingEntity caught, Vec3 from) {
        Balance.Worm balance = Balance.get().worm();
        if (caught.getVehicle() != null) {
            caught.stopRiding();
        }
        Vec3 aside = caught.position().subtract(from).multiply(1, 0, 1).normalize().scale(THROWN_ASIDE);
        caught.setDeltaMovement(aside.x, balance.throwSpeed(), aside.z);
        caught.hurtMarked = true;
        softly(caught);
        if (caught instanceof ServerPlayer player) {
            Trip.of(level.getServer()).say("worm.threw");
            player.hurt(level.damageSources().source(Things.WORM_THROW), (float) (player.getMaxHealth() * balance.throwShare()));
        }
    }

    static void softly(LivingEntity caught) {
        thrown.put(caught.getUUID(), caught.level().getServer().getTickCount() + THROWN_TICKS);
    }

    static void hear(ServerLevel level, Vec3 at, int reach, boolean drum) {
        Desert desert = Desert.of(level.getServer());
        int now = level.getServer().getTickCount();
        if (desert.bed().isPresent() || desert.shard() == Region.Shard.TAKEN || !desert.holds(at.x, at.z, EDGE_SHARE) || Math.hypot(at.x - desert.x(), at.z - desert.z()) > reach || now < deaf) {
            return;
        }
        if (drum) {
            drummed = now + TICKS_A_SECOND;
        } else if (now < drummed) {
            return;
        }
        target = at;
        if (does == Does.WANDERS && ticks > LISTENS_TICKS) {
            enter(Does.COMES);
        }
    }

    static boolean unwatched(ServerLevel level, Desert desert) {
        return level.getPlayers(player -> Math.hypot(player.getX() - desert.x(), player.getZ() - desert.z()) < NEAR_BLOCKS).isEmpty() && does == Does.WANDERS;
    }

    static void eats(ServerLevel level, Vec3 at, Runnable gone) {
        Desert desert = Desert.of(level.getServer());
        eaten = gone;
        target = at;
        desert.moveTo(at.x + NEAR_TARGET, at.z);
        enter(Does.BENEATH);
    }

    static void coughs(MinecraftServer server) {
        deaf = server.getTickCount() + DEAF_TICKS;
        if (does != Does.BURSTS) {
            target = null;
            enter(Does.WANDERS);
        }
    }

    static void struck() {
        if (does == Does.COMES || does == Does.BENEATH) {
            target = null;
            enter(Does.WANDERS);
        }
    }

    private static void sleeps(ServerLevel level, Desert desert, List<ServerPlayer> near) {
        Desert.Bed bed = desert.bed().orElseThrow();
        if (near.isEmpty()) {
            body().ifPresent(SandWorm::discard);
            body = null;
            return;
        }
        if (body().filter(SandWorm::sleeps).isEmpty()) {
            body().ifPresent(SandWorm::discard);
            body = null;
            if (!level.isPositionEntityTicking(bed.at())) {
                return;
            }
            body = new SandWorm(Things.SAND_WORM.get(), level);
            body.follow(Vec3.atBottomCenterOf(bed.at()), bed.yaw(), 0, 0);
            body.lie();
            level.addFreshEntity(body);
        }
        Sleep.breathe(level, body);
    }

    @SubscribeEvent
    static void lands(LivingFallEvent event) {
        if (!event.getEntity().level().isClientSide() && thrown.remove(event.getEntity().getUUID()) != null) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        above.clear();
        body = null;
        deaf = 0;
        does = Does.WANDERS;
        drummed = 0;
        eaten = null;
        lift = DEEP;
        show = false;
        standing.clear();
        target = null;
        thrown.clear();
        ticks = 0;
        waypoint = null;
        yaw = 0;
    }
}
