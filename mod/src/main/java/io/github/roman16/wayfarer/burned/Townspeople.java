package io.github.roman16.wayfarer.burned;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.burned.BurnedTown.Stands;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.people.Rounds.Rest;
import io.github.roman16.wayfarer.people.Rounds.Spot;
import io.github.roman16.wayfarer.region.Region.Shard;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Townspeople {
    private static final double PACE = 0.9;
    private static final double RUNS = 1.25;
    private static final int AWAKE_CHUNKS = 3;
    private static final int CALM_BLOCKS = 64;
    private static final int EVENING = 11900;
    private static final int GREETS_BLOCKS = 7;
    private static final int MORNING = 23400;
    private static final int NEAR_BLOCKS = 144;
    private static final int NIGHT = 13200;
    private static final int PLAYS_TICKS = 400;
    private static final int RINGS_EVERY = 60;
    private static final int RINGS_FROM = 12000;
    private static final int RINGS_TO = 12600;
    private static final List<Who> ALWAYS = List.of(Who.BELL_RINGER, Who.SEAMSTRESS, Who.FLAG_CHILD, Who.CARPENTER);
    private static final List<Who> CHILDREN = List.of(Who.ELDEST, Who.MIDDLE_ONE, Who.YOUNGEST);
    private static final List<Who> LATER = List.of(Who.CANVAS_MAN, Who.FLOUR_WOMAN, Who.QUILT_WOMAN);

    private Townspeople() {}

    static List<Person> all(ServerLevel level, Frame frame, Who who) {
        return level.getEntitiesOfClass(Person.class, new AABB(frame.origin()).inflate(NEAR_BLOCKS, level.getHeight(), NEAR_BLOCKS), person -> person.isAlive() && person.who() == who);
    }

    public static boolean home(MinecraftServer server) {
        return Trip.of(server).said("cellar.freed") && BurnedTown.of(server).built().isPresent();
    }

    static void hush(ServerLevel level, Frame frame) {
        for (List<Who> some : List.of(ALWAYS, CHILDREN)) {
            some.forEach(who -> all(level, frame, who).forEach(Talks::stop));
        }
    }

    private static boolean lives(MinecraftServer server, BurnedTown town, Who who) {
        return ALWAYS.contains(who) || LATER.contains(who) && town.stands() == Stands.TOWN || CHILDREN.contains(who) && home(server);
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        BurnedTown town = BurnedTown.of(server);
        Optional<Frame> standing = town.built();
        if (server.getTickCount() % Rounds.CHECK_TICKS != 0 || standing.isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        Frame frame = standing.get();
        BlockPos middle = frame.origin();
        if (level.getNearestPlayer(middle.getX(), middle.getY(), middle.getZ(), NEAR_BLOCKS, false) == null || !Rounds.awake(level, middle, AWAKE_CHUNKS)) {
            return;
        }
        bell(level, town, frame);
        for (List<Who> some : List.of(ALWAYS, LATER, CHILDREN)) {
            for (Who who : some) {
                if (lives(server, town, who)) {
                    Spot spot = spot(level, town, frame, who);
                    Rounds.walk(level, Rounds.only(level, all(level, frame, who), spot, who), spot, from -> spot.at(), who.child() ? RUNS : PACE);
                }
            }
        }
        rings(level, town, frame);
        greets(level, town, frame);
    }

    private static void bell(ServerLevel level, BurnedTown town, Frame frame) {
        if (Luring.bell(level, frame).isEmpty() && !town.fallen()) {
            boolean buried = town.stands() == Stands.CAMP;
            GreatBell.hang(level, buried ? Belfry.buried(frame) : Belfry.bell(frame), frame.front().toYRot(), town.soft(), buried);
        } else if (town.stands() == Stands.TOWN) {
            Luring.bell(level, frame).filter(GreatBell::buried).ifPresent(GreatBell::discard);
        }
    }

    private static void rings(ServerLevel level, BurnedTown town, Frame frame) {
        long time = Rounds.time(level);
        if (town.stands() != Stands.TOWN || Luring.goesOn() || time < RINGS_FROM || time >= RINGS_TO || time % RINGS_EVERY >= Rounds.CHECK_TICKS) {
            return;
        }
        if (town.hangs()) {
            Luring.bell(level, frame).ifPresent(GreatBell::swing);
        } else {
            BlockPos pan = Square.pan(frame);
            if (!level.getBlockState(pan).is(Things.FRYING_PAN.get())) {
                level.setBlockAndUpdate(pan, Things.FRYING_PAN.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, frame.front()));
            }
            FryingPanBlock.clang(level, pan);
        }
    }

    private static void greets(ServerLevel level, BurnedTown town, Frame frame) {
        if (Luring.goesOn()) {
            return;
        }
        all(level, frame, Who.BELL_RINGER).stream().findFirst().filter(ringer -> Ringer.news(town, level, ringer)).ifPresent(ringer -> {
            if (level.getNearestPlayer(ringer, GREETS_BLOCKS) instanceof ServerPlayer player && !player.isSpectator() && !Talks.hears(player) && ringer.hasLineOfSight(player)) {
                Ringer.greet(ringer, player);
            }
        });
    }

    private static Lot home(Who who) {
        return Lot.homes().get(switch (who) {
            case BELL_RINGER -> 0;
            case SEAMSTRESS -> 1;
            case FLAG_CHILD -> 1;
            case CARPENTER -> 2;
            case CANVAS_MAN -> 3;
            case FLOUR_WOMAN -> 5;
            case QUILT_WOMAN -> 7;
            default -> 6;
        });
    }

    private static Spot by(BlockPos ground, BlockPos looks) {
        return Spot.around(ground.above(), looks, Rest.STANDS);
    }

    private static Spot spot(ServerLevel level, BurnedTown town, Frame frame, Who who) {
        long time = Rounds.time(level);
        boolean camp = town.stands() == Stands.CAMP;
        Lot home = home(who);
        Spot inside = Spot.standing(home.frame(frame).at(who == Who.FLAG_CHILD || who == Who.MIDDLE_ONE ? 1 : who == Who.YOUNGEST ? -1 : 0, 1, 0), home.side().of(frame));
        if (Luring.goesOn()) {
            return inside;
        }
        if (time >= NIGHT && time < MORNING) {
            if (camp) {
                int seat = ALWAYS.indexOf(who);
                if (seat < 0) {
                    return by(Square.fire(frame).below().relative(List.of(frame.left(), frame.right(), frame.back()).get(CHILDREN.indexOf(who)), 1).relative(frame.front(), who == Who.YOUNGEST ? 0 : 1), Square.fire(frame));
                }
                return Rounds.seat(level, Square.benches(frame)[seat], List.of(frame.back(), frame.right(), frame.left(), frame.front()).get(seat));
            }
            return who == Who.FLAG_CHILD || who == Who.MIDDLE_ONE || who == Who.YOUNGEST ? inside : Rounds.inBed(level, home.bed(frame)).orElse(inside);
        }
        if (time >= EVENING && time < NIGHT && !camp) {
            if (who == Who.BELL_RINGER) {
                return town.hangs() ? Spot.standing(Belfry.hall(frame).relative(frame.back()), frame.back()) : by(frame.at(-4, 0, 11), Square.pan(frame));
            }
            return by(frame.at(who.ordinal() % 7 - 3, 0, 9 + who.ordinal() % 3), frame.origin());
        }
        return camp ? clears(level, frame, who) : works(level, frame, who, time);
    }

    private static Spot clears(ServerLevel level, Frame frame, Who who) {
        return switch (who) {
            case BELL_RINGER -> by(frame.at(3, 0, 12), frame.origin());
            case SEAMSTRESS -> Rounds.seat(level, Square.benches(frame)[0], frame.back());
            case CARPENTER -> by(frame.at(8, 0, -5), frame.at(8, 0, -8));
            case FLAG_CHILD -> Rounds.seat(level, Square.benches(frame)[1], frame.right());
            case ELDEST -> by(frame.at(-6, 0, 12), frame.at(-7, 0, 9));
            case MIDDLE_ONE -> by(frame.at(-9, 0, 11), frame.at(-7, 0, 9));
            default -> by(frame.at(-4, 0, 10), frame.at(-7, 0, 9));
        };
    }

    private static Spot works(ServerLevel level, Frame frame, Who who, long time) {
        int turn = (int) (time / PLAYS_TICKS);
        return switch (who) {
            case BELL_RINGER -> by(frame.at(3, 0, 9), frame.at(3, 0, 30));
            case SEAMSTRESS -> by(frame.at(-10, 0, 32), frame.at(-10, 0, 30));
            case CARPENTER -> by(frame.at(9, 0, -5), frame.at(9, 0, -7));
            case CANVAS_MAN -> by(Lot.homes().get(3).step(frame).relative(frame.front(), 2).below(), frame.at(9, 0, -21));
            case FLOUR_WOMAN -> Spot.standing(Lot.homes().get(5).step(frame), Lot.homes().get(5).side().of(frame));
            case QUILT_WOMAN -> Rounds.seat(level, Square.benches(frame)[0], frame.back());
            case FLAG_CHILD -> plays(frame, turn);
            case ELDEST -> by(frame.at(7, 0, -6), frame.at(9, 0, -7));
            case MIDDLE_ONE -> plays(frame, turn + 1);
            default -> plays(frame, turn + 2);
        };
    }

    private static Spot plays(Frame frame, int turn) {
        int[][] spots = {{-7, 6}, {6, 7}, {-3, 24}, {8, -4}, {-8, -7}, {3, 18}};
        int[] spot = spots[Math.floorMod(turn, spots.length)];
        return by(frame.at(spot[0], 0, spot[1]), frame.at(0, 0, spot[1] + 3));
    }

    private static String now(BurnedTown town, Trip trip, Person person, long day) {
        if (town.stands() == Stands.CAMP) {
            return "camp";
        }
        if (town.shard() == Shard.TAKEN && !trip.said(person.who().id() + ".taken")) {
            return "taken";
        }
        return town.sign() && !trip.said(person.who().id() + ".sign") ? "sign" : trip.said(person.who().id() + ".town") && day % 2 == 0 ? "again" : "town";
    }

    public static void greet(Person person, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BurnedTown town = BurnedTown.of(player.server);
        if (Talks.about(person) || town.built().isEmpty() || Luring.goesOn()) {
            return;
        }
        if (person.who() == Who.BELL_RINGER) {
            Ringer.greet(person, player);
            return;
        }
        Trip trip = Trip.of(player.server);
        String now = now(town, trip, person, level.getDayTime() / Level.TICKS_PER_DAY);
        Talk talk = Talk.with(person);
        if (CHILDREN.contains(person.who()) && !trip.said("children.home")) {
            trip.say("children.home");
            talk.say(Voice.YOUNGEST, "youngest.wayfarer.home").say(Voice.ELDEST, "eldest.wayfarer.home").say(Voice.MIDDLE_ONE, "middle_one.wayfarer.home");
        } else {
            trip.say(person.who().id() + "." + now);
            talk.say(Voice.valueOf(person.who().name()), person.who().id() + ".wayfarer." + now);
        }
        Talks.start(talk);
    }

    @SubscribeEvent
    static void spawns(FinalizeSpawnEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && event.getEntity() instanceof Enemy && event.getSpawnType() == MobSpawnType.NATURAL
                && BurnedTown.of(level.getServer()).built().filter(frame -> event.getEntity().position().closerThan(Vec3.atCenterOf(frame.origin()), CALM_BLOCKS)).isPresent()) {
            event.setSpawnCancelled(true);
        }
    }
}
