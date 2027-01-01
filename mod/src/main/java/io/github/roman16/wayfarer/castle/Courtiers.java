package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.castle.Castle.Fate;
import io.github.roman16.wayfarer.castle.House.Use;
import io.github.roman16.wayfarer.coast.Coast;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.people.Rider;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.people.Rounds.Rest;
import io.github.roman16.wayfarer.people.Rounds.Spot;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.locale.Language;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Courtiers {
    static final String TRADES = "wayfarer.castle_trades";
    private static final double CHILD_PACE = 1.2;
    private static final double PACE = 0.95;
    private static final int AWAKE_CHUNKS = 5;
    private static final int CALM_BLOCKS = 112;
    private static final int CLIMBS = 11000;
    private static final int DIRECT = 14;
    private static final int HOP = 3;
    private static final int MET_BLOCKS = 9;
    private static final int MORNING = 23500;
    private static final int NEAR_BLOCKS = 120;
    private static final int NIGHT = 14600;
    private static final int PLAYS_TICKS = 500;
    private static final int SEEN_BLOCKS = 176;
    private static final int TRADERS = 6;
    private static final int WAVES_TICKS = 10;
    private static final List<Who> ALWAYS = List.of(Who.CANDLE_WOMAN, Who.DYER, Who.FIDDLER, Who.FLOWER_GIRL, Who.GATEKEEPER, Who.INNKEEPER, Who.PAGE, Who.ROOFER, Who.STEWARD);
    private static final List<Who> WATCHES = List.of(Who.PAGE, Who.DYER, Who.FLOWER_GIRL, Who.ROOFER, Who.CANDLE_WOMAN, Who.FIDDLER);
    private static final int[][] WAY = {{10, 61}, {3, 59}, {0, 52}, {0, 43}, {0, 35}, {0, 27}, {0, 20}, {-7, 15}, {-15, 9}, {-15, -1}, {-13, -7}};

    private Courtiers() {}

    static List<Person> all(ServerLevel level, Frame town, Who who) {
        return level.getEntitiesOfClass(Person.class, around(level, town), person -> person.isAlive() && person.who() == who);
    }

    private static AABB around(ServerLevel level, Frame town) {
        return new AABB(town.origin()).inflate(NEAR_BLOCKS, level.getHeight(), NEAR_BLOCKS);
    }

    static boolean swapped(Castle castle, long dayTime) {
        return castle.fate() == Fate.SPARED && dayTime / Level.TICKS_PER_DAY > castle.fateOn();
    }

    public static boolean yard(MinecraftServer server, Who who) {
        return Castle.of(server).lived().isPresent() && Coast.of(server).adrift(who);
    }

    private static boolean lives(MinecraftServer server, Castle castle, Who who) {
        boolean swapped = swapped(castle, server.overworld().getDayTime());
        return switch (who) {
            case BAKER -> !swapped;
            case NEW_BAKER, NEW_LORD -> swapped;
            default -> who.fishes() ? yard(server, who) : ALWAYS.contains(who);
        };
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Castle castle = Castle.of(server);
        Optional<Frame> lived = castle.lived();
        if (server.getTickCount() % Rounds.CHECK_TICKS != 0 || lived.isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        Frame town = lived.get();
        if (asleep(level, town)) {
            return;
        }
        Map<Who, List<Person>> people = level.getEntitiesOfClass(Person.class, around(level, town), Person::isAlive).stream().collect(Collectors.groupingBy(Person::who));
        for (Who who : Who.values()) {
            if (!who.courts() && !who.fishes() || who == Who.LORD) {
                continue;
            }
            List<Person> here = people.getOrDefault(who, List.of());
            if (!lives(server, castle, who)) {
                here.forEach(Rounds::gone);
                continue;
            }
            Spot spot = spot(level, town, who);
            Person person = Rounds.only(level, here, spot, who);
            if (!hops(level, town, person, spot)) {
                Rounds.walk(level, person, spot, from -> by(town, from, spot.at()), who.child() ? CHILD_PACE : PACE);
            }
        }
        shows(level, town);
        trades(level, town);
    }

    static void gather(ServerLevel level, Frame town) {
        for (Who who : WATCHES) {
            Spot spot = watches(town, who);
            all(level, town, who).stream().filter(person -> level.getNearestPlayer(person, MET_BLOCKS) == null).forEach(person -> {
                if (person.isSleeping()) {
                    person.stopSleeping();
                }
                Rounds.settle(level, person, spot, false);
            });
        }
    }

    private static Spot watches(Frame town, Who who) {
        int place = WATCHES.indexOf(who);
        return Spot.around(town.at(place % 2 == 0 ? 10 : -10, Hill.PLAZA + 1, 13 + place / 2 * 2), Court.stands(town), Rest.STANDS);
    }

    static boolean asleep(ServerLevel level, Frame town) {
        BlockPos middle = town.origin();
        return level.getNearestPlayer(middle.getX(), middle.getY(), middle.getZ(), SEEN_BLOCKS, false) == null || !Rounds.awake(level, middle, AWAKE_CHUNKS);
    }

    private static Vec3 way(Frame town, int each) {
        int[] at = WAY[each];
        return Vec3.atBottomCenterOf(town.at(at[0], Hill.height(at[0], at[1]) + 1, at[1]));
    }

    private static int nearest(Frame town, Vec3 at) {
        return IntStream.range(0, WAY.length).boxed().min(Comparator.comparingDouble(each -> way(town, each).distanceTo(at))).orElseThrow();
    }

    static Vec3 by(Frame town, Vec3 from, Vec3 to) {
        if (from.distanceTo(to) < DIRECT) {
            return to;
        }
        int here = nearest(town, from);
        int there = nearest(town, to);
        return here == there ? from.distanceTo(way(town, here)) > HOP && from.distanceTo(to) > DIRECT * 2 ? way(town, here) : to : way(town, here + Integer.signum(there - here));
    }

    private static boolean hops(ServerLevel level, Frame town, Person person, Spot spot) {
        Vec3 door = way(town, WAY.length - 1);
        Vec3 top = Vec3.atBottomCenterOf(Keep.show(town));
        boolean up = spot.at().distanceTo(top) < HOP * 2;
        boolean above = person.position().distanceTo(top) < HOP * 3;
        if (up == above || !up && !above || Talks.about(person)) {
            return false;
        }
        Vec3 from = up ? door : top;
        if (person.position().distanceTo(from) > HOP * (up ? 1 : 3)) {
            return false;
        }
        Vec3 to = up ? top : door;
        person.teleportTo(to.x, to.y, to.z);
        level.playSound(null, BlockPos.containing(door), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1, 0.9f);
        return true;
    }

    private static Spot behind(Market.Stall stall) {
        return Spot.standing(stall.behind(), stall.front());
    }

    private static House home(Who who) {
        List<House> homes = House.homes();
        return switch (who) {
            case BAKER, NEW_BAKER -> House.of(Use.BAKERY);
            case INNKEEPER, FIDDLER -> House.of(Use.INN);
            default -> homes.get(who.ordinal() * 7 % homes.size());
        };
    }

    private static Spot ring(Frame town, double degrees, int ring, int far) {
        double angle = Math.toRadians(degrees);
        int right = (int) Math.round(Math.sin(angle) * far);
        int out = (int) Math.round(Math.cos(angle) * far);
        return Spot.around(town.at(right, Hill.HIGHS[ring] + 1, out), town.at(0, 0, 0), Rest.STANDS);
    }

    static Spot bakes(Frame town) {
        Frame bakery = House.of(Use.BAKERY).frame(town);
        return Spot.standing(bakery.at(1, 1, 0), bakery.front());
    }

    private static Spot spot(ServerLevel level, Frame town, Who who) {
        long time = Rounds.time(level);
        int turn = (int) (time / PLAYS_TICKS);
        if (who.fishes()) {
            return yard(level, town, who, time);
        }
        if (who == Who.BAKER && time >= CLIMBS && time < Vigil.ENDS || who == Who.NEW_LORD && time >= Vigil.SHUTS && time < Vigil.ENDS) {
            return Spot.standing(Keep.show(town), town.front());
        }
        if (who == Who.NEW_LORD) {
            return time < NIGHT ? Spot.standing(town.at(0, Hill.PLAZA + 1, 15), town.front()) : Spot.standing(town.at(0, Hill.PLAZA + 1, 12), town.front());
        }
        if (WATCHES.contains(who) && Court.gathers(level, Castle.of(level.getServer()), town)) {
            return watches(town, who);
        }
        if (who == Who.STEWARD) {
            return Spot.standing(town.at(4, Hill.PLAZA + 1, 13), town.front());
        }
        if (who == Who.INNKEEPER) {
            Frame inn = House.of(Use.INN).frame(town);
            return Spot.standing(inn.at(2, 1, -2), inn.front());
        }
        if (time >= NIGHT && time < MORNING && who != Who.GATEKEEPER) {
            House home = home(who);
            Spot inside = Spot.standing(home.frame(town).at(0, 1, 0), home.front(town));
            return Rounds.inBed(level, home.bed(town)).orElse(inside);
        }
        if (who == Who.FIDDLER && time > Vigil.ENDS - 400) {
            Frame inn = House.of(Use.INN).frame(town);
            return Spot.standing(inn.at(-4, 1, 2), inn.right());
        }
        return switch (who) {
            case BAKER, NEW_BAKER -> bakes(town);
            case CANDLE_WOMAN -> behind(Market.stalls(town).get(3));
            case DYER -> behind(Market.stalls(town).get(1));
            case FIDDLER -> Spot.around(Market.well(town).relative(town.back(), 3), Market.well(town), Rest.STANDS);
            case FLOWER_GIRL -> List.of(behind(Market.stalls(town).get(4)), ring(town, 15, 4, 75), ring(town, 30, 4, 75)).get(turn % 3);
            case GATEKEEPER -> Spot.standing(town.at(2, Hill.height(2, 84) + 1, 84), town.front());
            case PAGE -> List.of(ring(town, 20, 4, 75), ring(town, -14, 4, 74), ring(town, 34, 4, 75), ring(town, -30, 4, 75)).get((turn + 1) % 4);
            default -> List.of(ring(town, 20, 3, 58), ring(town, 20, 2, 42), ring(town, -20, 2, 42)).get(turn / 4 % 3);
        };
    }

    private static Spot yard(ServerLevel level, Frame town, Who who, long time) {
        BlockPos hearth = Market.hearth(town);
        return switch (who) {
            case FISHERWOMAN -> time < Vigil.SHUTS ? behind(Market.fish(town)) : Rounds.seat(level, hearth.relative(town.front(), 2), town.back());
            case COOK -> Rounds.seat(level, hearth.relative(town.left(), 2), town.right());
            case MEASURER -> Rounds.seat(level, hearth.relative(town.right(), 2), town.left());
            case CHILD -> Spot.around(Market.well(town).relative(town.left(), 3), Market.well(town), Rest.STANDS);
            default -> {
                int place = who.ordinal() % 7;
                yield Spot.around(Rounds.ground(level, hearth.relative(town.right(), place - 3).relative(town.back(), 3 + place % 2)), hearth, Rest.STANDS);
            }
        };
    }

    private static void shows(ServerLevel level, Frame town) {
        for (Who who : List.of(Who.BAKER, Who.NEW_LORD)) {
            all(level, town, who).forEach(person -> {
                boolean up = person.position().distanceTo(Vec3.atBottomCenterOf(Keep.show(town))) < HOP * 2;
                boolean crowned = up || who == Who.NEW_LORD;
                if (crowned != person.getItemBySlot(EquipmentSlot.HEAD).is(Things.TIN_CROWN_ITEM.get())) {
                    wears(person, EquipmentSlot.HEAD, crowned ? new ItemStack(Things.TIN_CROWN_ITEM.get()) : ItemStack.EMPTY);
                    wears(person, EquipmentSlot.MAINHAND, crowned && who == Who.BAKER ? new ItemStack(Items.IRON_SWORD) : ItemStack.EMPTY);
                }
                if (up && Vigil.flies() && level.getServer().getTickCount() % WAVES_TICKS < Rounds.CHECK_TICKS) {
                    person.swing(InteractionHand.MAIN_HAND);
                }
                if (up && who == Who.BAKER && Vigil.flies()) {
                    flour(level, town, person);
                }
            });
        }
    }

    private static void wears(Person person, EquipmentSlot slot, ItemStack stack) {
        person.setItemSlot(slot, stack);
        person.setDropChance(slot, 0);
    }

    private static void flour(ServerLevel level, Frame town, Person baker) {
        for (ServerPlayer player : level.getPlayers(player -> player.position().closerThan(Vec3.atCenterOf(town.at(0, Hill.PLAZA, 0)), Hill.RINGS[0] + 6))) {
            level.sendParticles(player, ParticleTypes.WHITE_ASH, true, player.getX(), player.getY() + 6, player.getZ(), 40, 5, 4, 5, 0);
            Trip trip = Trip.of(level.getServer());
            if (!trip.said(Baker.FLOUR) && !player.isSpectator()) {
                trip.say(Baker.FLOUR);
                Talks.narrate(List.of(player), "castle.wayfarer.flour");
            }
        }
    }

    private static void trades(ServerLevel level, Frame town) {
        List<Villager> traders = level.getEntitiesOfClass(Villager.class, around(level, town), villager -> villager.isAlive() && villager.getTags().contains(TRADES));
        if (traders.size() >= TRADERS) {
            return;
        }
        Market.Stall stall = Market.stalls(town).get(traders.size());
        Works.spawn(level, EntityType.VILLAGER, Vec3.atBottomCenterOf(stall.counter().relative(stall.front(), -1).relative(stall.front().getClockWise())), stall.front().toYRot(), villager -> {
            villager.addTag(TRADES);
            villager.setInvulnerable(true);
            villager.setPersistenceRequired();
            villager.setVillagerData(villager.getVillagerData().setType(VillagerType.PLAINS));
        });
    }

    static void empties(ServerLevel level, Frame town) {
        Arrays.stream(Who.values()).filter(who -> who.courts() || who.fishes() || who == Who.CAPTAIN).forEach(who -> all(level, town, who).stream().filter(person -> person.position().closerThan(Vec3.atCenterOf(town.origin()), Hill.REACH)).forEach(Rounds::gone));
        Nights.guards(level, town).forEach(Rider::discard);
        level.getEntitiesOfClass(Villager.class, around(level, town), villager -> villager.getTags().contains(TRADES)).forEach(Villager::discard);
    }

    private static List<String> states(MinecraftServer server, Castle castle, Who who) {
        long time = Rounds.time(server.overworld());
        boolean evening = time >= Vigil.SHUTS && time < NIGHT;
        List<String> states = new ArrayList<>();
        if (castle.fate() == Fate.LEAVING) {
            states.add("leaving");
        } else if (castle.fate() == Fate.SPARED) {
            states.add("spared");
        } else {
            if (evening) {
                states.add(Vigil.flies() ? "watches" : "evening");
            }
            if (castle.risen(server.overworld().getDayTime())) {
                states.add("risen");
            }
        }
        states.add("day");
        return states;
    }

    static String line(MinecraftServer server, Castle castle, Who who) {
        Trip trip = Trip.of(server);
        String id = who.id() + ".wayfarer.";
        Map<Boolean, List<String>> kept = states(server, castle, who).stream().filter(state -> Language.getInstance().has(id + state)).collect(Collectors.partitioningBy(state -> trip.said("castle." + who.id() + "." + state)));
        if (!kept.get(false).isEmpty()) {
            String state = kept.get(false).getFirst();
            trip.say("castle." + who.id() + "." + state);
            return id + state;
        }
        long day = server.overworld().getDayTime() / Level.TICKS_PER_DAY;
        return Language.getInstance().has(id + "again." + day % 2) ? id + "again." + day % 2 : id + kept.get(true).getFirst();
    }

    public static void greet(Person person, ServerPlayer player) {
        Castle castle = Castle.of(player.server);
        if (Talks.about(person)) {
            return;
        }
        switch (person.who()) {
            case BAKER -> Baker.greet(person, player);
            case LORD -> Court.greet(person, player);
            case STEWARD -> Court.steward(person, player);
            default -> Talks.start(Talk.with(person).say(Voice.valueOf(person.who().name()), line(player.server, castle, person.who())));
        }
    }

    public static boolean fishers(Person person, ServerPlayer player) {
        if (Castle.of(player.server).lived().filter(town -> person.position().closerThan(Vec3.atCenterOf(town.origin()), NEAR_BLOCKS)).isEmpty()) {
            return false;
        }
        if (!Talks.about(person)) {
            Trip trip = Trip.of(player.server);
            String key = person.who().id() + ".wayfarer.town";
            boolean again = trip.said("castle.yard." + person.who().id()) && Language.getInstance().has(key + ".again");
            trip.say("castle.yard." + person.who().id());
            Talks.start(Talk.with(person).say(Voice.valueOf(person.who().name()), again ? key + ".again" : key));
        }
        return true;
    }

    @SubscribeEvent
    static void spawns(FinalizeSpawnEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && event.getEntity() instanceof Enemy && event.getSpawnType() == MobSpawnType.NATURAL
                && Castle.of(level.getServer()).lived().filter(town -> event.getEntity().position().closerThan(Vec3.atCenterOf(town.origin()), CALM_BLOCKS)).isPresent()) {
            event.setSpawnCancelled(true);
        }
    }
}
