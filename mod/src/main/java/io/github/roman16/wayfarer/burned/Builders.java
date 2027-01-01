package io.github.roman16.wayfarer.burned;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.burned.BurnedTown.Stands;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Masons;
import io.github.roman16.wayfarer.trip.Shift;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Builders {
    private static final Masons MASONS = new Masons();
    private static final int AT_ONCE = 4096;
    private static final int CAMP_HOMES = 3;
    private static final int PRUNED_UP = 40;
    private static final int UNSEEN_BLOCKS = 192;

    private static Shift shift;
    private static long since = -1;

    private Builders() {}

    static Masons.Work town(BurnedTown town, Frame frame, boolean risen) {
        return new Masons.Work("burned town", frame.origin(), Streets.REACH, level -> whole(level, town, frame, risen), level -> {
            Works.prune(level, new BoundingBox(frame.origin()).inflatedBy(Streets.REACH, PRUNED_UP, Streets.REACH));
            Cellars.stock(level, frame);
            town.stand(risen ? Stands.TOWN : Stands.CAMP);
        });
    }

    private static Sketch whole(ServerLevel level, BurnedTown town, Frame frame, boolean risen) {
        Sketch sketch = new Sketch();
        Ground ground = new Ground(level, frame);
        Streets.city(level, sketch, frame, ground);
        for (Lot lot : Lot.city()) {
            BlockPos at = frame.at(lot.right(), 0, lot.out());
            Frame ruin = new Frame(at.atY(ground.height(lot.right(), lot.out())), lot.side().of(frame));
            Ruins.stand(sketch, ruin, lot, (int) (5 + lot.kind() / 13 % 9 - Math.max(0, Math.hypot(lot.right(), lot.out()) - 70) * 0.2));
        }
        middle(level, sketch, town, frame, risen);
        return sketch;
    }

    private static void middle(ServerLevel level, Sketch sketch, BurnedTown town, Frame frame, boolean risen) {
        Streets.middle(level, sketch, frame);
        for (Lot lot : Lot.homes()) {
            if (risen || lot.kind() < CAMP_HOMES) {
                Timber.build(sketch, frame, lot);
            } else {
                Ruins.stand(sketch, lot.frame(frame), lot, 4 + lot.kind() % 5);
            }
        }
        if (risen) {
            Square.rebuilt(sketch, frame);
        } else {
            Square.camp(sketch, frame);
        }
        Belfry.raise(sketch, frame, town, risen);
    }

    static Sketch middle(ServerLevel level, BurnedTown town, Frame frame, boolean risen) {
        Sketch sketch = new Sketch();
        middle(level, sketch, town, frame, risen);
        return sketch;
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        BurnedTown town = BurnedTown.of(event.getServer());
        if (town.place().isEmpty() || town.stands() == Stands.TOWN) {
            return;
        }
        Frame frame = town.place().get();
        boolean risen = town.risen(level.getDayTime());
        if (town.stands() == Stands.NOTHING) {
            MASONS.tick(level, List.of(town(town, frame, risen)));
        } else if (risen && Land.loaded(level, frame.origin(), Streets.FLAT)) {
            rebuild(level, town, frame);
        }
    }

    private static void rebuild(ServerLevel level, BurnedTown town, Frame frame) {
        boolean seen = level.players().stream().filter(LivingEntity::isAlive).anyMatch(player -> player.position().closerThan(Vec3.atCenterOf(frame.origin()), UNSEEN_BLOCKS));
        since = since < 0 ? level.getDayTime() : since;
        double share = seen ? Shift.share(level, since) : 1;
        if (share <= 0) {
            return;
        }
        if (shift == null) {
            shift = new Shift(level, middle(level, town, frame, true), Comparator.comparingInt(BlockPos::getY));
        }
        boolean done = shift.lay(level, share, AT_ONCE);
        if (seen) {
            shift.hammer(level);
        }
        if (done) {
            forget();
            town.stand(Stands.TOWN);
            Townspeople.hush(level, frame);
        }
    }

    static void forget() {
        MASONS.forget();
        shift = null;
        since = -1;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
