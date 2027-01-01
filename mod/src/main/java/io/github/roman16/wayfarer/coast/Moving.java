package io.github.roman16.wayfarer.coast;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Moving {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int CHECK_TICKS = 20;
    private static final int GUEST_BLOCKS = 96;
    private static final int UNSEEN_BLOCKS = 28;

    private static Optional<Found> found = Optional.empty();
    private static Optional<Lack> lacks = Optional.empty();
    private static int turn;

    private Moving() {}

    enum Lack {
        BEDS("beds"),
        DOOR("door"),
        HOLE("hole"),
        THREE("three");

        final String key;

        Lack(String key) {
            this.key = key;
        }
    }

    record Found(Family family, Coast.Home home) {}

    static boolean begun() {
        return lacks.isPresent() || found.isPresent();
    }

    static Optional<Found> found() {
        return found;
    }

    static Optional<Lack> lacks() {
        return lacks;
    }

    static List<BlockPos> beds(ServerLevel level, Hollow hollow) {
        return level.getPoiManager().getInRange(kind -> kind.is(PoiTypes.HOME), hollow.cliff(), Balance.get().coast().cliffBlocks(), PoiManager.Occupancy.ANY).map(PoiRecord::getPos)
                .filter(at -> at.getY() > Hollow.SEA && !hollow.holds(at.getX() + 0.5, at.getZ() + 0.5)).sorted().toList();
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Coast coast = Coast.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || !coast.made()) {
            return;
        }
        ServerLevel level = server.overworld();
        Hollow hollow = coast.hollow().orElseThrow();
        if (!Harbour.visited(level, hollow, GUEST_BLOCKS) || !level.isLoaded(hollow.cliff())) {
            return;
        }
        if (!coast.taken()) {
            look(level, coast, hollow);
        } else if (found.isPresent()) {
            found = Optional.empty();
        } else if (coast.drowned() && !coast.isSettled() && (Trip.of(server).said("coast.after") || level.getDayTime() / Level.TICKS_PER_DAY > coast.fallenDay())) {
            settle(level, coast, hollow);
        }
    }

    static void look(ServerLevel level, Coast coast, Hollow hollow) {
        Set<BlockPos> owned = List.of(Family.values()).stream().flatMap(family -> coast.home(family).stream()).map(Coast.Home::beds).flatMap(Collection::stream).collect(Collectors.toSet());
        owned.addAll(coast.strange());
        owned.addAll(coast.refused());
        found = found.filter(house -> whole(level, house.home()) && house.home().beds().stream().noneMatch(owned::contains) && coast.waiting().contains(house.family()));
        if (found.isPresent()) {
            return;
        }
        List<BlockPos> free = beds(level, hollow).stream().filter(at -> !owned.contains(at)).toList();
        if (free.isEmpty() || coast.waiting().isEmpty()) {
            lacks = Optional.empty();
            return;
        }
        BlockPos bed = free.get(turn++ % free.size());
        House house = House.look(level, bed);
        Optional<Family> comes = coast.waiting().stream().filter(family -> family.beds() <= house.beds().size()).max(Comparator.comparingInt(Family::beds));
        if (house.beds().stream().anyMatch(owned::contains)) {
            return;
        }
        lacks = switch (house.verdict()) {
            case HOLE -> Optional.of(Lack.HOLE);
            case NO_DOOR -> Optional.of(Lack.DOOR);
            case STANDS -> comes.isPresent() ? Optional.empty() : Optional.of(house.beds().size() > 1 ? Lack.THREE : Lack.BEDS);
        };
        if (house.verdict() == House.Verdict.STANDS && comes.isPresent()) {
            found = Optional.of(new Found(comes.get(), new Coast.Home(house.door().orElseThrow(), house.out(), house.beds(), false)));
        }
    }

    static void give(ServerLevel level, Coast coast, Found house) {
        if (!whole(level, house.home()) || !coast.waiting().contains(house.family())) {
            return;
        }
        found = Optional.empty();
        coast.house(house.family(), house.home());
        level.playSound(null, house.home().door(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.5f, 1);
        LOGGER.info("the {} move into the house at {}", house.family(), house.home().door().toShortString());
    }

    static void keep(Coast coast, Found house) {
        found = Optional.empty();
        coast.refuse(house.home().beds());
    }

    static boolean whole(ServerLevel level, Coast.Home home) {
        return home.beds().stream().findFirst().filter(bed -> House.look(level, bed).verdict() == House.Verdict.STANDS).isPresent();
    }

    private static void settle(ServerLevel level, Coast coast, Hollow hollow) {
        boolean later = level.getDayTime() / Level.TICKS_PER_DAY > coast.fallenDay();
        boolean unseen = level.getPlayers(player -> player.blockPosition().closerThan(hollow.cliff(), UNSEEN_BLOCKS * (later ? 1 : 2))).isEmpty();
        boolean asleep = !level.players().isEmpty() && level.players().stream().allMatch(player -> player.isSleeping() || player.isSpectator());
        if (unseen || asleep) {
            build(level, coast, hollow);
        }
    }

    static void build(ServerLevel level, Coast coast, Hollow hollow) {
        List<BlockPos> plots = coast.plots().stream().filter(plot -> Huts.free(level, plot)).collect(Collectors.toList());
        for (Family family : coast.waiting()) {
            BlockPos plot = plots.isEmpty() ? Huts.elsewhere(level, coast, hollow) : plots.removeFirst();
            coast.house(family, Huts.raise(level, plot, hollow.cliff(), family));
        }
        BlockPos home = coast.home(Family.CHILDS).orElseThrow().step();
        coast.settled(Huts.pond(level, hollow, home));
        LOGGER.info("the people of the coast have settled on the cliff at {}", hollow.cliff().toShortString());
    }

    static BlockPos ground(ServerLevel level, BlockPos near) {
        return Land.ground(level, near.getX(), near.getZ());
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        found = Optional.empty();
        lacks = Optional.empty();
        turn = 0;
    }
}
