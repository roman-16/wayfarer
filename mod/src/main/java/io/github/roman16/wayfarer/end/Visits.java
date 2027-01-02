package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.dragon.Bones;
import io.github.roman16.wayfarer.dragon.FlownDragon;
import io.github.roman16.wayfarer.dragon.NearDragon;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Visits {
    private static final String LINE = "visit.wayfarer.";
    private static final String SILENCE = "end.silence";
    private static final String TOLD_BONES = "dragon.asked.bones";
    private static final int AWAY_BLOCKS = 48;
    private static final int EVENINGS = 6;
    private static final int LANDS_BLOCKS = 12;
    private static final int LINGERS_TICKS = 6000;
    private static final int NEAR_BLOCKS = 16;
    private static final Set<UUID> off = new HashSet<>();
    private static BlockPos fire;
    private static UUID pilot;
    private static NearDragon guest;
    private static boolean greeted;
    private static int lingers;
    private static FlownDragon ridden;

    private Visits() {}

    public static void sits(ServerPlayer player, BlockPos at) {
        MinecraftServer server = player.server;
        Trip trip = Trip.of(server);
        switch (Ending.of(server).fate()) {
            case KILLED -> {
                if (!trip.said(SILENCE) && !Ending.of(server).unread(player.getUUID())) {
                    trip.say(SILENCE);
                    Talks.narrate(List.of(player), "end.wayfarer.after");
                }
            }
            case EYES -> {
                if (guest == null && ridden == null && LastEvening.night(player.serverLevel()) && !Talks.hears(player) && !Talks.about(Voice.WAYFARER) && !Talks.byAFire() && !trip.quiet(at, player.serverLevel().getGameTime())) {
                    asks(player.serverLevel(), at);
                }
            }
            default -> {}
        }
    }

    private static void asks(ServerLevel level, BlockPos at) {
        Talk talk = Talk.by(level, at).say(Voice.DRAGON, LINE + "fire");
        Talks.start(talk.ask(new Answer(LINE + "ask.come", () -> talk.say(Voice.DRAGON, LINE + "comes").then(() -> comes(level, at))), new Answer(LINE + "ask.tonight", () -> talk.say(Voice.DRAGON, LINE + "tonight").then(() -> rests(level, at)))));
    }

    private static void rests(ServerLevel level, BlockPos at) {
        Trip.of(level.getServer()).quiet(at, level.getGameTime(), Level.TICKS_PER_DAY / 2);
    }

    static void comes(ServerLevel level, BlockPos at) {
        LastEvening.Perch perch = LastEvening.perch(level, at, LastEvening.team(level.getServer()));
        Vec3 beside = Vec3.atBottomCenterOf(at).add(Vec3.atLowerCornerOf(perch.side().getNormal()).scale(6)).with(Direction.Axis.Y, perch.at().y);
        fire = at.immutable();
        greeted = false;
        lingers = 0;
        guest = NearDragon.visits(level, beside, perch.side().getCounterClockWise(), NearDragon.Rest.CURLS, () -> {});
        rests(level, at);
    }

    private static void talks(ServerLevel level) {
        int which = (int) (level.getDayTime() / Level.TICKS_PER_DAY % EVENINGS);
        Talk talk = Talk.by(level, fire).say(Voice.DRAGON, LINE + "day." + which);
        Talks.start(talk.ask(Stream.concat(Stream.of(told(level, talk, which, "one"), told(level, talk, which, "two")), more(level, talk)).toArray(Answer[]::new)));
    }

    private static Stream<Answer> more(ServerLevel level, Talk talk) {
        Trip trip = Trip.of(level.getServer());
        Answer bones = new Answer("dragon.wayfarer.ask.bones", () -> {
            trip.say(TOLD_BONES);
            talk.say(Voice.DRAGON, "dragon.wayfarer.bones").say(Voice.DRAGON, "dragon.wayfarer.bones.more");
        });
        Answer fly = new Answer(LINE + "ask.fly", () -> flies(level, talk));
        return trip.said(Bones.SEEN) && !trip.said(TOLD_BONES) ? Stream.of(bones, fly) : Stream.of(fly);
    }

    private static void nudged(ServerLevel level) {
        Talk talk = Talk.at(level, guest.blockPosition(), NEAR_BLOCKS).say(Voice.DRAGON, LINE + "again");
        Talks.start(talk.ask(Stream.concat(more(level, talk), Stream.of(new Answer(LINE + "ask.stay", () -> talk.say(Voice.DRAGON, LINE + "stays")))).toArray(Answer[]::new)));
    }

    private static Answer told(ServerLevel level, Talk talk, int which, String how) {
        return new Answer(LINE + "ask.day." + which + "." + how, () -> {
            talk.say(Voice.DRAGON, LINE + "day." + which + "." + how);
            talk.ask(new Answer(LINE + "ask.fly", () -> flies(level, talk)), new Answer(LINE + "ask.stay", () -> talk.say(Voice.DRAGON, LINE + "stays")));
        });
    }

    private static void flies(ServerLevel level, Talk talk) {
        talk.say(Voice.DRAGON, LINE + "climb").then(() -> mounts(level));
    }

    static void mounts(ServerLevel level) {
        if (guest == null) {
            return;
        }
        List<ServerPlayer> riders = level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.position().closerThan(guest.position(), NEAR_BLOCKS));
        if (riders.isEmpty()) {
            return;
        }
        ridden = new FlownDragon(Things.FLOWN_DRAGON.get(), level);
        ridden.seat(FlownDragon.Seat.BACK);
        ridden.moveTo(guest.getX(), guest.getY() + 2, guest.getZ(), guest.getYRot(), -20);
        level.addFreshEntity(ridden);
        guest.discard();
        guest = null;
        riders.forEach(player -> {
            player.stopRiding();
            player.ejectPassengers();
            player.startRiding(ridden, true);
        });
        Talks.start(Talk.everywhere(Voice.WAYFARER, level.getServer()).say(Voice.DRAGON, LINE + "aloft"));
    }

    private static void lands(ServerPlayer player, FlownDragon dragon) {
        ServerLevel level = player.serverLevel();
        BlockPos ground = Land.ground(level, dragon.getBlockX(), dragon.getBlockZ());
        player.stopRiding();
        player.teleportTo(level, ground.getX() + 0.5, ground.getY() + 1, ground.getZ() + 0.5, player.getYRot(), player.getXRot());
        player.resetFallDistance();
    }

    @SubscribeEvent
    static void touches(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || guest == null || event.getTarget() != guest || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (greeted && !Talks.about(Voice.WAYFARER) && !Talks.hears(player)) {
            nudged(player.serverLevel());
        }
    }

    @SubscribeEvent
    static void dismounts(EntityMountEvent event) {
        if (!event.isDismounting() || !(event.getEntityBeingMounted() instanceof FlownDragon dragon) || dragon != ridden || !(event.getEntityMounting() instanceof ServerPlayer player) || !player.isShiftKeyDown()) {
            return;
        }
        if (off.contains(player.getUUID())) {
            return;
        }
        event.setCanceled(true);
        if (dragon.above() > LANDS_BLOCKS) {
            player.displayClientMessage(Component.translatable(LINE + "lower"), true);
        } else {
            off.add(player.getUUID());
        }
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (ridden != null) {
            rides(level);
        }
        if (guest == null) {
            return;
        }
        guest.awake(level);
        if (guest.isRemoved()) {
            guest = null;
            return;
        }
        boolean alone = level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.position().closerThan(Vec3.atCenterOf(fire), AWAY_BLOCKS)).isEmpty();
        if (guest.act() == NearDragon.Act.RESTS && !greeted && !Talks.about(Voice.WAYFARER)) {
            greeted = true;
            talks(level);
        } else if (alone || ++lingers > LINGERS_TICKS || greeted && !LastEvening.night(level)) {
            guest.leave();
            guest = null;
        }
    }

    private static void rides(ServerLevel level) {
        level.getPlayers(player -> off.contains(player.getUUID()) && player.getVehicle() == ridden).forEach(player -> lands(player, ridden));
        off.clear();
        ridden.getPassengers().forEach(Entity::resetFallDistance);
        if (ridden.getControllingPassenger() instanceof ServerPlayer steers) {
            if (!steers.getUUID().equals(pilot)) {
                steers.displayClientMessage(Component.translatable(LINE + (pilot == null ? "how" : "steers")), true);
                pilot = steers.getUUID();
            }
        } else {
            NearDragon leaves = NearDragon.departs(level, ridden.position(), ridden.getYRot());
            leaves.roar(0.9f);
            ridden.discard();
            ridden = null;
            pilot = null;
        }
    }

    static Optional<FlownDragon> ridden() {
        return Optional.ofNullable(ridden);
    }

    static Optional<NearDragon> guest() {
        return Optional.ofNullable(guest);
    }

    static void forget() {
        fire = null;
        guest = null;
        lingers = 0;
        off.clear();
        pilot = null;
        ridden = null;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
