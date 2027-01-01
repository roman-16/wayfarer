package io.github.roman16.wayfarer.burned;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.burned.BurnedTown.Stands;
import io.github.roman16.wayfarer.dragon.LuredDragon;
import io.github.roman16.wayfarer.dragon.LuredDragon.Act;
import io.github.roman16.wayfarer.dragon.Scorch;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.gift.CallBells;
import io.github.roman16.wayfarer.region.Region.Shard;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Shards;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Luring {
    private static final double BREATH_FROM = 26;
    private static final double BREATH_TO = -4;
    private static final int ALONE_TICKS = 300;
    private static final int BREATHS = 14;
    private static final int BURNS_SECONDS = 3;
    private static final int COOLS_TICKS = 24;
    private static final int CRUMBLES_TICKS = 30;
    private static final int FIRES_OUT = 3;
    private static final int HANGS_TICKS = 10;
    private static final int NEAR_BLOCKS = 96;
    private static final int OPEN_BLOCKS = 9;
    private static final int QUIET_TICKS = 50;
    private static final int TICKS_A_SECOND = 20;
    private static final int UNDER_BLOCKS = 3;

    private static boolean called;
    private static LuredDragon dragon;
    private static boolean judged;
    private static boolean hit;
    private static int hidesUnder = -1;
    private static int lonely;
    private static Scene scene = Scene.NONE;
    private static int since;

    private Luring() {}

    private enum Scene {
        NONE,
        BURNS,
        QUIET,
        SMALL,
        LANDS,
        TALKS
    }

    static boolean goesOn() {
        return dragon != null;
    }

    private static boolean ready(ServerLevel level, BurnedTown town) {
        return town.hangs() && town.risen(level.getDayTime()) && town.soft() < BurnedTown.SOFTEST;
    }

    public static boolean pulls(ServerLevel level, BlockPos at) {
        BurnedTown town = BurnedTown.of(level.getServer());
        Optional<Frame> frame = town.standing(Stands.TOWN);
        if (level.dimension() != Level.OVERWORLD || frame.isEmpty() || at.getX() != frame.get().origin().getX() || at.getZ() != frame.get().origin().getZ()) {
            return false;
        }
        level.playSound(null, at, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 1, 0.7f);
        bell(level, frame.get()).ifPresent(bell -> strikes(level, bell));
        return true;
    }

    static Optional<GreatBell> bell(ServerLevel level, Frame frame) {
        return level.getEntitiesOfClass(GreatBell.class, new AABB(frame.origin()).inflate(Belfry.EDGE, Belfry.TOP * 2.0, Belfry.EDGE)).stream().findFirst();
    }

    static void strikes(ServerLevel level, GreatBell bell) {
        BurnedTown town = BurnedTown.of(level.getServer());
        if (bell.buried()) {
            Talks.narrate(level.getPlayers(player -> player.distanceTo(bell) < OPEN_BLOCKS), "burned.wayfarer.stuck");
            return;
        }
        bell.swing();
        if (!ready(level, town)) {
            return;
        }
        called = true;
        if (dragon == null) {
            Vec3 way = Vec3.directionFromRotation(0, level.random.nextFloat() * 360);
            dragon = LuredDragon.comes(level, bell.position(), way, () -> struck(level));
            dragon.roar(0.7f);
            voice(level, town.soft() == 0 && !Trip.of(level.getServer()).said("lure.first") ? "first" : "again");
            Trip.of(level.getServer()).say("lure.first");
        }
    }

    private static Talk voice(ServerLevel level, String line) {
        Talk talk = Talk.everywhere(Voice.WAYFARER, level.getServer()).say(Voice.WAYFARER, "lure.wayfarer." + line);
        Talks.start(talk);
        return talk;
    }

    private static List<ServerPlayer> above(ServerLevel level, Frame frame) {
        return level.getPlayers(player -> player.isAlive() && !player.isSpectator() && Belfry.up(frame, player.position()));
    }

    private static boolean seen(ServerLevel level, Frame frame) {
        return above(level, frame).stream().anyMatch(player -> level.canSeeSky(BlockPos.containing(player.getEyePosition())));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        BurnedTown town = BurnedTown.of(event.getServer());
        Optional<Frame> standing = town.standing(Stands.TOWN);
        if (standing.isEmpty()) {
            return;
        }
        Frame frame = standing.get();
        if (!town.shardSeen() && town.hangs() && town.risen(level.getDayTime()) && !above(level, frame).isEmpty()) {
            town.seeShard();
        }
        if (dragon == null) {
            owed(level, town, frame);
            return;
        }
        if (dragon.isRemoved()) {
            forget();
            return;
        }
        dragon.awake(level);
        boolean near = level.players().stream().anyMatch(player -> player.isAlive() && player.position().closerThan(Belfry.bell(frame), NEAR_BLOCKS));
        lonely = near ? 0 : lonely + 1;
        if (lonely > ALONE_TICKS && scene != Scene.TALKS) {
            dragon.leave();
        }
        if (dragon.act() == Act.LEAVES) {
            return;
        }
        since++;
        switch (scene) {
            case NONE -> lures(level, town, frame);
            case BURNS -> burns(level, town, frame);
            case QUIET -> {
                if (since > QUIET_TICKS) {
                    step(Scene.SMALL);
                    voice(level, "small");
                }
            }
            case SMALL -> {
                if (!Talks.about(Voice.WAYFARER) && dragon.circles()) {
                    step(Scene.LANDS);
                    Direction side = side(level, frame);
                    dragon.land(Belfry.perch(frame, side), side);
                }
            }
            case LANDS -> {
                if (dragon.act() == Act.SITS && since > LuredDragon.LANDS_TICKS + QUIET_TICKS) {
                    step(Scene.TALKS);
                    Confession.faceToFace(level);
                }
            }
            case TALKS -> {
                if (!Talks.about(Voice.WAYFARER) && since > QUIET_TICKS) {
                    dragon.leave();
                }
            }
        }
    }

    private static void step(Scene next) {
        scene = next;
        since = 0;
    }

    private static void lures(ServerLevel level, BurnedTown town, Frame frame) {
        if (dragon.act() == Act.DIVES) {
            dives(level, town, frame);
        } else if (called && dragon.circles() && since > COOLS_TICKS && !Talks.about(Voice.WAYFARER)) {
            judged = false;
            hit = false;
            dragon.dive();
            voice(level, "wait");
        }
    }

    private static void dives(ServerLevel level, BurnedTown town, Frame frame) {
        double away = dragon.away();
        if (!judged && away <= Balance.get().bell().callsBlocks()) {
            judged = true;
            called = false;
            hit = seen(level, frame);
            voice(level, hit ? "now" : "lost");
            if (!hit) {
                dragon.roar(1.2f);
                dragon.pullUp();
                since = 0;
                return;
            }
        }
        if (hit && away <= BREATH_FROM && away >= BREATH_TO) {
            breathes(level, frame, away);
        }
        if (hit && away <= 0) {
            hit = false;
            strike(level, town, frame);
        }
    }

    private static void breathes(ServerLevel level, Frame frame, double away) {
        Vec3 mouth = dragon.mouth();
        Vec3 to = Belfry.bell(frame).add(0, 1, 0).subtract(mouth);
        Vec3 way = to.length() < 1 ? new Vec3(0, -1, 0) : to.normalize();
        for (ServerPlayer player : level.getPlayers(player -> player.distanceTo(dragon) < NEAR_BLOCKS * 2)) {
            for (int each = 0; each < BREATHS; each++) {
                Vec3 at = mouth.add(way.scale(level.random.nextDouble() * Math.min(to.length(), 12)));
                level.sendParticles(player, ParticleTypes.FLAME, true, at.x, at.y, at.z, 0, way.x + level.random.nextGaussian() * 0.12, way.y + level.random.nextGaussian() * 0.12, way.z + level.random.nextGaussian() * 0.12, 0.9);
            }
        }
        if (since % 4 == 0) {
            level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 5, 0.6f + (float) Math.max(0, away) * 0.01f);
        }
    }

    private static void strike(ServerLevel level, BurnedTown town, Frame frame) {
        hidesUnder = hides(level, town, frame);
        town.soften();
        for (int[] spot : new int[][] {{0, 0}, {3, 1}, {-3, -1}, {1, -3}, {-1, 3}, {0, 6}, {6, 0}, {0, -6}, {-6, 0}}) {
            Scorch scorch = new Scorch(Things.SCORCH.get(), level);
            Vec3 at = Vec3.atBottomCenterOf(frame.at(spot[0], Belfry.TOP + 1, spot[1]));
            scorch.setPos(at);
            level.addFreshEntity(scorch);
        }
        above(level, frame).stream().filter(player -> level.canSeeSky(BlockPos.containing(player.getEyePosition()))).forEach(player -> {
            player.igniteForSeconds(BURNS_SECONDS);
            player.hurt(level.damageSources().inFire(), Balance.get().bell().flash());
        });
        Vec3 bell = Belfry.bell(frame);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, bell.x, bell.y, bell.z, 1, 0, 0, 0, 0);
        level.playSound(null, bell.x, bell.y, bell.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3, 0.7f);
        level.playSound(null, bell.x, bell.y, bell.z, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 5, 0.4f);
        bell(level, frame).ifPresent(hangs -> hangs.soften(town.soft() < BurnedTown.SOFTEST ? town.soft() : BurnedTown.SOFTEST - 1));
        step(Scene.BURNS);
    }

    private static int hides(ServerLevel level, BurnedTown town, Frame frame) {
        List<Integer> stand = IntStream.range(0, Belfry.ARCHES).filter(arch -> !town.broken(arch)).boxed().toList();
        return stand.stream().min(Comparator.comparingDouble(arch -> above(level, frame).stream().mapToDouble(player -> player.position().distanceTo(Vec3.atCenterOf(Belfry.arch(frame, arch)))).min().orElse(arch))).orElse(-1);
    }

    private static void burns(ServerLevel level, BurnedTown town, Frame frame) {
        int out = Balance.get().dragon().burnSeconds() * TICKS_A_SECOND;
        if (hidesUnder >= 0) {
            if (since == out) {
                BlockPos arch = Belfry.arch(frame, hidesUnder);
                Talks.narrate(above(level, frame).stream().filter(player -> player.blockPosition().closerThan(arch, UNDER_BLOCKS)).toList(), "burned.wayfarer.cracks");
            }
            if (since > out && since < out + CRUMBLES_TICKS && since % 6 == 0) {
                crack(level, frame, 0.5f);
            }
            if (since == out + CRUMBLES_TICKS) {
                crumble(level, town, frame);
            }
        }
        if (town.soft() >= BurnedTown.SOFTEST && since == out) {
            bell(level, frame).ifPresent(hangs -> hangs.soften(BurnedTown.SOFTEST));
            level.playSound(null, Belfry.shard(frame), SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 3, 0.6f);
        }
        if (since < out + CRUMBLES_TICKS + GreatBell.MELTS_TICKS / 2) {
            return;
        }
        if (town.soft() >= BurnedTown.SOFTEST) {
            drop(level, town, frame);
            step(Scene.QUIET);
        } else {
            step(Scene.NONE);
            String told = town.soft() == 1 ? "story.one" : "story.two";
            voice(level, told).say(Voice.WAYFARER, "lure.wayfarer." + told + ".more").say(Voice.WAYFARER, "lure.wayfarer." + told + ".ring");
        }
    }

    private static void crack(ServerLevel level, Frame frame, float loud) {
        for (BlockPos at : Belfry.stones(frame, hidesUnder)) {
            BlockState stone = level.getBlockState(at);
            if (!stone.isAir() && level.random.nextInt(4) == 0) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, stone), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 4, 0.3, 0.1, 0.3, 0);
            }
        }
        level.playSound(null, Belfry.arch(frame, hidesUnder), SoundEvents.DEEPSLATE_BRICKS_BREAK, SoundSource.BLOCKS, loud * 2, 0.6f);
    }

    private static void crumble(ServerLevel level, BurnedTown town, Frame frame) {
        crack(level, frame, 1);
        for (BlockPos at : Belfry.stones(frame, hidesUnder)) {
            BlockState stone = level.getBlockState(at);
            if (!stone.isAir()) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, stone), at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.05);
                Works.set(level, at, Blocks.AIR);
            }
        }
        level.playSound(null, Belfry.arch(frame, hidesUnder), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.2f, 1.4f);
        town.breaks(hidesUnder);
        hidesUnder = -1;
    }

    private static void drop(ServerLevel level, BurnedTown town, Frame frame) {
        town.falls();
        BlockPos at = Belfry.shard(frame);
        for (int up = 1; up <= FIRES_OUT; up++) {
            Works.set(level, frame.at(0, Belfry.TOP + up, 0), Blocks.AIR);
        }
        for (BlockPos bronze : Belfry.spilled(frame)) {
            Works.set(level, bronze, Blocks.WAXED_EXPOSED_COPPER);
        }
        level.setBlockAndUpdate(at, Things.BURNED_TOWN_SHARD.get().defaultBlockState());
        for (int up = 0; up < HANGS_TICKS; up++) {
            BlockPos rope = Belfry.rope(frame).above(up);
            if (level.getBlockState(rope).is(Things.TAUT_ROPE.get())) {
                Works.set(level, rope, Blocks.AIR);
            }
        }
        level.playSound(null, at, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.5f, 0.6f);
        level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 3, 0.6f);
        town.seeShard();
    }

    private static Direction side(ServerLevel level, Frame frame) {
        List<Direction> sides = Direction.Plane.HORIZONTAL.stream().toList();
        return above(level, frame).stream().min(Comparator.comparingDouble(player -> player.position().distanceToSqr(Belfry.bell(frame))))
                .flatMap(player -> sides.stream().filter(side -> Belfry.perch(frame, side).distanceTo(player.position()) > 5).min(Comparator.comparingDouble(side -> Belfry.perch(frame, side).distanceToSqr(player.position())))).orElse(frame.front());
    }

    private static void owed(ServerLevel level, BurnedTown town, Frame frame) {
        if (Truth.of(level.getServer()).known() || level.getGameTime() % TICKS_A_SECOND != 0) {
            return;
        }
        if (town.fallen() && !above(level, frame).isEmpty() && !Talks.about(Voice.WAYFARER)) {
            dragon = LuredDragon.comes(level, Belfry.bell(frame), Vec3.atLowerCornerOf(frame.back().getNormal()), () -> struck(level));
            step(Scene.QUIET);
        } else if (town.shard() == Shard.LEFT && !town.fallen() && level.getServer().getPlayerList().getPlayers().stream().noneMatch(Talks::hears)) {
            Confession.fromAfar(level.getServer());
        }
    }

    static boolean owes(MinecraftServer server) {
        BurnedTown town = BurnedTown.of(server);
        return (town.fallen() || town.shard() == Shard.LEFT) && !Truth.of(server).known() && dragon == null;
    }

    private static void struck(ServerLevel level) {
        if (dragon == null || dragon.act() == Act.LEAVES) {
            return;
        }
        Talks.stop(Voice.WAYFARER);
        Truth.of(level.getServer()).know();
        Truth.of(level.getServer()).feels(-2);
        dragon.leave();
        voice(level, "struck");
    }

    public static void touch(ServerLevel level, BlockPos at, Player by) {
        BurnedTown town = BurnedTown.of(level.getServer());
        if (!(by instanceof ServerPlayer player) || town.shard() == Shard.TAKEN || !level.getBlockState(at).is(Things.BURNED_TOWN_SHARD.get())) {
            return;
        }
        town.seeShard();
        Shards.grab(level, at, player, town, Things.BURNED_TOWN_SHARD_IN_HAND.get());
        town.give();
        CallBells.hand(level.getServer());
    }

    static void forget() {
        if (dragon != null) {
            dragon.discard();
        }
        called = false;
        dragon = null;
        judged = false;
        hit = false;
        hidesUnder = -1;
        lonely = 0;
        scene = Scene.NONE;
        since = 0;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
