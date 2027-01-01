package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.LateRegion;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.talk.Talks;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Risings {
    private static final int CHECK_TICKS = 20;
    private static final float DARK = 0.5f;

    private Risings() {}

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS != 0) {
            return;
        }
        Trip trip = Trip.of(server);
        long time = server.overworld().getDayTime();
        for (Region region : Regions.all(server)) {
            if (!(region instanceof LateRegion late) || late.beam().isEmpty()) {
                continue;
            }
            late.rise(Regions.done(server), time);
            String told = late.id() + ".risen";
            if (!trip.said(told) && late.risen(time) && !late.done() && Beams.strength(server.overworld()) > DARK) {
                trip.say(told);
                Talks.narrate(server, "beam.wayfarer." + late.id() + ".rises");
            }
        }
    }
}
