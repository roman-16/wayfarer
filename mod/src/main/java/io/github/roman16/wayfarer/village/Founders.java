package io.github.roman16.wayfarer.village;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Masons;
import io.github.roman16.wayfarer.trip.Shift;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Founders {
    private static final Masons MASONS = new Masons();
    private static final int AT_ONCE = 4096;
    private static final int PRUNED_UP = 32;
    private static final int SLICE = 4;

    private static Shift shift;

    private Founders() {}

    static Masons.Work village(Village village, Frame frame) {
        return new Masons.Work("village", frame.origin(), Plan.REACH, level -> Plan.village(level, frame), level -> {
            Works.prune(level, new BoundingBox(frame.origin()).inflatedBy(Plan.REACH, PRUNED_UP, Plan.REACH));
            village.made();
        });
    }

    static Masons.Work field(Village village, Frame frame) {
        return new Masons.Work("village's field", Plan.field(frame), Plan.FIELD_REACH, level -> Plan.field(level, frame), level -> village.makeField());
    }

    static Masons.Work road(Village village, Frame frame) {
        return new Masons.Work("village's road", Plan.road(frame), Plan.ROAD_REACH, level -> Plan.road(level, frame), level -> village.makeRoad(Plan.cart(level, frame)));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        Village village = Village.of(event.getServer());
        if (village.place().isEmpty()) {
            return;
        }
        Frame frame = village.place().get();
        List<Masons.Work> waiting = new ArrayList<>();
        if (village.standing().isEmpty()) {
            waiting.add(village(village, frame));
        } else {
            if (!village.fieldMade()) {
                waiting.add(field(village, frame));
            }
            if (!village.roadMade()) {
                waiting.add(road(village, frame));
            }
        }
        if (!waiting.isEmpty()) {
            MASONS.tick(level, waiting);
            return;
        }
        if (village.plants(level.getDayTime()) && Land.loaded(level, Plan.field(frame), Plan.FIELD)) {
            Plan.planted(level, frame).raise(level, Integer.MAX_VALUE);
            village.planted();
        }
        if (Land.loaded(level, frame.origin(), Plan.REACH)) {
            works(level, village, frame);
        }
    }

    private static void works(ServerLevel level, Village village, Frame frame) {
        if (village.burned()) {
            if (!village.charred() && !DragonNight.burns() && burn(level, village, frame, 1)) {
                village.chars();
            }
            if (village.glows() && !DragonNight.burns()) {
                glow(level, village, frame, Integer.MAX_VALUE, false);
            }
            return;
        }
        if (!village.builds()) {
            return;
        }
        double share = Shift.share(level, village.helpedAt());
        if (share <= 0) {
            return;
        }
        if (shift == null) {
            shift = new Shift(level, village.lowers() ? Plan.lowered(frame) : Plan.grown(frame, village.size().next()), Comparator.comparingInt(at -> village.lowers() ? -at.getY() : at.getY()));
        }
        boolean done = shift.lay(level, share, AT_ONCE);
        if (share < 1) {
            shift.hammer(level);
        }
        if (done) {
            shift = null;
            if (village.lowers()) {
                village.lowered();
            } else {
                village.grows();
                Townsfolk.comes(level, village, frame);
                if (village.size() == Village.Size.MARKET) {
                    Merchant.arrives(level, village, frame);
                }
            }
        }
    }

    static boolean burn(ServerLevel level, Village village, Frame frame, double share) {
        if (shift == null) {
            Comparator<BlockPos> first = Comparator.comparingInt(at -> -along(frame, at) / SLICE);
            shift = new Shift(level, Plan.burnt(level, frame, village.size()), first.thenComparing(Comparator.comparingInt((BlockPos at) -> at.getY()).reversed()));
        }
        boolean done = shift.lay(level, share, AT_ONCE);
        if (done) {
            shift = null;
        }
        return done;
    }

    static void glow(ServerLevel level, Village village, Frame frame, int front, boolean now) {
        if (village.glows() != now) {
            village.glow(now);
        }
        for (BlockPos at : Plan.glow(frame, village.size())) {
            BlockState state = level.getBlockState(at);
            if (now ? state.isAir() && along(frame, at) >= front : state.is(Blocks.LIGHT)) {
                level.setBlockAndUpdate(at, now ? Blocks.LIGHT.defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
        }
    }

    static int along(Frame frame, BlockPos at) {
        BlockPos off = at.subtract(frame.origin());
        return off.getX() * frame.front().getStepX() + off.getZ() * frame.front().getStepZ();
    }

    static void forget() {
        MASONS.forget();
        shift = null;
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
