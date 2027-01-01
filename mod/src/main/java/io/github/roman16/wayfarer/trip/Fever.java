package io.github.roman16.wayfarer.trip;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.people.Rounds.Rest;
import io.github.roman16.wayfarer.people.Rounds.Spot;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Compasses.Bearing;
import io.github.roman16.wayfarer.trip.Cottages.Cottage;
import io.github.roman16.wayfarer.trip.Patient.Stage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Fever {
    static final String HEALER = "healer";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String LINE = "fever.wayfarer.";
    private static final String SAID = "fever.";
    private static final double FAST = 0.23;
    private static final double MOVES = 0.02;
    private static final double QUICK = 0.5;
    private static final int ARRIVES_BLOCKS = 9;
    private static final int ASTRAY_BLOCKS = 72;
    private static final int COLOUR = 0x9CCFB0;
    private static final int HEARD_BLOCKS = 12;
    private static final int HOME_BLOCKS = 64;
    private static final int LATER_DAYS = 3;
    private static final int LONGEST_BREATH = 64;
    private static final int NEAR_BLOCKS = 128;
    private static final int SEEN_BLOCKS = 96;
    private static final int SHORTEST_BREATH = 16;
    private static final int START_TICKS = 200;
    private static final int TICKS_A_SECOND = 20;

    private static final List<BlockPos> tried = new ArrayList<>();
    private static int breath;
    private static double closest = Double.MAX_VALUE;
    private static CompletableFuture<List<Trip.Station>> looks;
    private static int mounted;

    private Fever() {}

    private static Optional<Trip.Station> stands(Trip trip, Trip.Kind kind) {
        return trip.station(kind).filter(Trip.Station::raised);
    }

    static Optional<ServerPlayer> carrier(MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream().filter(player -> ill(player).isPresent()).findFirst();
    }

    static Optional<Person> ill(Player player) {
        return player.getPassengers().stream().filter(Person.class::isInstance).map(Person.class::cast).filter(person -> person.who() == Who.SICK_CHILD).findFirst();
    }

    private static List<Person> all(ServerLevel level, BlockPos around, Who who) {
        return level.getEntitiesOfClass(Person.class, new AABB(around).inflate(HOME_BLOCKS), person -> person.isAlive() && person.who() == who && !(person.getVehicle() instanceof Player));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        Optional<Trip.Station> home = stands(trip, Trip.Kind.FEVER);
        if (home.isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        Patient patient = Patient.of(server);
        Optional<ServerPlayer> carrier = carrier(server);
        carrier.ifPresent(player -> carries(level, trip, patient, player));
        if (server.getTickCount() % Rounds.CHECK_TICKS != 0) {
            return;
        }
        looksForHealer(level, trip, home.get());
        if (patient.stage() == Stage.CARRIED && carrier.isEmpty()) {
            patient.become(Stage.LIES, level.getDayTime());
        }
        athome(level, patient, home.get());
        if (patient.stage() == Stage.LIES) {
            lies(level, patient);
        }
        stands(trip, Trip.Kind.HEALER).ifPresent(healers -> athealers(level, patient, healers));
    }

    private static void looksForHealer(ServerLevel level, Trip trip, Trip.Station home) {
        if (trip.station(Trip.Kind.HEALER).isPresent()) {
            return;
        }
        if (looks == null) {
            looks = Way.lonely(level, home.at(), Balance.get().fever().healerBlocks(), List.copyOf(tried));
        } else if (looks.isDone()) {
            List<Trip.Station> found = looks.exceptionally(failed -> {
                LOGGER.error("the search for the healer's place failed: {}", failed.toString());
                return List.of();
            }).join();
            looks = null;
            found.stream().findFirst().ifPresent(station -> {
                trip.station(Trip.Kind.HEALER, station);
                tried.add(station.at());
                carrier(level.getServer()).ifPresent(player -> points(player, station.at()));
                LOGGER.info("the healer lives at {}", station.at().toShortString());
            });
        }
    }

    private static boolean near(ServerLevel level, BlockPos at) {
        return level.isPositionEntityTicking(at) && level.areEntitiesLoaded(ChunkPos.asLong(at)) && level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), SEEN_BLOCKS, false) != null;
    }

    private static boolean unseen(ServerLevel level, BlockPos at) {
        return level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), HOME_BLOCKS / 2.0, false) == null;
    }

    private static void stays(ServerLevel level, BlockPos around, Who who, Spot spot) {
        Rounds.walk(level, Rounds.only(level, all(level, around, who), spot, who), spot, from -> spot.at(), 1);
    }

    private static void athome(ServerLevel level, Patient patient, Trip.Station home) {
        if (!near(level, home.at())) {
            return;
        }
        Cottage cottage = Sickroom.home(home);
        long now = level.getDayTime();
        boolean gone = patient.stage() == Stage.REFUSED && patient.days(now) > 0 || patient.stage() == Stage.HEALED && patient.days(now) > 0;
        if (gone) {
            for (Who who : List.of(Who.MOTHER, Who.SICK_CHILD)) {
                all(level, home.at(), who).stream().filter(person -> unseen(level, person.blockPosition())).forEach(Rounds::gone);
            }
            Trip trip = Trip.of(level.getServer());
            if (patient.stage() == Stage.REFUSED && !trip.said(SAID + "empty")) {
                List<ServerPlayer> inside = level.getPlayers(player -> player.blockPosition().closerThan(cottage.frame().at(0, 1, 0), 4) && !player.isSpectator());
                if (!inside.isEmpty()) {
                    trip.say(SAID + "empty");
                    Talks.narrate(inside, LINE + "empty");
                }
            }
            return;
        }
        boolean here = patient.stage() == Stage.HOME || patient.stage() == Stage.REFUSED;
        stays(level, home.at(), Who.MOTHER, here ? Spot.around(Sickroom.beside(cottage), Sickroom.pillow(cottage), Rest.STANDS) : Spot.standing(cottage.step(), cottage.frame().front()));
        if (here) {
            Spot bed = Rounds.inBed(level, Sickroom.pillow(cottage)).orElse(Spot.standing(Sickroom.beside(cottage), cottage.frame().front()));
            stays(level, home.at(), Who.SICK_CHILD, bed);
        }
    }

    private static void athealers(ServerLevel level, Patient patient, Trip.Station healers) {
        if (!near(level, healers.at())) {
            return;
        }
        Cottage cottage = Sickroom.healers(healers);
        long now = level.getDayTime();
        long time = Rounds.time(level);
        boolean day = time < 12500 || time > 23000;
        stays(level, healers.at(), Who.HEALER, patient.stage() == Stage.HEALED && patient.days(now) == 0 ? Spot.around(Sickroom.beside(cottage), Sickroom.pillow(cottage), Rest.STANDS) : day ? Spot.standing(cottage.frame().at(3, 1, cottage.deep() + 3), cottage.frame().front()) : Spot.standing(cottage.frame().at(2, 1, 0), cottage.frame().front()));
        boolean mothers = patient.stage() == Stage.REFUSED && patient.days(now) >= LATER_DAYS;
        if (patient.stage() == Stage.HEALED || mothers) {
            boolean up = (mothers || patient.days(now) > 0) && day;
            Spot bed = Rounds.inBed(level, Sickroom.pillow(cottage)).orElse(Spot.standing(Sickroom.beside(cottage), cottage.frame().front()));
            stays(level, healers.at(), Who.SICK_CHILD, up ? Spot.standing(cottage.frame().at(-3, 1, cottage.deep() + 3), cottage.frame().front()) : bed);
            if (mothers || patient.days(now) > 0) {
                stays(level, healers.at(), Who.MOTHER, Spot.around(up ? cottage.frame().at(-1, 1, cottage.deep() + 2) : Sickroom.beside(cottage), up ? cottage.frame().at(-3, 1, cottage.deep() + 3) : Sickroom.pillow(cottage), Rest.STANDS));
            }
        }
    }

    private static void lies(ServerLevel level, Patient patient) {
        patient.warm(-(calm(level, patient.at()) ? Balance.get().fever().calms() : Balance.get().fever().rests()) * Rounds.CHECK_TICKS / TICKS_A_SECOND);
        if (near(level, patient.at())) {
            Spot spot = new Spot(Vec3.atBottomCenterOf(patient.at()), 0, Rest.SITS);
            Rounds.settle(level, Rounds.only(level, all(level, patient.at(), Who.SICK_CHILD), spot, Who.SICK_CHILD), spot, true);
        }
    }

    static boolean calm(ServerLevel level, BlockPos at) {
        int reach = Balance.get().fever().calmBlocks();
        return BlockPos.findClosestMatch(at, reach, 2, near -> level.getFluidState(near).is(FluidTags.WATER) || CampfireBlock.isLitCampfire(level.getBlockState(near))).isPresent();
    }

    private static void carries(ServerLevel level, Trip trip, Patient patient, ServerPlayer player) {
        if (!player.isAlive() || player.level() != level || player.isSpectator()) {
            puts(player, player.blockPosition());
            return;
        }
        ill(player).ifPresent(player::positionRider);
        mounted++;
        if (mounted % TICKS_A_SECOND == 0) {
            player.connection.send(new ClientboundSetPassengersPacket(player));
            patient.at(player.blockPosition());
        }
        Balance.Fever balance = Balance.get().fever();
        double fast = player.getKnownMovement().horizontalDistance();
        if (mounted % Rounds.CHECK_TICKS == 0) {
            boolean calm = calm(level, player.blockPosition()) && fast < FAST;
            double warms = calm ? -balance.calms() : fast > FAST ? balance.runs() : fast > MOVES ? balance.walks() : -balance.rests();
            patient.warm(warms * Rounds.CHECK_TICKS / TICKS_A_SECOND);
            if (patient.hot() >= 1) {
                gives(level, patient, player);
                return;
            }
            whispers(level, trip, patient, player, calm);
        }
        if (--breath <= 0) {
            breath = (int) Mth.lerp(patient.hot(), LONGEST_BREATH, SHORTEST_BREATH);
            boolean quick = patient.hot() > QUICK;
            player.playNotifySound(quick ? SoundEvents.PLAYER_BREATH : SoundEvents.FOX_SLEEP, SoundSource.NEUTRAL, quick ? 0.25f : 0.5f, 1.5f + (float) patient.hot() * 0.4f);
        }
    }

    private static void gives(ServerLevel level, Patient patient, ServerPlayer player) {
        patient.drop();
        puts(player, player.blockPosition());
        Talks.narrate(List.of(player), LINE + "stop");
        if (!Talks.about(Voice.WAYFARER)) {
            Talks.start(Talk.everywhere(Voice.WAYFARER, player.server).say(Voice.DRAGON, LINE + "down"));
        }
    }

    private static boolean once(Trip trip, String line) {
        if (trip.said(SAID + line)) {
            return false;
        }
        trip.say(SAID + line);
        return true;
    }

    private static void whispers(ServerLevel level, Trip trip, Patient patient, ServerPlayer player, boolean calm) {
        Optional<Person> child = ill(player);
        Optional<Trip.Station> healers = trip.station(Trip.Kind.HEALER);
        if (child.isEmpty() || Talks.hears(player) || Talks.about(Voice.WAYFARER)) {
            return;
        }
        double left = healers.map(station -> Math.hypot(station.at().getX() - player.getX(), station.at().getZ() - player.getZ())).orElse(Double.MAX_VALUE);
        closest = Math.min(closest, left);
        Talk talk = Talk.everywhere(Voice.WAYFARER, player.server);
        if (mounted > START_TICKS && once(trip, "begins")) {
            Talks.start(talk.say(Voice.DRAGON, LINE + "begins").say(Voice.DRAGON, LINE + "begins.slow"));
        } else if (patient.hot() > QUICK && once(trip, "slower")) {
            Talks.start(talk.say(Voice.DRAGON, LINE + "slower"));
        } else if (patient.hot() < QUICK / 2 && trip.said(SAID + "slower") && once(trip, "who")) {
            who(talk);
        } else if (calm && trip.said(SAID + "begins") && patient.hot() > 0 && once(trip, "water")) {
            Talks.start(talk.say(Voice.DRAGON, LINE + "water"));
        } else if (left < NEAR_BLOCKS && once(trip, "tea")) {
            Talks.start(talk.say(Voice.SICK_CHILD, LINE + "tea"));
        } else if (left < Balance.get().fever().healerBlocks() / 2.0 && trip.said(SAID + "who") && once(trip, "far")) {
            Talks.start(talk.say(Voice.SICK_CHILD, LINE + "far").say(Voice.DRAGON, LINE + "far.answer"));
        } else if (Beams.strength(level) > 0.5f && trip.said(SAID + "who") && once(trip, "night")) {
            Talks.start(talk.say(Voice.SICK_CHILD, LINE + "night").say(Voice.DRAGON, LINE + "night.horse").say(Voice.SICK_CHILD, LINE + "night.asleep"));
        } else if (left > closest + ASTRAY_BLOCKS && healers.isPresent()) {
            closest = left;
            points(player, healers.get().at());
            Talks.start(talk.say(Voice.SICK_CHILD, LINE + "astray." + level.random.nextInt(3)));
        }
    }

    private static void who(Talk talk) {
        Talks.start(talk.say(Voice.SICK_CHILD, LINE + "who").ask(
                new Answer(LINE + "ask.friend", () -> talk.say(Voice.DRAGON, LINE + "friend").say(Voice.SICK_CHILD, LINE + "deep").say(Voice.DRAGON, LINE + "big")),
                new Answer(LINE + "ask.hear", () -> talk.say(Voice.DRAGON, LINE + "hear").say(Voice.SICK_CHILD, LINE + "deep").say(Voice.DRAGON, LINE + "big")),
                new Answer(LINE + "ask.nobody", () -> talk.say(Voice.SICK_CHILD, LINE + "nobody").say(Voice.DRAGON, LINE + "clever"))));
    }

    private static void points(ServerPlayer player, BlockPos to) {
        Bearing bearing = new Bearing(HEALER, COLOUR, Compasses.yaw(player.position(), Vec3.atCenterOf(to)));
        ItemStack compass = player.getInventory().items.stream().filter(stack -> stack.is(Items.COMPASS)).findFirst().orElseGet(() -> {
            ItemStack given = new ItemStack(Items.COMPASS);
            if (!player.getInventory().add(given)) {
                player.drop(given, false);
            }
            return player.getInventory().items.stream().filter(stack -> stack.is(Items.COMPASS)).findFirst().orElse(given);
        });
        compass.set(Things.BEARING.get(), bearing);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 1, 1.3f);
    }

    static boolean leads(MinecraftServer server) {
        Stage stage = Patient.of(server).stage();
        return stage != Stage.HEALED && stage != Stage.REFUSED;
    }

    static void takes(ServerPlayer player, Person child) {
        Patient patient = Patient.of(player.server);
        if (!player.getPassengers().isEmpty()) {
            return;
        }
        if (child.isSleeping()) {
            child.stopSleeping();
        }
        child.getNavigation().stop();
        child.posture(Person.Posture.SITTING);
        child.startRiding(player, true);
        player.connection.send(new ClientboundSetPassengersPacket(player));
        player.displayClientMessage(Component.translatable(LINE + "carry"), true);
        player.playNotifySound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8f, 1.1f);
        patient.become(Stage.CARRIED, player.serverLevel().getDayTime());
        patient.at(player.blockPosition());
        breath = TICKS_A_SECOND;
        closest = Double.MAX_VALUE;
        mounted = 1;
    }

    static void puts(ServerPlayer player, BlockPos at) {
        Patient patient = Patient.of(player.server);
        ill(player).ifPresent(child -> {
            child.stopRiding();
            child.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        });
        player.connection.send(new ClientboundSetPassengersPacket(player));
        patient.at(at);
        patient.become(Stage.LIES, player.server.overworld().getDayTime());
    }

    public static void greet(Person person, ServerPlayer player) {
        if (Talks.about(person)) {
            return;
        }
        Trip trip = Trip.of(player.server);
        Patient patient = Patient.of(player.server);
        switch (person.who()) {
            case HEALER -> healer(trip, patient, person, player);
            case MOTHER -> mother(trip, patient, person, player);
            default -> child(trip, patient, person, player);
        }
    }

    private static void mother(Trip trip, Patient patient, Person mother, ServerPlayer player) {
        Talk talk = Talk.with(mother);
        switch (patient.stage()) {
            case HOME -> {
                boolean again = trip.said(SAID + "met");
                trip.say(SAID + "met");
                if (again) {
                    talk.say(Voice.MOTHER, LINE + "mother.again");
                } else {
                    talk.say(Voice.MOTHER, LINE + "mother").say(Voice.MOTHER, LINE + "mother.healer").say(Voice.MOTHER, LINE + "mother.walk");
                }
                talk.ask(new Answer(LINE + "ask.carry", () -> talk.say(Voice.MOTHER, LINE + "mother.compass").then(() -> trip.station(Trip.Kind.HEALER).ifPresent(healers -> points(player, healers.at()))).say(Voice.MOTHER, LINE + "mother.smoke").then(() -> hands(player))),
                        new Answer(LINE + "ask.later", () -> talk.say(Voice.MOTHER, LINE + "mother.later")), new Answer(LINE + "ask.no", () -> talk.say(Voice.MOTHER, LINE + "mother.no").then(() -> patient.become(Stage.REFUSED, player.server.overworld().getDayTime()))));
            }
            case CARRIED, LIES -> talk.say(Voice.MOTHER, LINE + "mother.waits");
            case HEALED -> talk.say(Voice.MOTHER, patient.days(player.server.overworld().getDayTime()) > 0 ? LINE + "mother.healed" : LINE + "mother.waits");
            case REFUSED -> talk.say(Voice.MOTHER, patient.days(player.server.overworld().getDayTime()) >= LATER_DAYS ? LINE + "mother.three" : LINE + "mother.packs");
        }
        Talks.start(talk);
    }

    private static void hands(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Trip trip = Trip.of(player.server);
        stands(trip, Trip.Kind.FEVER).flatMap(home -> all(level, home.at(), Who.SICK_CHILD).stream().findFirst()).filter(child -> player.isAlive() && child.distanceTo(player) < HOME_BLOCKS).ifPresent(child -> takes(player, child));
    }

    private static void child(Trip trip, Patient patient, Person child, ServerPlayer player) {
        Talk talk = Talk.with(child);
        long days = patient.days(player.server.overworld().getDayTime());
        switch (patient.stage()) {
            case HOME -> talk.say(Voice.SICK_CHILD, LINE + "child.hot");
            case CARRIED -> {}
            case LIES -> {
                if (patient.hot() > QUICK) {
                    talk.say(Voice.SICK_CHILD, LINE + "child.rest");
                } else {
                    takes(player, child);
                    return;
                }
            }
            case HEALED -> {
                if (days == 0) {
                    talk.say(Voice.SICK_CHILD, LINE + "child.sleeps");
                } else if (once(trip, "after")) {
                    talk.say(Voice.SICK_CHILD, LINE + "child.voice").say(Voice.SICK_CHILD, LINE + "child.mama").ask(new Answer(LINE + "ask.fever", () -> talk.say(Voice.SICK_CHILD, LINE + "child.pity")),
                            new Answer(LINE + "ask.hello", () -> talk.say(Voice.DRAGON, LINE + "scarf").ask(new Answer(LINE + "ask.scarf", () -> talk.say(Voice.SICK_CHILD, LINE + "child.scarf")))));
                } else {
                    talk.say(Voice.SICK_CHILD, LINE + "child.runs");
                }
            }
            case REFUSED -> talk.say(Voice.SICK_CHILD, days >= LATER_DAYS ? LINE + "child.what" : LINE + "child.hot");
        }
        Talks.start(talk);
    }

    private static void healer(Trip trip, Patient patient, Person healer, ServerPlayer player) {
        Talk talk = Talk.with(healer);
        boolean here = carrier(player.server).filter(carrier -> carrier.distanceTo(healer) < HEARD_BLOCKS).isPresent() || patient.stage() == Stage.LIES && patient.at().closerThan(healer.blockPosition(), HEARD_BLOCKS);
        if (here) {
            talk.say(Voice.HEALER, LINE + "healer.give").then(() -> beds(player.server, trip, patient, healer)).ask(new Answer(LINE + "ask.days", () -> listens(talk, patient, player)), new Answer(LINE + "ask.heard", () -> listens(talk, patient, player)));
        } else if (patient.stage() == Stage.HEALED) {
            talk.say(Voice.HEALER, LINE + (patient.days(player.server.overworld().getDayTime()) > 0 ? "healer.after" : "healer.sleeps"));
        } else if (patient.stage() == Stage.REFUSED && patient.days(player.server.overworld().getDayTime()) >= LATER_DAYS) {
            talk.say(Voice.HEALER, LINE + "healer.late").say(Voice.HEALER, LINE + "healer.late.recipe");
        } else {
            talk.say(Voice.HEALER, LINE + "healer.day");
        }
        Talks.start(talk);
    }

    static void beds(MinecraftServer server, Trip trip, Patient patient, Person healer) {
        ServerLevel level = server.overworld();
        carrier(server).ifPresent(carrier -> puts(carrier, carrier.blockPosition()));
        patient.become(Stage.HEALED, level.getDayTime());
        stands(trip, Trip.Kind.HEALER).ifPresent(healers -> {
            BlockPos bed = Sickroom.pillow(Sickroom.healers(healers));
            all(level, healers.at(), Who.SICK_CHILD).forEach(child -> Rounds.inBed(level, bed).ifPresent(spot -> Rounds.settle(level, child, spot, false)));
        });
        level.playSound(null, healer.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.NEUTRAL, 1, 0.9f);
    }

    private static void listens(Talk talk, Patient patient, ServerPlayer player) {
        talk.say(Voice.HEALER, LINE + (patient.drops() == 0 ? "healer.egg" : "healer.shaken")).say(Voice.HEALER, LINE + "healer.recipe").say(Voice.HEALER, LINE + "healer.dandelion").then(() -> {
            patient.learn();
            ItemStack remedy = new ItemStack(Things.REMEDY.get(), 2);
            if (!player.getInventory().add(remedy)) {
                player.drop(remedy, false);
            }
            player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.NEUTRAL, 1, 1.2f);
        }).say(Voice.HEALER, LINE + "healer.spoon").say(Voice.DRAGON, LINE + "quiet");
    }

    @SubscribeEvent
    static void arrives(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % TICKS_A_SECOND != 0) {
            return;
        }
        carrier(server).ifPresent(player -> all(player.serverLevel(), player.blockPosition(), Who.HEALER).stream().filter(healer -> healer.distanceTo(player) < ARRIVES_BLOCKS && !Talks.about(healer) && !Talks.hears(player)).findFirst().ifPresent(healer -> greet(healer, player)));
    }

    @SubscribeEvent
    static void sets(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() == InteractionHand.MAIN_HAND && event.getEntity().isSecondaryUseActive() && event.getItemStack().isEmpty() && ill(event.getEntity()).isPresent()) {
            BlockPos at = event.getPos().relative(event.getFace() == null ? Direction.UP : event.getFace());
            if (event.getEntity() instanceof ServerPlayer player && player.level().getBlockState(at).getCollisionShape(player.level(), at).isEmpty()) {
                puts(player, at);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        }
    }

    @SubscribeEvent
    static void hurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getNewDamage() > 0 && ill(player).isPresent()) {
            Patient.of(player.server).warm(Balance.get().fever().hit());
        }
    }

    @SubscribeEvent
    static void dies(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ill(player).isPresent()) {
            puts(player, player.blockPosition());
        }
    }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ill(player).isPresent()) {
            puts(player, player.blockPosition());
        }
    }

    @SubscribeEvent
    static void travels(EntityTravelToDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ill(player).isPresent()) {
            puts(player, player.blockPosition());
        }
    }

    static void forget() {
        breath = 0;
        closest = Double.MAX_VALUE;
        looks = null;
        mounted = 0;
        tried.clear();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
