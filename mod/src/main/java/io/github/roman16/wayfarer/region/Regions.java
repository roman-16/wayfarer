package io.github.roman16.wayfarer.region;

import io.github.roman16.wayfarer.burned.BurnedTown;
import io.github.roman16.wayfarer.castle.Castle;
import io.github.roman16.wayfarer.coast.Coast;
import io.github.roman16.wayfarer.desert.Desert;
import io.github.roman16.wayfarer.jungle.Jungle;
import io.github.roman16.wayfarer.mountain.Mountains;
import io.github.roman16.wayfarer.snow.Snow;
import io.github.roman16.wayfarer.town.Forest;
import java.util.List;
import net.minecraft.server.MinecraftServer;

public final class Regions {
    private Regions() {}

    public static List<Region> all(MinecraftServer server) {
        return List.of(BurnedTown.of(server), Castle.of(server), Coast.of(server), Desert.of(server), Forest.of(server), Jungle.of(server), Mountains.of(server), Snow.of(server));
    }

    public static int done(MinecraftServer server) {
        return (int) all(server).stream().filter(Region::done).count();
    }

    public static int carried(MinecraftServer server) {
        return (int) all(server).stream().filter(region -> region.shard() == Region.Shard.TAKEN).count();
    }
}
