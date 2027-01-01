package io.github.roman16.wayfarer.snow;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.trip.Masons;
import java.util.ArrayList;
import java.util.List;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Builders {
    private static final Masons MASONS = new Masons();

    private Builders() {}

    static Masons.Work lake(Snow snow, Tarn tarn) {
        return new Masons.Work("frozen lake", tarn.lake(), Lake.REACH, level -> Lake.plan(level, tarn), level -> {
            Lake.stock(level, tarn);
            Climes.lake(level, tarn);
            snow.makeLake();
            snow.show(level.getServer());
        });
    }

    static Masons.Work glen(Snow snow, Tarn tarn) {
        return new Masons.Work("snowed-in valley", tarn.glen(), Glen.REACH, level -> Glen.plan(level, tarn), level -> {
            Glen.furnish(level, tarn);
            Climes.glen(level, tarn, false);
            snow.makeGlen();
        });
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        Snow snow = Snow.of(event.getServer());
        List<Masons.Work> waiting = new ArrayList<>();
        snow.tarn().ifPresent(tarn -> {
            if (snow.glen().isEmpty()) {
                waiting.add(glen(snow, tarn));
            }
            if (snow.lake().isEmpty()) {
                waiting.add(lake(snow, tarn));
            }
        });
        if (!waiting.isEmpty()) {
            MASONS.tick(event.getServer().overworld(), waiting);
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        MASONS.forget();
    }
}
