package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.castle.Castle;
import io.github.roman16.wayfarer.coast.Coast;
import io.github.roman16.wayfarer.desert.Desert;
import io.github.roman16.wayfarer.jungle.Jungle;
import io.github.roman16.wayfarer.mountain.Mountains;
import io.github.roman16.wayfarer.region.Region.Shard;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.trip.Patient;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.village.Village;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

final class Memories {
    private static final String LAST = "bell";
    private static final int ASKED = 3;

    private Memories() {}

    private record Memory(String id, boolean happened) {}

    private static List<Memory> all(MinecraftServer server) {
        Castle castle = Castle.of(server);
        Coast coast = Coast.of(server);
        Forest forest = Forest.of(server);
        Patient patient = Patient.of(server);
        Trip trip = Trip.of(server);
        Village village = Village.of(server);
        return List.of(
                new Memory("children", trip.said("cellar.freed")),
                new Memory("fever", patient.stage() == Patient.Stage.HEALED),
                new Memory("fever_no", patient.stage() == Patient.Stage.REFUSED),
                new Memory("friend", trip.said("friend.evening")),
                new Memory("horse", trip.said("horse.done")),
                new Memory("king", trip.said("king.dead")),
                new Memory("librarian", Mountains.of(server).guest().isPresent()),
                new Memory("lord", castle.fate() == Castle.Fate.SPARED),
                new Memory("lord_gone", castle.fate() == Castle.Fate.BURNED),
                new Memory("old_woman", forest.told() == Forest.Told.TRUTH),
                new Memory("old_woman_lie", forest.told() == Forest.Told.LIE),
                new Memory("players", trip.said("players.played")),
                new Memory("sea", coast.shard() == Shard.TAKEN && coast.everyoneMoved()),
                new Memory("sea_fell", coast.shard() == Shard.TAKEN && !coast.everyoneMoved()),
                new Memory("temple", Jungle.of(server).shard() == Shard.TAKEN),
                new Memory("village", village.content()),
                new Memory("village_gone", village.burned()),
                new Memory("wolf", trip.said("wolf.dead")),
                new Memory("worm", Desert.of(server).shard() == Shard.TAKEN));
    }

    static List<String> asked(ServerLevel level) {
        List<String> ids = new ArrayList<>(all(level.getServer()).stream().filter(Memory::happened).map(Memory::id).toList());
        Collections.shuffle(ids, new Random(level.getSeed()));
        List<String> chosen = new ArrayList<>(ids.subList(0, Math.min(ids.size(), ASKED - 1)));
        chosen.add(LAST);
        return chosen;
    }
}
