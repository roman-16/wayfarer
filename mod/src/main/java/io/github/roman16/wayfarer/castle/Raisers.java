package io.github.roman16.wayfarer.castle;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.castle.Castle.Stands;
import io.github.roman16.wayfarer.trip.Masons;
import io.github.roman16.wayfarer.trip.Site;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Raisers {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Masons MASONS = new Masons();
    private static final int PRUNED_UP = 40;

    private Raisers() {}

    static Masons.Work hill(Castle castle, Frame town) {
        return new Masons.Work("castle's hill", town.origin(), Hill.REACH, level -> Hill.body(level, town), level -> {
            Works.prune(level, new BoundingBox(town.origin()).inflatedBy(Hill.REACH, PRUNED_UP, Hill.REACH));
            castle.stand(Stands.HILL);
        });
    }

    static Masons.Work town(Castle castle, Frame town) {
        return new Masons.Work("castle", town.origin(), Hill.REACH, level -> town(town), level -> {
            Cellars.stock(level, town);
            castle.stand(Stands.TOWN);
        });
    }

    static Sketch town(Frame town) {
        Sketch sketch = new Sketch();
        Hill.walls(sketch, town);
        House.all().forEach(house -> Houses.stand(sketch, town, house));
        House.all().forEach(house -> Houses.furnish(sketch, town, house));
        Market.build(sketch, town);
        Keep.build(sketch, town);
        return sketch;
    }

    private static boolean taken(ServerLevel level, BlockPos at) {
        return Site.taken(level, at, Hill.REACH).filter(why -> {
            boolean moves = Scouts.elsewhere(level.getServer());
            LOGGER.info("the castle {} {}: {}", moves ? "looks for another place than" : "stays at", at.toShortString(), why);
            return moves;
        }).isPresent();
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        Castle castle = Castle.of(event.getServer());
        if (castle.place().isEmpty() || castle.stands() == Stands.TOWN) {
            return;
        }
        Frame town = castle.place().get();
        if (castle.stands() == Stands.HILL) {
            MASONS.tick(level, List.of(town(castle, town)));
        } else if (MASONS.works() || !Masons.near(level, town.origin(), Hill.REACH) || !taken(level, town.origin())) {
            MASONS.tick(level, List.of(hill(castle, town)));
        }
    }

    static void forget() {
        MASONS.forget();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
