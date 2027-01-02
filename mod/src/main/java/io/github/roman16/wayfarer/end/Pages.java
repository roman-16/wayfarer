package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.castle.Castle;
import io.github.roman16.wayfarer.coast.Coast;
import io.github.roman16.wayfarer.desert.Desert;
import io.github.roman16.wayfarer.jungle.Jungle;
import io.github.roman16.wayfarer.mountain.Mountains;
import io.github.roman16.wayfarer.people.Acquaintances;
import io.github.roman16.wayfarer.region.Region.Shard;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.snow.Snow;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.trip.Patient;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.village.Village;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.server.MinecraftServer;

final class Pages {
    private static final String PAGE = "page.wayfarer.";

    private final List<String> pages = new ArrayList<>();

    private Pages() {}

    private void tells(boolean so, String page) {
        if (so) {
            pages.add(PAGE + page);
        }
    }

    static List<String> of(MinecraftServer server, Ending.Fate fate) {
        Pages told = new Pages();
        Castle castle = Castle.of(server);
        Coast coast = Coast.of(server);
        Forest forest = Forest.of(server);
        Jungle jungle = Jungle.of(server);
        Patient patient = Patient.of(server);
        Trip trip = Trip.of(server);
        Village village = Village.of(server);
        Set<String> met = Acquaintances.of(server).met().keySet();
        String how = fate.name().toLowerCase(Locale.ROOT);
        boolean holes = fate == Ending.Fate.SEES && Regions.all(server).stream().anyMatch(region -> region.shard() == Shard.LEFT);
        told.tells(true, how);
        told.tells(true, how + ".more");
        told.tells(holes, "sees.left");
        told.tells(forest.told() == Forest.Told.TRUTH, "old_woman");
        told.tells(forest.told() == Forest.Told.LIE, "old_woman.waits");
        told.tells(Desert.of(server).shard() == Shard.TAKEN && met.contains("girl"), "girl");
        told.tells(coast.shard() == Shard.TAKEN && coast.everyoneMoved(), "fisherwoman");
        told.tells(coast.shard() == Shard.TAKEN && !coast.everyoneMoved(), "fisherwoman.town");
        told.tells(coast.shard() == Shard.LEFT && met.contains("fisherwoman"), "fisherwoman.stays");
        told.tells(jungle.freedCaptain(), "captain");
        told.tells(Mountains.of(server).guest().isPresent(), "librarian");
        told.tells(Mountains.of(server).shard() == Shard.TAKEN && Mountains.of(server).guest().isEmpty(), "librarian.dark");
        told.tells(Snow.of(server).green(), "seeker");
        told.tells(trip.said("cellar.freed"), "children");
        told.tells(met.contains("bell_ringer"), "bell_ringer");
        told.tells(patient.stage() == Patient.Stage.HEALED, "sick_child");
        told.tells(patient.stage() == Patient.Stage.REFUSED, "sick_child.late");
        told.tells(village.content(), "mayor");
        told.tells(village.burned(), "mayor.burned");
        told.tells(trip.said("friend.evening"), "old_friend");
        told.tells(trip.said("players.played"), "players");
        told.tells(trip.said("count.done"), "counting_man");
        told.tells(castle.fate() == Castle.Fate.SPARED, "baker");
        told.tells(castle.fate() == Castle.Fate.BURNED, "baker.road");
        told.tells(castle.shard() == Shard.LEFT, "baker.tower");
        told.tells(fate == Ending.Fate.KILLED, "missing");
        told.tells(true, how + ".last");
        told.tells(true, "fire");
        return List.copyOf(told.pages);
    }
}
