package io.github.roman16.wayfarer.jungle;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.trip.Masons;
import io.github.roman16.wayfarer.trip.Works;
import java.util.List;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Builders {
    private static final Masons MASONS = new Masons();
    private static final int PRUNED = 64;
    static final int REACH = 80;

    private Builders() {}

    static Masons.Work work(Jungle jungle, Grounds grounds) {
        return new Masons.Work("temple", grounds.base(), REACH, level -> Temple.plan(level, grounds), level -> {
            Works.prune(level, BoundingBox.fromCorners(grounds.base().offset(-PRUNED, 0, -PRUNED), grounds.base().offset(PRUNED, PRUNED, PRUNED)));
            jungle.make();
            jungle.show(level.getServer());
        });
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        Jungle jungle = Jungle.of(event.getServer());
        if (!jungle.made()) {
            jungle.grounds().ifPresent(grounds -> MASONS.tick(event.getServer().overworld(), List.of(work(jungle, grounds))));
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        MASONS.forget();
    }
}
