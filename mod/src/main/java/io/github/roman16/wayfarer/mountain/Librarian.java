package io.github.roman16.wayfarer.mountain;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.coast.Coast;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Shards;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Librarian {
    static final String LOOKED = "librarian.looked";
    private static final double SEAT = 0.5;
    private static final int CHECK_TICKS = 10;
    private static final int GREETS_BLOCKS = 7;
    private static final int HEARD_BLOCKS = 14;
    private static final int LOOK_BLOCKS = 40;
    private static final int NIGHT_FROM = 13000;
    private static final int NIGHT_TO = 23000;
    private static final String ASKED = "librarian.asked";
    private static final String CLOSED = "librarian.closed";
    private static final String DESCRIBED = "librarian.described";
    private static final String FACED = "librarian.faced";
    private static final String MET = "librarian.met";
    private static final String OPENED = "librarian.opened";
    private static final String READ = "librarian.read";
    private static final String TOLD = "librarian.told";
    private static final String WHO = "librarian.who";
    private static final String BLIND = "librarian.blind";
    private static final String DARK = "librarian.dark";
    private static final String COAST = "librarian.coast";

    private Librarian() {}

    static Talk says(Talk talk, String line, Object... with) {
        return talk.say(Voice.LIBRARIAN, "librarian.wayfarer." + line, with);
    }

    static Optional<Person> find(ServerLevel level, Peak peak, Who who) {
        return level.getEntitiesOfClass(Person.class, new AABB(peak.base()).inflate(LOOK_BLOCKS), person -> person.isAlive() && person.who() == who).stream().findFirst();
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        Mountains mountains = Mountains.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || mountains.library().isEmpty()) {
            return;
        }
        Peak peak = mountains.library().get();
        if (!level.isPositionEntityTicking(peak.base()) || !level.areEntitiesLoaded(ChunkPos.asLong(peak.base())) || level.getNearestPlayer(peak.base().getX(), peak.base().getY(), peak.base().getZ(), LOOK_BLOCKS * 2.0, false) == null) {
            return;
        }
        Person librarian = find(level, peak, Who.LIBRARIAN).orElseGet(() -> sit(level, Who.LIBRARIAN, Library.chair(peak.frame()), peak));
        Guests.attend(level, mountains, peak);
        Trip trip = Trip.of(server);
        if (!mountains.shardSeen() && level.getNearestPlayer(librarian, GREETS_BLOCKS) != null) {
            mountains.seeShard();
        }
        if (level.getBlockState(Library.draughty(peak.frame())).getOptionalValue(DoorBlock.OPEN).orElse(true)) {
            trip.say(OPENED);
        }
        if (news(mountains, trip) && level.getNearestPlayer(librarian, GREETS_BLOCKS) instanceof ServerPlayer player && !player.isSpectator() && !Talks.hears(player)) {
            greet(librarian, player);
        }
    }

    static Person sit(ServerLevel level, Who who, Vec3 chair, Peak peak) {
        return Works.spawn(level, Things.PERSON.get(), chair.add(0, SEAT, 0), peak.front().getOpposite().toYRot(), person -> {
            person.who(who);
            person.posture(Person.Posture.SITTING);
            person.setNoGravity(true);
        });
    }

    private static boolean news(Mountains mountains, Trip trip) {
        boolean dark = mountains.taken() && !trip.said(DARK) && mountains.guest().isEmpty() && !Talks.about(Voice.WAYFARER);
        boolean waits = trip.said(ASKED) && trip.said(LOOKED) && !trip.said(DESCRIBED);
        return !trip.said(MET) || dark || waits || Guests.news(mountains, trip);
    }

    public static void greet(Person librarian, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Mountains mountains = Mountains.of(player.server);
        Trip trip = Trip.of(player.server);
        if (Talks.about(librarian) || mountains.library().isEmpty()) {
            return;
        }
        Talk talk = Talk.with(librarian).reach(HEARD_BLOCKS);
        if (Guests.news(mountains, trip)) {
            Guests.together(level, mountains, trip, talk);
        } else if (mountains.taken() && mountains.guest().isEmpty() && !trip.said(DARK)) {
            dark(trip, talk);
        } else if (!trip.said(MET)) {
            trip.say(MET);
            says(says(talk, "door"), "breath");
            what(level, mountains, trip, talk, player);
        } else {
            says(talk, mountains.taken() && !mountains.guestHere() ? "somebody" : "steps");
            what(level, mountains, trip, talk, player);
        }
        Talks.start(talk);
    }

    private static void what(ServerLevel level, Mountains mountains, Trip trip, Talk talk, ServerPlayer player) {
        List<Answer> answers = new ArrayList<>();
        if (!trip.said(WHO)) {
            answers.add(new Answer("librarian.wayfarer.ask.who", () -> {
                trip.say(WHO);
                what(level, mountains, trip, says(says(talk, "keep"), "twice"), player);
            }));
        } else if (!trip.said(BLIND)) {
            answers.add(new Answer("librarian.wayfarer.ask.blind", () -> {
                trip.say(BLIND);
                what(level, mountains, trip, mountains.taken() ? says(talk, "nothing") : says(says(talk, "orange"), "never"), player);
            }));
        }
        if (!trip.said(DESCRIBED)) {
            if (trip.said(LOOKED) && trip.said(ASKED)) {
                answers.add(new Answer("librarian.wayfarer.ask.looked", () -> outside(level, mountains, trip, says(talk, "out"), player)));
            } else {
                answers.add(new Answer("librarian.wayfarer.ask.help", () -> {
                    trip.say(ASKED);
                    says(says(talk, "telescope"), "nine");
                }));
            }
        } else if (!trip.said(TOLD) && !trip.said(CLOSED)) {
            if (trip.said(READ)) {
                answers.add(new Answer("librarian.wayfarer.ask.page", () -> page(level, trip, talk)));
            } else {
                answers.add(new Answer("librarian.wayfarer.ask.next", () -> says(says(talk, "reports"), "end")));
            }
        } else if (!trip.said(FACED)) {
            answers.add(new Answer("librarian.wayfarer.ask.next", () -> face(level, mountains, trip, says(says(talk, "one"), "mirror"), player)));
        } else if (mountains.guest().isEmpty() && !Guests.carried(level)) {
            answers.add(new Answer("librarian.wayfarer.ask.book", () -> says(talk, "another").then(() -> Guests.lend(player))));
        }
        answers.add(new Answer("librarian.wayfarer.ask.rest", () -> says(talk, "rest")));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private static boolean night(ServerLevel level) {
        long time = Math.floorMod(level.getDayTime(), (long) Level.TICKS_PER_DAY);
        return time >= NIGHT_FROM && time < NIGHT_TO;
    }

    static String view(ServerLevel level) {
        return level.isRaining() ? "cloud" : night(level) ? "night" : "day";
    }

    private static void outside(ServerLevel level, Mountains mountains, Trip trip, Talk talk, ServerPlayer player) {
        String truth = view(level);
        String lie = truth.equals("night") ? "day" : "night";
        int lights = (int) Regions.all(level.getServer()).stream().filter(region -> !region.done() && region != mountains && region.beam().isPresent()).count();
        talk.ask(new Answer("librarian.wayfarer.ask.beautiful", () -> outside(level, mountains, trip, says(talk, "say"), player)),
                new Answer(seen(truth, lights), () -> {
                    says(talk, "there");
                    if (truth.equals("night") && lights > 0) {
                        says(says(talk, "lights"), "winter");
                    }
                    trip.say(DESCRIBED);
                    coast(level, trip, talk);
                }),
                new Answer(seen(lie, lights), () -> outside(level, mountains, trip, says(talk, "liar." + lie), player)),
                new Answer("librarian.wayfarer.ask.nothing", () -> says(talk, "again").then(() -> trip.unsay(LOOKED))));
    }

    private static Component seen(String view, int lights) {
        String counted = !view.equals("night") || lights > 1 ? "" : lights == 1 ? ".one" : ".none";
        return Component.translatable("librarian.wayfarer.ask." + view + counted, lights);
    }

    private static void coast(ServerLevel level, Trip trip, Talk talk) {
        Coast coast = Coast.of(level.getServer());
        if (!coast.done() || trip.said(COAST)) {
            says(says(talk, "reports"), "end");
            return;
        }
        trip.say(COAST);
        String truth = coast.taken() ? "sea" : "stands";
        String lie = truth.equals("stands") ? "sea" : "stands";
        says(talk, "village").ask(new Answer("librarian.wayfarer.ask." + truth, () -> says(says(says(talk, "heard." + truth), "reports"), "end")),
                new Answer("librarian.wayfarer.ask." + lie, () -> says(says(says(talk, "good"), "reports"), "end")));
    }

    private static void page(ServerLevel level, Trip trip, Talk talk) {
        says(talk, "last").ask(new Answer("librarian.wayfarer.ask.yours", () -> says(says(talk, "mine"), "eleven").ask(
                new Answer("librarian.wayfarer.ask.ten", () -> behind(trip, says(talk, "behind"))),
                new Answer("librarian.wayfarer.ask.wrong", () -> {
                    trip.say(CLOSED);
                    says(says(talk, "wrong"), "shut");
                }))), new Answer("librarian.wayfarer.ask.half", () -> {
                    trip.say(CLOSED);
                    says(says(talk, "half"), "shut");
                }));
    }

    private static void behind(Trip trip, Talk talk) {
        List<Answer> answers = new ArrayList<>();
        if (trip.said(OPENED)) {
            answers.add(new Answer("librarian.wayfarer.ask.gone", () -> {
                trip.say(TOLD);
                says(says(says(talk, "silent"), "desk"), "left").ask(new Answer("librarian.wayfarer.ask.half_left", () -> says(says(talk, "something"), "shut")));
            }));
        }
        answers.add(new Answer("librarian.wayfarer.ask.empty", () -> {
            trip.say(CLOSED);
            says(says(talk, "empty"), "shut");
        }));
        talk.ask(answers.toArray(Answer[]::new));
    }

    private static void face(ServerLevel level, Mountains mountains, Trip trip, Talk talk, ServerPlayer player) {
        talk.ask(new Answer("librarian.wayfarer.ask.lovely", () -> face(level, mountains, trip, says(talk, "word"), player)),
                new Answer("librarian.wayfarer.ask.socks", () -> {
                    trip.say(FACED);
                    says(talk, "socks").ask(new Answer("librarian.wayfarer.ask.red", () -> given(mountains, says(talk, "good_one"), player)));
                }),
                new Answer("librarian.wayfarer.ask.old", () -> face(level, mountains, trip, says(talk, "obviously"), player)));
    }

    private static void given(Mountains mountains, Talk talk, ServerPlayer player) {
        if (mountains.guest().isEmpty()) {
            says(says(talk, "take"), "read").then(() -> Guests.lend(player));
        }
    }

    private static void dark(Trip trip, Talk talk) {
        trip.say(DARK);
        says(says(talk, "gone_dark"), "is_it_night").ask(new Answer("librarian.wayfarer.ask.yes", () -> says(talk, "long_night")), new Answer("librarian.wayfarer.ask.took", () -> says(says(talk, "took"), "hands")));
    }

    public static void touch(ServerLevel level, BlockPos at, Player by) {
        Mountains mountains = Mountains.of(level.getServer());
        if (!(by instanceof ServerPlayer player) || mountains.library().isEmpty()) {
            return;
        }
        mountains.seeShard();
        find(level, mountains.library().get(), Who.LIBRARIAN).ifPresent(librarian -> {
            if (Talks.about(librarian)) {
                return;
            }
            Trip.of(level.getServer()).say(MET);
            boolean company = mountains.guestHere();
            Talk talk = says(Talk.with(librarian).reach(HEARD_BLOCKS), company ? "wood_together" : "wood");
            Talks.start(talk.ask(new Answer("librarian.wayfarer.ask.take", () -> says(talk, company ? "let_it" : "warm").ask(
                            new Answer("librarian.wayfarer.ask.take_it", () -> talk.then(() -> take(level, mountains, at, player))),
                            new Answer("librarian.wayfarer.ask.hands", () -> says(talk, "warm_hands")))),
                    new Answer("librarian.wayfarer.ask.keep", () -> says(talk, "keep_it").then(() -> Shards.leave(level.getServer(), mountains))),
                    new Answer("librarian.wayfarer.ask.hands", () -> says(talk, "warm_hands"))));
        });
    }

    private static void take(ServerLevel level, Mountains mountains, BlockPos at, ServerPlayer by) {
        if (mountains.taken() || !by.isAlive()) {
            return;
        }
        Shards.grab(level, at, by, mountains, Things.MOUNTAINS_SHARD_IN_HAND.get());
        mountains.give();
        mountains.show(level.getServer());
    }

    @SubscribeEvent
    static void reads(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && Mountains.of(player.server).library().filter(peak -> Library.pages(peak.frame()).equals(event.getPos())).isPresent()) {
            Trip.of(player.server).say(READ);
        }
    }
}
