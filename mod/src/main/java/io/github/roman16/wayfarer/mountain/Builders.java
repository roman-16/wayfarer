package io.github.roman16.wayfarer.mountain;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.trip.Masons;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Builders {
    private static final Masons MASONS = new Masons();
    private static final int PART_REACH = 48;

    private Builders() {}

    static Masons.Work library(Mountains mountains, Peak peak) {
        return new Masons.Work("library", peak.base(), Library.REACH, level -> Library.plan(level, peak), level -> {
            Library.furnish(level, peak);
            mountains.make();
            mountains.show(level.getServer());
        });
    }

    static Masons.Work trail(Mountains mountains, Peak peak, int part) {
        return new Masons.Work("way up, part " + (part + 1), Trail.middle(peak, part), PART_REACH, level -> Trail.plan(level, peak, part), level -> {
            Trail.stock(level, peak, part);
            mountains.lay(part);
        });
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        Mountains mountains = Mountains.of(event.getServer());
        mountains.peak().ifPresent(peak -> {
            List<Masons.Work> waiting = new ArrayList<>();
            IntStream.range(0, Trail.parts(peak)).filter(part -> !mountains.laid(part)).mapToObj(part -> trail(mountains, peak, part)).forEach(waiting::add);
            if (!mountains.made()) {
                waiting.add(library(mountains, peak));
            }
            if (!waiting.isEmpty()) {
                MASONS.tick(event.getServer().overworld(), waiting);
            }
        });
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        MASONS.forget();
    }
}
