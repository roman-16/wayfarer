package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Campfires;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Dark;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class LastFight {
    public static final String WOOD = "wood";
    private static final String LINE = "fight.wayfarer.";
    private static final int ABOVE = 40;
    private static final int BURNS_A_TICK = 64;
    private static final int CALLS_BLOCKS = 40;
    private static final int CALLS_TICKS = 200;
    private static final int COLOUR = 0x9A6BD0;
    private static final int COMES_BLOCKS = 72;
    private static final int DARK_TICKS = 24;
    private static final int FAR_BLOCKS = 144;
    private static final int HEARD_TICKS = 15;
    private static final int LONELY_TICKS = 600;
    private static final int RINGS_TICKS = 80;
    private static final int SPEAKS_TICKS = 120;
    private static Fight fight;

    private LastFight() {}

    private static final class Fight {
        private final Deque<BlockPos> burning = new ArrayDeque<>();
        private final long drawnOn;
        private final BlockPos fire;
        private final Map<UUID, Noise> noises = new HashMap<>();
        private final Map<UUID, Integer> rung = new HashMap<>();
        private final Set<String> said = new HashSet<>();
        private LastDragon dragon;
        private int lonely;
        private boolean rages;
        private int spoke = -SPEAKS_TICKS;
        private int spares = -1;
        private int ticks;
        private BlockPos wood;

        Fight(BlockPos fire, long drawnOn) {
            this.drawnOn = drawnOn;
            this.fire = fire;
        }
    }

    private record Noise(int at, double blocks) {}

    static void begins(ServerLevel level, BlockPos fire) {
        Woods.looks(level, fire);
        fight = new Fight(fire.immutable(), level.getDayTime() / Level.TICKS_PER_DAY);
    }

    public static boolean leads() {
        return fight != null && !fight.rages;
    }

    static boolean expects(ServerLevel level, BlockPos fire) {
        return leads() && fight.fire.equals(fire) && fight.drawnOn == level.getDayTime() / Level.TICKS_PER_DAY;
    }

    static boolean rages() {
        return fight != null && fight.rages;
    }

    static LastDragon dragon() {
        return fight == null ? null : fight.dragon;
    }

    static List<ServerPlayer> hunters(ServerLevel level) {
        return fight == null || fight.wood == null ? List.of() : level.getPlayers(player -> player.isAlive() && !player.isSpectator() && !player.isCreative() && away(player) < FAR_BLOCKS);
    }

    private static double away(ServerPlayer player) {
        return Math.hypot(player.getX() - fight.wood.getX(), player.getZ() - fight.wood.getZ());
    }

    static BlockPos wood() {
        return fight.wood;
    }

    static double loudness(ServerPlayer player) {
        Noise noise = fight == null ? null : fight.noises.get(player.getUUID());
        return noise == null || fight.ticks - noise.at() > HEARD_TICKS ? 0 : noise.blocks();
    }

    static void hears(ServerLevel level, Vec3 at, double blocks, ServerPlayer by) {
        if (!rages() || fight.dragon == null || fight.dragon.level() != level) {
            return;
        }
        if (by != null) {
            if (by.isCreative() || by.isSpectator()) {
                return;
            }
            if (blocks >= loudness(by)) {
                fight.noises.put(by.getUUID(), new Noise(fight.ticks, blocks));
            }
        }
        fight.dragon.hears(at, blocks);
    }

    public static boolean rings(ServerPlayer player) {
        if (!rages()) {
            return false;
        }
        if (fight.ticks - fight.rung.getOrDefault(player.getUUID(), -RINGS_TICKS) >= RINGS_TICKS) {
            fight.rung.put(player.getUUID(), fight.ticks);
            player.getCooldowns().addCooldown(Things.CALL_BELL.get(), RINGS_TICKS);
            player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 3, 1.4f);
            Noises.make(player, Noises.LOUD);
            says(player.server, "bell");
        }
        return true;
    }

    public static void roars(ServerPlayer player) {
        if (rages()) {
            Noises.make(player, Noises.LOUD);
            says(player.server, "mask");
        }
    }

    static void says(MinecraftServer server, String line) {
        if (fight == null || Talks.about(Voice.WAYFARER) || fight.said.contains(line) || fight.ticks - fight.spoke < SPEAKS_TICKS) {
            return;
        }
        fight.said.add(line);
        fight.spoke = fight.ticks;
        Talks.start(Talk.everywhere(Voice.WAYFARER, server).say(Voice.DRAGON, LINE + line));
    }

    static void burns(ServerLevel level, BlockPos middle) {
        List<BlockPos> wild = Wild.burns(level, middle, Balance.get().end().burnBlocks(), 3, 24);
        wild.stream().sorted((one, other) -> Double.compare(one.distSqr(middle), other.distSqr(middle))).forEach(fight.burning::add);
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        if (fight == null) {
            return;
        }
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        fight.ticks++;
        if (fight.spares >= 0) {
            spared(level);
            return;
        }
        if (fight.dragon == null) {
            Woods.found(fight.fire).ifPresent(wood -> flies(level, wood));
            return;
        }
        if (fight.dragon.isRemoved()) {
            forget();
            return;
        }
        smoulders(level);
        if (!fight.rages) {
            calls(level);
            return;
        }
        boolean lonely = hunters(level).isEmpty() && level.getPlayers(player -> player.isAlive() && !player.isSpectator() && away(player) < FAR_BLOCKS).isEmpty();
        fight.lonely = lonely ? fight.lonely + 1 : 0;
        if (fight.lonely > LONELY_TICKS) {
            fight.dragon.leaves();
            forget();
        }
    }

    private static void flies(ServerLevel level, BlockPos wood) {
        fight.wood = wood;
        LastDragon dragon = new LastDragon(Things.LAST_DRAGON.get(), level);
        dragon.comes(wood.above(ABOVE), LastEvening.team(level.getServer()).size());
        level.addFreshEntity(dragon);
        fight.dragon = dragon;
        LastEvening.team(level.getServer()).forEach(player -> Compasses.point(player, WOOD, COLOUR, wood));
    }

    private static void calls(ServerLevel level) {
        for (ServerPlayer player : LastEvening.team(level.getServer())) {
            if (player.level() != level) {
                continue;
            }
            if (away(player) < COMES_BLOCKS) {
                fight.rages = true;
                says(level.getServer(), "there");
                return;
            }
            if (fight.ticks % CALLS_TICKS == 0) {
                Vec3 way = Vec3.atCenterOf(fight.wood).subtract(player.position()).multiply(1, 0, 1).normalize().scale(CALLS_BLOCKS);
                level.playSound(null, player.getX() + way.x, player.getY() + CALLS_BLOCKS / 2.0, player.getZ() + way.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 6, 0.8f);
            }
        }
    }

    private static void smoulders(ServerLevel level) {
        for (int each = 0; each < BURNS_A_TICK && !fight.burning.isEmpty(); each++) {
            BlockPos at = fight.burning.poll();
            if (!Wild.leaf(level.getBlockState(at)) && !level.getBlockState(at).canBeReplaced()) {
                continue;
            }
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16);
            if (level.random.nextInt(6) == 0) {
                level.sendParticles(ParticleTypes.FLAME, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 4, 0.4, 0.4, 0.4, 0.02);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 2, 0.4, 0.4, 0.4, 0.02);
            }
            if (fight.burning.size() % 96 == 0) {
                level.playSound(null, at, SoundEvents.FIRE_AMBIENT, SoundSource.HOSTILE, 3, 0.8f);
            }
        }
    }

    static void down(ServerLevel level) {
        MinecraftServer server = level.getServer();
        Talks.stop(Voice.WAYFARER);
        Talk talk = Talk.everywhere(Voice.WAYFARER, server).say(Voice.DRAGON, LINE + "enough").say(Voice.DRAGON, LINE + "morning");
        Runnable blow = () -> talk.choose(new Answer(LINE + "ask.strike", LastFight::kills), new Answer(LINE + "ask.spare", () -> {
            talk.say(Voice.DRAGON, LINE + "spared");
            talk.then(LastFight::spares);
        }));
        Talks.start(talk.ask(new Answer(LINE + "ask.not_yet", () -> {
            talk.say(Voice.DRAGON, LINE + "not_yet");
            blow.run();
        }), new Answer(LINE + "ask.beautiful", () -> {
            talk.say(Voice.DRAGON, LINE + "beautiful");
            blow.run();
        })));
    }

    private static void kills() {
        fight.dragon.dies();
    }

    static void killed(ServerLevel level) {
        BlockPos fire = fight.fire;
        fight = null;
        Epilogue.begins(level, Ending.Fate.KILLED, fire);
    }

    private static void spares() {
        fight.spares = 0;
        fight.dragon.getServer().getPlayerList().getPlayers().forEach(player -> PacketDistributor.sendToPlayer(player, new Dark(DARK_TICKS, false)));
    }

    private static void spared(ServerLevel level) {
        if (++fight.spares < DARK_TICKS) {
            return;
        }
        BlockPos fire = fight.fire;
        forget();
        level.getChunkAt(fire);
        for (ServerPlayer player : LastEvening.team(level.getServer())) {
            Vec3 at = Campfires.beside(level, fire).orElse(player.position());
            player.stopRiding();
            player.teleportTo(level, at.x, at.y, at.z, player.getYRot(), 0);
            player.resetFallDistance();
            player.clearFire();
            player.setHealth(player.getMaxHealth());
        }
        if (!LastEvening.night(level)) {
            level.setDayTime(level.getDayTime() / Level.TICKS_PER_DAY * Level.TICKS_PER_DAY + Balance.get().end().lateTicks());
        }
        LastEvening.begins(level, fire, Farewell.Comes.SPARED);
    }

    static void forget() {
        if (fight != null && fight.dragon != null && !fight.dragon.isRemoved() && !fight.dragon.gone()) {
            fight.dragon.discard();
        }
        fight = null;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
        Woods.forget();
    }
}
