package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.dragon.NearDragon;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.end.Farewell.Comes;
import io.github.roman16.wayfarer.gift.Flight;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Beams;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class LastEvening {
    private static final float DARK = 0.5f;
    private static final int AWAY_BLOCKS = 64;
    private static final int COMES_TICKS = 120;
    private static final int LOOKS_TICKS = 40;
    private static final int ASIDE_BLOCKS = 2;
    private static final int PERCH_BLOCKS = 7;
    private static final int RESTS_TICKS = 1200;
    private static Scene scene;

    private LastEvening() {}

    private static final class Scene {
        private final Comes comes;
        private final BlockPos fire;
        private NearDragon dragon;
        private boolean talks;
        private int ticks;

        Scene(BlockPos fire, Comes comes) {
            this.comes = comes;
            this.fire = fire;
        }
    }

    public static boolean night(ServerLevel level) {
        return Beams.strength(level, level.getDayTime(), true) > DARK;
    }

    static List<ServerPlayer> team(MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream().filter(player -> player.isAlive() && !player.isSpectator()).toList();
    }

    private static List<ServerPlayer> missing(MinecraftServer server, BlockPos fire) {
        double reach = Balance.get().talk().fireBlocks();
        return team(server).stream().filter(player -> player.level() != server.overworld() || !player.position().closerThan(Vec3.atCenterOf(fire), reach)).toList();
    }

    public static boolean runs() {
        return scene != null || GivenBack.runs() || Epilogue.runs();
    }

    public static boolean busy() {
        return runs() || LastFight.leads() || LastFight.rages();
    }

    public static boolean sits(ServerPlayer player, BlockPos fire) {
        MinecraftServer server = player.server;
        Ending ending = Ending.of(server);
        if (runs() || LastFight.rages() || LastFight.expects(player.serverLevel(), fire)) {
            return true;
        }
        boolean waits = ending.fate() == Ending.Fate.OPEN && Regions.done(server) == Regions.all(server).size() && Truth.of(server).known() && night(player.serverLevel());
        if (!waits || Flight.waits(player) && !Trip.of(server).said(Flight.REFUSED) || Trip.of(server).quiet(fire, player.serverLevel().getGameTime())) {
            return false;
        }
        return Talks.hears(player) || Talk.fights(player) || gathers(player, fire, LastFight.leads() ? Comes.CALLED : Comes.FIRST);
    }

    public static boolean calls(ServerPlayer player, BlockPos fire) {
        return gathers(player, fire, Comes.CALLED);
    }

    private static boolean gathers(ServerPlayer player, BlockPos fire, Comes comes) {
        List<ServerPlayer> missing = missing(player.server, fire);
        if (missing.isEmpty()) {
            LastFight.forget();
            begins(player.server.overworld(), fire, comes);
        } else {
            player.displayClientMessage(Component.translatable("end.wayfarer.waits", ComponentUtils.formatList(missing, ServerPlayer::getDisplayName)), true);
        }
        return true;
    }

    static void begins(ServerLevel level, BlockPos fire, Comes comes) {
        scene = new Scene(fire.immutable(), comes);
        Woods.looks(level, fire);
        if (!Ending.of(level.getServer()).risen()) {
            Ending.of(level.getServer()).rise();
            Beams.show(level.getServer());
            level.playSound(null, fire, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2, 0.6f);
            Talks.narrate(level.getServer(), "end.wayfarer.rises");
        } else {
            scene.ticks = COMES_TICKS - LOOKS_TICKS;
        }
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        if (scene == null) {
            return;
        }
        ServerLevel level = event.getServer().overworld();
        Scene now = scene;
        now.ticks++;
        if (team(event.getServer()).stream().noneMatch(player -> player.level() == level && player.position().closerThan(Vec3.atCenterOf(now.fire), AWAY_BLOCKS))) {
            Talks.stop(Voice.WAYFARER);
            leaves(() -> {});
            return;
        }
        if (now.ticks == COMES_TICKS) {
            Perch perch = perch(level, now.fire, team(event.getServer()));
            now.dragon = NearDragon.visits(level, perch.at(), perch.side(), NearDragon.Rest.LIES, () -> {});
            now.dragon.roar(0.6f);
        }
        if (now.dragon == null) {
            return;
        }
        now.dragon.awake(level);
        if (now.dragon.isRemoved()) {
            scene = null;
        } else if (!now.talks && now.ticks > COMES_TICKS + NearDragon.LANDS_TICKS + LOOKS_TICKS && !Talks.about(Voice.WAYFARER)) {
            now.talks = true;
            Farewell.begins(level, now.fire, now.comes);
        }
    }

    record Perch(Vec3 at, Direction side) {}

    static Perch perch(ServerLevel level, BlockPos fire, List<ServerPlayer> sitting) {
        Vec3 middle = sitting.stream().map(ServerPlayer::position).reduce(Vec3::add).map(sum -> sum.scale(1.0 / sitting.size())).orElse(Vec3.atCenterOf(fire));
        return Direction.Plane.HORIZONTAL.stream().flatMap(side -> IntStream.of(-ASIDE_BLOCKS, ASIDE_BLOCKS).mapToObj(aside -> {
            BlockPos column = fire.relative(side, PERCH_BLOCKS).relative(side.getClockWise(), aside);
            return new Perch(Vec3.atBottomCenterOf(Land.ground(level, column.getX(), column.getZ()).above()), side);
        })).min(Comparator.comparingDouble(perch -> rough(level, fire, perch) - perch.at().distanceTo(middle))).orElseThrow();
    }

    private static double rough(ServerLevel level, BlockPos fire, Perch perch) {
        BlockPos at = BlockPos.containing(perch.at());
        double rough = Math.abs(at.getY() - fire.getY()) * 2.0;
        for (int along = -5; along <= 4; along++) {
            for (int aside = -2; aside <= 2; aside += 2) {
                BlockPos below = at.relative(perch.side(), along).relative(perch.side().getClockWise(), aside);
                int ground = Land.ground(level, below.getX(), below.getZ()).getY() + 1;
                rough += Math.abs(ground - at.getY()) * 0.6 + (level.getBlockState(below.atY(Math.max(ground, at.getY()) + 1)).getCollisionShape(level, below).isEmpty() ? 0 : 1);
            }
        }
        return rough;
    }

    static void leaves(Runnable then) {
        if (scene != null) {
            Optional.ofNullable(scene.dragon).ifPresent(NearDragon::leave);
            MinecraftServer server = scene.dragon == null ? null : scene.dragon.getServer();
            if (server != null) {
                Trip.of(server).quiet(scene.fire, server.overworld().getGameTime(), RESTS_TICKS);
            }
        }
        scene = null;
        then.run();
    }

    static Optional<NearDragon> dragon() {
        return Optional.ofNullable(scene).map(now -> now.dragon);
    }

    static void vanishes() {
        dragon().ifPresent(NearDragon::discard);
        scene = null;
    }

    static void forget() {
        scene = null;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
