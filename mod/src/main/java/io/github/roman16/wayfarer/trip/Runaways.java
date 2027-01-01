package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.burned.Townspeople;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.people.Rider;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Runaways {
    private static final double PACE = 1.25;
    private static final int APART = 2;
    private static final int BACK_BLOCKS = 64;
    private static final int GREETS_BLOCKS = 6;
    private static final int OUT_BLOCKS = 34;
    private static final int STUCK_CHECKS = 12;
    private static final List<Who> CHILDREN = List.of(Who.ELDEST, Who.MIDDLE_ONE, Who.YOUNGEST);

    private static final Map<UUID, Integer> stuck = new HashMap<>();
    private static UUID leader;

    private Runaways() {}

    static List<Person> all(ServerLevel level, BlockPos house) {
        return level.getEntitiesOfClass(Person.class, new AABB(house).inflate(BACK_BLOCKS), person -> person.isAlive() && CHILDREN.contains(person.who()));
    }

    private static Optional<Person> eldest(List<Person> children) {
        return children.stream().filter(child -> child.who() == Who.ELDEST).findFirst();
    }

    static void attend(ServerLevel level, Trip.Station station, List<Rider> guards) {
        Trip trip = Trip.of(level.getServer());
        List<Person> children = all(level, station.at());
        if (children.isEmpty() || trip.said("cellar.freed")) {
            return;
        }
        if (leader == null) {
            eldest(children).filter(eldest -> !Talks.about(eldest)).ifPresent(eldest -> {
                if (!trip.said("cellar.met") && level.getNearestPlayer(eldest, GREETS_BLOCKS) instanceof ServerPlayer player && !player.isSpectator() && Math.abs(player.getY() - eldest.getY()) < 2 && eldest.hasLineOfSight(player)) {
                    greet(eldest, player);
                }
            });
            return;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(leader);
        if (player == null || !player.isAlive() || player.level() != level || !player.blockPosition().closerThan(station.at(), BACK_BLOCKS)) {
            back(station, children);
            return;
        }
        if (Guards.alarmed()) {
            children.forEach(Runaways::hides);
            return;
        }
        boolean out = children.stream().allMatch(child -> child.getY() > station.at().getY() - 1 && !child.blockPosition().closerThan(station.at(), OUT_BLOCKS)) || guards.isEmpty() && children.stream().allMatch(child -> child.getY() > station.at().getY() - 1 && level.canSeeSky(child.blockPosition()));
        if (out) {
            away(level, trip, station, children, player);
            return;
        }
        for (int each = 0; each < children.size(); each++) {
            follow(children.get(each), player, each);
        }
    }

    private static void hides(Person child) {
        child.getNavigation().stop();
        child.posture(Person.Posture.SITTING);
    }

    private static void follow(Person child, ServerPlayer player, int place) {
        child.posture(Person.Posture.STANDING);
        child.setShiftKeyDown(player.isCrouching());
        double away = child.distanceTo(player);
        if (away < APART + place) {
            child.getNavigation().stop();
            stuck.remove(child.getUUID());
            return;
        }
        child.getNavigation().moveTo(player, PACE);
        int since = away > APART + place + 4 || Math.abs(child.getY() - player.getY()) > 1.5 ? stuck.merge(child.getUUID(), 1, Integer::sum) : 0;
        if (since > STUCK_CHECKS && player.onGround()) {
            stuck.remove(child.getUUID());
            Campfires.beside((ServerLevel) child.level(), player.blockPosition()).ifPresent(at -> child.teleportTo(at.x, at.y, at.z));
        }
    }

    private static void back(Trip.Station station, List<Person> children) {
        leader = null;
        Frame frame = Cellar.frame(station);
        for (int each = 0; each < children.size(); each++) {
            Person child = children.get(each);
            Vec3 at = Vec3.atBottomCenterOf(Cellar.cell(frame).relative(frame.right(), each * 2 - 3).relative(frame.front()));
            Talks.stop(child);
            child.teleportTo(at.x, at.y, at.z);
            hides(child);
        }
    }

    private static void away(ServerLevel level, Trip trip, Trip.Station station, List<Person> children, ServerPlayer player) {
        Person eldest = eldest(children).orElse(children.getFirst());
        if (Talks.about(eldest)) {
            return;
        }
        children.forEach(child -> child.getNavigation().stop());
        Vec3 way = eldest.position().subtract(Vec3.atCenterOf(station.at()));
        Talk talk = Talk.with(eldest).say(Voice.ELDEST, "eldest.wayfarer.way").say(Voice.ELDEST, "eldest.wayfarer.coat").then(() -> {
            trip.say("cellar.freed");
            ItemStack coat = new ItemStack(Things.RIDERS_COAT.get());
            if (!player.getInventory().add(coat)) {
                player.drop(coat, false);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1, 0.8f);
        }).say(Voice.YOUNGEST, "youngest.wayfarer.thanks").then(() -> children.forEach(child -> child.leave(way, true)));
        Talks.start(talk);
    }

    public static void greet(Person child, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Trip trip = Trip.of(player.server);
        if (trip.said("cellar.freed")) {
            Townspeople.greet(child, player);
            return;
        }
        Optional<Trip.Station> station = trip.station(Trip.Kind.CELLAR);
        if (Talks.about(child) || station.isEmpty()) {
            return;
        }
        List<Person> children = all(level, station.get().at());
        Person eldest = eldest(children).orElse(child);
        if (leader != null) {
            Talks.start(Talk.with(child).say(Voice.valueOf(child.who().name()), child.who().id() + ".wayfarer.behind"));
            return;
        }
        Talk talk = Talk.with(eldest);
        boolean first = !trip.said("cellar.met");
        trip.say("cellar.met");
        talk.say(Voice.ELDEST, first ? "eldest.wayfarer.one" : "eldest.wayfarer.again");
        if (first && trip.said(Company.FIRST)) {
            talk.say(Voice.WAYFARER, "voice.wayfarer.children");
        }
        Talks.start(ask(trip, talk, player));
    }

    private static Talk ask(Trip trip, Talk talk, ServerPlayer player) {
        List<Answer> answers = new ArrayList<>();
        answers.add(new Answer("eldest.wayfarer.ask.come", () -> {
            leader = player.getUUID();
            talk.say(Voice.ELDEST, "eldest.wayfarer.quiet").say(Voice.YOUNGEST, "youngest.wayfarer.quiet");
        }));
        if (!trip.said("cellar.why")) {
            answers.add(new Answer("eldest.wayfarer.ask.why", () -> {
                trip.say("cellar.why");
                ask(trip, talk.say(Voice.ELDEST, "eldest.wayfarer.town").say(Voice.MIDDLE_ONE, "middle_one.wayfarer.told").say(Voice.YOUNGEST, "youngest.wayfarer.roared"), player);
            }));
        }
        answers.add(new Answer("eldest.wayfarer.ask.wait", () -> talk.say(Voice.ELDEST, "eldest.wayfarer.here")));
        return talk.ask(answers.toArray(Answer[]::new));
    }

    @SubscribeEvent
    static void reads(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level().dimension() == Level.OVERWORLD) {
            Trip trip = Trip.of(player.server);
            trip.station(Trip.Kind.CELLAR).filter(Trip.Station::raised).filter(station -> Cellar.lectern(Cellar.frame(station)).equals(event.getPos()) && player.level().getBlockState(event.getPos()).getOptionalValue(LecternBlock.HAS_BOOK).orElse(false)).ifPresent(station -> trip.say("book.read"));
        }
    }

    @SubscribeEvent
    static void opens(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player && Cellar.paid(event.getItemStack())) {
            Trip.of(player.server).say("book.read");
        }
    }

    static void forget() {
        leader = null;
        stuck.clear();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
