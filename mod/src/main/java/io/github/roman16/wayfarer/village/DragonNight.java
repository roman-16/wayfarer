package io.github.roman16.wayfarer.village;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.dragon.PassingDragon;
import io.github.roman16.wayfarer.dragon.Scorch;
import io.github.roman16.wayfarer.end.Ending;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Company;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class DragonNight {
    private static final int ALOFT = 40;
    private static final int BREATH_TICKS = 100;
    private static final int BURNS_TICKS = 640;
    private static final int COMES_FROM = 14500;
    private static final int COMES_UNTIL = 21000;
    private static final int DUSK = 12000;
    private static final int EATS_TICKS = 160;
    private static final int FALLS_TICKS = 260;
    private static final int FLARES_TICKS = 110;
    private static final int FLIES = 560;
    private static final int OVER = 760;
    private static final int ROARS = 3;
    private static final int ROARS_FIRE_TICKS = 10;
    private static final int ROAR_TICKS = 160;
    private static final int SEEN_BLOCKS = 176;
    private static final int SPAN = 40;
    private static final int SPEAKS = 1400;

    private static int since = -1;
    private static int burning = -1;

    private DragonNight() {}

    static boolean comes() {
        return since >= 0;
    }

    static boolean burns() {
        return burning >= 0;
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Village village = Village.of(server);
        ServerLevel level = server.overworld();
        if (village.standing().isEmpty() || since < 0 && Ending.of(server).over()) {
            return;
        }
        Frame frame = village.standing().get();
        if (since < 0) {
            long time = Rounds.time(level);
            List<ServerPlayer> near = level.getPlayers(player -> player.position().closerThan(Vec3.atCenterOf(frame.origin()), SEEN_BLOCKS));
            boolean wakes = time >= DUSK && near.stream().anyMatch(LivingEntity::isSleeping);
            if (village.overdue(level.getDayTime())) {
                far(server, village);
            } else if (village.doomed(level.getDayTime()) && (wakes || time >= COMES_FROM && time < COMES_UNTIL)) {
                begin(level, village, frame, near);
            }
            return;
        }
        night(level, village, frame);
    }

    private static void begin(ServerLevel level, Village village, Frame frame, List<ServerPlayer> near) {
        if (near.isEmpty() || !Land.loaded(level, frame.origin(), Plan.REACH)) {
            far(level.getServer(), village);
            return;
        }
        near.stream().filter(LivingEntity::isSleeping).forEach(player -> player.stopSleepInBed(true, true));
        since = 0;
    }

    private static void far(MinecraftServer server, Village village) {
        village.burns();
        Talks.narrate(server, "village.wayfarer.far");
    }

    private static void night(ServerLevel level, Village village, Frame frame) {
        if (!Land.loaded(level, frame.origin(), Plan.REACH)) {
            village.burns();
            forget();
            return;
        }
        Vec3 middle = Vec3.atCenterOf(frame.origin());
        if (since % ROAR_TICKS == 0 && since < ROARS * ROAR_TICKS) {
            level.playSound(null, middle.x, middle.y + ALOFT, middle.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 12, 0.6f);
            Talks.narrate(level.getPlayers(player -> player.position().closerThan(middle, SEEN_BLOCKS)), "village.wayfarer.roar." + (since / ROAR_TICKS + 1));
        }
        if (since == FLIES) {
            Townsfolk.rescue(level, frame);
            PassingDragon.raid(level, Vec3.atCenterOf(frame.at(0, 0, SPAN)), Vec3.atLowerCornerOf(frame.back().getNormal()), SPAN * 2, () -> lights(village));
        }
        if (since == OVER) {
            lights(village);
        }
        if (burning >= 0) {
            burn(level, village, frame);
        }
        since++;
        if (since > SPEAKS && burning < 0) {
            since = -1;
            after(level.getServer());
        }
    }

    private static void lights(Village village) {
        if (burning < 0 && !village.burned()) {
            burning = 0;
        }
    }

    private static void burn(ServerLevel level, Village village, Frame frame) {
        if (!village.burned()) {
            village.burns();
        }
        int front = SPAN - burning * SPAN * 2 / BREATH_TICKS;
        if (front >= -SPAN) {
            breathes(level, frame, front);
            Founders.glow(level, village, frame, front, true);
        }
        for (BlockPos fire : Plan.fires(frame, village.size())) {
            int since = burning - (SPAN - Founders.along(frame, fire)) * BREATH_TICKS / (SPAN * 2);
            if (since >= 0 && since % FLARES_TICKS == 0 && burning < BURNS_TICKS - FLARES_TICKS) {
                Scorch scorch = new Scorch(Things.SCORCH.get(), level);
                scorch.setPos(fire.getX() + 0.5, fire.getY(), fire.getZ() + 0.5);
                level.addFreshEntity(scorch);
            }
        }
        if (!village.charred() && Founders.burn(level, village, frame, Math.clamp((double) (burning - EATS_TICKS) / FALLS_TICKS, 0, 1))) {
            village.chars();
        }
        if (++burning >= BURNS_TICKS && village.charred()) {
            burning = -1;
            Founders.glow(level, village, frame, front, false);
        }
    }

    private static void breathes(ServerLevel level, Frame frame, int front) {
        for (int each = 0; each < 6; each++) {
            BlockPos at = frame.at(level.random.nextInt(SPAN) - SPAN / 2, 4 + level.random.nextInt(8), front + each);
            for (ServerPlayer player : level.players()) {
                level.sendParticles(player, ParticleTypes.FLAME, true, at.getX(), at.getY(), at.getZ(), 40, 4, 3, 2, 0.1);
                level.sendParticles(player, ParticleTypes.LAVA, true, at.getX(), at.getY(), at.getZ(), 2, 3, 2, 1, 0);
            }
        }
        if (burning % ROARS_FIRE_TICKS == 0) {
            level.playSound(null, frame.at(0, 6, front), SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 5, 0.7f);
            level.playSound(null, frame.at(0, 2, front), SoundEvents.FIRE_AMBIENT, SoundSource.HOSTILE, 4, 0.7f);
        }
    }

    private static void after(MinecraftServer server) {
        if (!Trip.of(server).said(Company.FIRST)) {
            return;
        }
        Talk talk = Talk.everywhere(Voice.WAYFARER, server).say(Voice.WAYFARER, "voice.wayfarer.everybody");
        Talks.start(talk.ask(new Answer("voice.wayfarer.ask.everybody", () -> talk.say(Voice.WAYFARER, "voice.wayfarer.good")), new Answer("voice.wayfarer.ask.heard", () -> talk.say(Voice.WAYFARER, "voice.wayfarer.loud"))));
    }

    static void forget() {
        since = -1;
        burning = -1;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
