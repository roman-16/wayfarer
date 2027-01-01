package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.village.Village;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public final class Site {
    private static final int BRIDGE_BLOCKS = 32;
    private static final int CELLAR_BLOCKS = 20;
    private static final int CELLAR_STEEP = 5;
    private static final int FIELD_BLOCKS = 24;
    private static final int FORD_BLOCKS = 16;
    private static final int GIANT_BLOCKS = 22;
    private static final int GIANT_STEEP = 5;
    private static final int GRAVE_BLOCKS = 10;
    private static final int GRAVE_STEEP = 6;
    private static final int GROUND_HALF = 6;
    private static final int HUT_BLOCKS = 12;
    private static final int HUT_STEEP = 5;
    private static final int LIVED_TICKS = 2400;
    private static final int MEADOW_BLOCKS = 20;
    private static final int MEADOW_STEEP = 4;
    private static final int NEST_BLOCKS = 24;
    private static final int NEST_STEEP = 9;
    private static final int STAGE_BLOCKS = 24;
    private static final int STAGE_STEEP = 4;
    private static final int STREET_BLOCKS = 48;
    private static final int TOLL_BLOCKS = 20;
    private static final int TOLL_STEEP = 5;
    private static final int TOWER_BLOCKS = 16;
    private static final int TOWER_STEEP = 6;
    private static final int TREES_BLOCKS = 24;
    private static final int TREES_STEEP = 9;
    private static final int VILLAGE_BLOCKS = 48;

    private Site() {}

    static Optional<String> refused(ServerLevel level, Trip.Kind kind, Trip.Station station) {
        return switch (kind) {
            case BRIDGE -> taken(level, station.at(), BRIDGE_BLOCKS).or(() -> Bridge.fits(level, station) ? Optional.empty() : Optional.of("no stream fits there"));
            case AGREEMENT, FRIEND -> refused(level, station.at(), GRAVE_BLOCKS, GRAVE_STEEP);
            case ARCHER -> refused(level, station.at(), TREES_BLOCKS, TREES_STEEP);
            case CELLAR -> refused(level, station.at(), CELLAR_BLOCKS, CELLAR_STEEP);
            case CIRCLE -> refused(level, station.at(), MEADOW_BLOCKS, MEADOW_STEEP);
            case COUNT -> taken(level, station.at(), STREET_BLOCKS).or(() -> Doors.refuses(level, station));
            case DRAWING -> refused(level, station.at(), HUT_BLOCKS, HUT_STEEP);
            case EMBERS -> refused(level, station.at(), GRAVE_BLOCKS, GRAVE_STEEP);
            case FEVER, HEALER -> refused(level, station.at(), TOLL_BLOCKS, TREES_STEEP);
            case GIANT -> refused(level, station.at(), GIANT_BLOCKS, GIANT_STEEP);
            case GRAVE -> refused(level, station.at(), GRAVE_BLOCKS, GRAVE_STEEP);
            case KING -> taken(level, station.at(), FORD_BLOCKS).or(() -> Bridge.fits(level, station) ? Optional.empty() : Optional.of("no stream fits there"));
            case MEADOW -> refused(level, station.at(), MEADOW_BLOCKS, MEADOW_STEEP);
            case NEST -> refused(level, station.at(), NEST_BLOCKS, NEST_STEEP);
            case RAVEN -> refused(level, station.at(), HUT_BLOCKS, HUT_STEEP);
            case SISTERS -> refused(level, station.at(), TOLL_BLOCKS, TOLL_STEEP);
            case SMITHY -> refused(level, station.at(), HUT_BLOCKS, HUT_STEEP);
            case STAGE -> refused(level, station.at(), STAGE_BLOCKS, STAGE_STEEP);
            case TOWER -> refused(level, station.at(), TOWER_BLOCKS, TOWER_STEEP);
            case VILLAGE -> {
                Direction front = station.facing().getOpposite();
                yield Village.lands(station.at(), front).stream().flatMap(land -> taken(level, land, land.equals(station.at()) ? VILLAGE_BLOCKS : FIELD_BLOCKS).stream()).findFirst().or(() -> Village.refuses(level, station.at(), front));
            }
        };
    }

    public static Optional<String> refused(ServerLevel level, BlockPos at, int blocks, int steep) {
        return taken(level, at, blocks).or(() -> rough(level, at, steep));
    }

    public static Optional<String> taken(ServerLevel level, BlockPos at, int blocks) {
        for (LevelChunk chunk : chunks(level, at, blocks).toList()) {
            if (chunk.getInhabitedTime() > LIVED_TICKS) {
                return Optional.of("players live there");
            }
            if (built(level, chunk, new BoundingBox(at).inflatedBy(blocks))) {
                return Optional.of("something else stands there");
            }
        }
        return Optional.empty();
    }

    private static Stream<LevelChunk> chunks(ServerLevel level, BlockPos at, int blocks) {
        int reach = SectionPos.blockToSectionCoord(blocks) + 1;
        return ChunkPos.rangeClosed(new ChunkPos(at), reach).map(chunk -> level.getChunk(chunk.x, chunk.z));
    }

    private static boolean built(ServerLevel level, LevelChunk chunk, BoundingBox around) {
        AtomicBoolean built = new AtomicBoolean();
        chunk.getAllReferences().forEach((structure, references) -> {
            if (structure.step() == GenerationStep.Decoration.SURFACE_STRUCTURES) {
                level.structureManager().fillStartsForStructure(structure, references, start -> built.compareAndSet(false, start.getBoundingBox().intersects(around)));
            }
        });
        return built.get();
    }

    private static Optional<String> rough(ServerLevel level, BlockPos at, int steep) {
        int least = Integer.MAX_VALUE;
        int most = Integer.MIN_VALUE;
        for (int dx = -GROUND_HALF; dx <= GROUND_HALF; dx++) {
            for (int dz = -GROUND_HALF; dz <= GROUND_HALF; dz++) {
                BlockPos ground = Land.ground(level, at.getX() + dx, at.getZ() + dz);
                if (!level.getFluidState(ground).isEmpty()) {
                    return Optional.of("water runs there");
                }
                least = Math.min(least, ground.getY());
                most = Math.max(most, ground.getY());
            }
        }
        return most - least > steep ? Optional.of("the ground is too steep") : Optional.empty();
    }
}
