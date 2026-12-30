package io.github.roman16.wayfarer.town;

import com.mojang.serialization.MapCodec;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Region;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Town {
    public static final int COVER = 24;
    public static final int DEPTH = 66;
    public static final int FLOORS = 6;
    public static final int GATE = 35;
    public static final int HALF = 34;
    public static final int PITCH = 12;
    public static final int WELL_HALF = 4;
    public static final Vec3i SHARD = new Vec3i(0, -PITCH * (FLOORS - 1) + 3, 0);
    static final int BOTTOM = -PITCH * (FLOORS - 1) - 4;
    static final int TOP = 17;
    private static final int GALLERY_HALF = 2;
    private static final int GALLERY_HIGH = 6;
    private static final int SILENT_FROM = 3;
    private static final int WELL_HIGH = 5;

    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Wayfarer.MODID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, Wayfarer.MODID);
    private static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS = DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, Wayfarer.MODID);
    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, Wayfarer.MODID);
    private static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE = PIECES.register("town", () -> (StructurePieceType) Piece::new);
    private static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<Placement>> PLACEMENT = PLACEMENTS.register("town", () -> () -> Placement.CODEC);
    private static final DeferredHolder<StructureType<?>, StructureType<Under>> TYPE = TYPES.register("town", () -> () -> Under.CODEC);
    private static volatile Optional<Site> built = Optional.empty();

    private Town() {}

    public static void register(IEventBus bus) {
        FEATURES.register("region_lamps", RegionLamps::new);
        FEATURES.register(bus);
        PIECES.register(bus);
        PLACEMENTS.register(bus);
        TYPES.register(bus);
    }

    public record Site(BlockPos middle, Direction gate) {
        public static final StreamCodec<ByteBuf, Site> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Site::middle, Direction.STREAM_CODEC, Site::gate, Site::new);

        public static Site at(ChunkPos chunk, int rim, Direction gate) {
            return new Site(new BlockPos(chunk.getMiddleBlockX(), rim, chunk.getMiddleBlockZ()), gate);
        }

        Rotation turn() {
            return switch (gate) {
                case EAST -> Rotation.CLOCKWISE_90;
                case SOUTH -> Rotation.CLOCKWISE_180;
                case WEST -> Rotation.COUNTERCLOCKWISE_90;
                default -> Rotation.NONE;
            };
        }

        public BlockPos at(int x, int y, int z) {
            return middle.offset(new BlockPos(x, y, z).rotate(turn()));
        }

        public BlockPos shard() {
            return at(SHARD.getX(), SHARD.getY(), SHARD.getZ());
        }

        public BlockPos gateway() {
            return middle.relative(gate, GATE);
        }

        public BoundingBox box() {
            return new BoundingBox(middle.getX() - HALF, middle.getY() + BOTTOM, middle.getZ() - HALF, middle.getX() + HALF, middle.getY() + TOP, middle.getZ() + HALF);
        }

        public int floor(int y) {
            return Mth.clamp(Math.ceilDiv(middle.getY() - y, PITCH) + 1, 1, FLOORS);
        }

        public boolean lifeless(BlockPos at) {
            return box().isInside(at) && floor(at.getY()) > SILENT_FROM;
        }
    }

    public record Way(Site site, BlockPos head) {
        public BlockPos bend() {
            Direction gate = site.gate();
            int out = gate.getAxis() == Direction.Axis.X ? Math.abs(head.getX() - site.middle().getX()) : Math.abs(head.getZ() - site.middle().getZ());
            return site.middle().relative(gate, out);
        }

        public BoundingBox well() {
            return new BoundingBox(head.getX() - WELL_HALF, site.middle().getY() - 1, head.getZ() - WELL_HALF, head.getX() + WELL_HALF, head.getY() + WELL_HIGH, head.getZ() + WELL_HALF);
        }

        private static BoundingBox tunnel(BlockPos from, BlockPos to) {
            BoundingBox line = BoundingBox.fromCorners(from, to);
            return new BoundingBox(line.minX() - GALLERY_HALF, line.minY() - 1, line.minZ() - GALLERY_HALF, line.maxX() + GALLERY_HALF, line.maxY() + GALLERY_HIGH, line.maxZ() + GALLERY_HALF);
        }

        public List<BoundingBox> boxes() {
            List<BoundingBox> boxes = new ArrayList<>(List.of(site.box()));
            boxes.add(tunnel(site.gateway(), bend()));
            boxes.add(tunnel(bend(), head.atY(site.middle().getY())));
            boxes.add(well());
            return boxes;
        }

        public boolean dark(BlockPos at) {
            return boxes().stream().anyMatch(box -> box.isInside(at));
        }

        public int bottom() {
            return site.middle().getY() + BOTTOM;
        }

        public int top() {
            return head.getY();
        }
    }

    public static boolean silent(Forest.Seen seen, BlockPos at) {
        int near = Balance.get().town().silentBlocks();
        if (seen.shard() == Region.Shard.TAKEN) {
            return seen.way().stream().flatMap(way -> way.boxes().stream()).anyMatch(box -> box.inflatedBy(near).isInside(at));
        }
        return seen.site().filter(site -> Streets.CUTS.stream().anyMatch(cut -> site.at(cut.x(), cut.y(), cut.z()).closerThan(at, cut.radius() + near))).isPresent();
    }

    public static int glow(Site site, BlockPos at) {
        Balance.Town balance = Balance.get().town();
        double away = Math.sqrt(at.distSqr(site.shard()));
        if (away > balance.regionBlocks()) {
            return 0;
        }
        return Math.max(balance.lampLeast(), balance.lampMost() - (int) (away / balance.lampBlocksPerLevel()));
    }

    public static int hung(Site site, BlockPos at) {
        int glow = glow(site, at);
        return glow == 0 ? 0 : Math.max(glow, Balance.get().town().lampHung());
    }

    public static boolean hangLamp(WorldGenLevel level, Site site, int x, int z) {
        return RegionLamps.hang(level, site, x, z);
    }

    public static Optional<Site> built() {
        return built;
    }

    public static void build(Site site) {
        built = Optional.of(site);
    }

    public static void forget() {
        built = Optional.empty();
    }

    static final class Placement extends StructurePlacement {
        private static final MapCodec<Placement> CODEC = MapCodec.unit(Placement::new);

        private Placement() {
            super(Vec3i.ZERO, FrequencyReductionMethod.DEFAULT, 1, 0, Optional.empty());
        }

        @Override
        protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int x, int z) {
            return built.filter(site -> new ChunkPos(site.middle()).equals(new ChunkPos(x, z))).isPresent();
        }

        @Override
        public StructurePlacementType<?> type() {
            return PLACEMENT.get();
        }
    }

    static final class Under extends Structure {
        private static final MapCodec<Under> CODEC = simpleCodec(Under::new);

        private Under(StructureSettings settings) {
            super(settings);
        }

        @Override
        protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
            return built.map(site -> new GenerationStub(site.middle(), builder -> builder.addPiece(new Piece(site))));
        }

        @Override
        public StructureType<?> type() {
            return TYPE.get();
        }
    }

    static final class Piece extends StructurePiece {
        private final Site site;

        private Piece(Site site) {
            super(PIECE.get(), 0, site.box());
            this.site = site;
        }

        private Piece(StructurePieceSerializationContext context, CompoundTag tag) {
            super(PIECE.get(), tag);
            this.site = new Site(BlockPos.of(tag.getLong("middle")), Direction.from2DDataValue(tag.getInt("gate")));
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.putInt("gate", site.gate().get2DDataValue());
            tag.putLong("middle", site.middle().asLong());
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox clip, ChunkPos chunk, BlockPos pivot) {
            Streets.paint(new Brush(level, clip, site));
        }
    }

}
