package io.github.roman16.wayfarer.coast;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.town.TableSettingBlock;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.network.Filterable;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Harbour {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final TicketType<ChunkPos> TICKET = TicketType.create("wayfarer_coast", Comparator.comparingLong(ChunkPos::toLong), 200);
    static final int PLOT_LONG = 4;
    static final int PLOT_WIDE = 3;
    private static final double TRAIL_HALF = 1.7;
    private static final int APART = 13;
    private static final int BLOCKS_A_TICK = 1024;
    private static final int CHUNK = 16;
    private static final int COMES_BLOCKS = 256;
    private static final int EVERY_TICKS = 10;
    private static final int FOOTING = 4;
    private static final int HEADROOM = 5;
    private static final int LAWN = 14;
    private static final int PLOTS_NEAR = 10;
    private static final int PLOTS_FAR = 34;
    private static final int TENDED_CHUNKS = 5;
    private static final int TRAIL_CLEAR = 4;
    private static final int TREES = 24;

    private static Sketch sketch;
    private static List<BlockPos> plots = List.of();

    private Harbour() {}

    static void hold(ServerLevel level, Hollow hollow) {
        for (BlockPos at : List.of(hollow.middle(), hollow.cliff())) {
            ChunkPos chunk = new ChunkPos(at);
            level.getChunkSource().addRegionTicket(TICKET, chunk, reach(hollow) / CHUNK + 2, chunk);
        }
    }

    static void tend(ServerLevel level, Hollow hollow) {
        for (BlockPos at : List.of(hollow.middle(), hollow.cliff())) {
            ChunkPos chunk = new ChunkPos(at);
            level.getChunkSource().addRegionTicket(TICKET, chunk, TENDED_CHUNKS, chunk);
        }
    }

    private static int reach(Hollow hollow) {
        return Math.max(Hollow.RADIUS + CHUNK, (int) hollow.length() / 2 + CHUNK);
    }

    static boolean loaded(ServerLevel level, Hollow hollow) {
        return Land.loaded(level, hollow.middle(), reach(hollow)) && Land.loaded(level, hollow.cliff(), reach(hollow));
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Coast coast = Coast.of(server);
        if (coast.made() || coast.hollow().isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        Hollow hollow = coast.hollow().get();
        if (sketch == null) {
            int comes = server.getPlayerList().getViewDistance() * CHUNK + COMES_BLOCKS;
            if (server.getTickCount() % EVERY_TICKS != 0 || level.getPlayers(player -> hollow.near(player.blockPosition(), comes)).isEmpty()) {
                return;
            }
            hold(level, hollow);
            if (loaded(level, hollow)) {
                begin(level, hollow);
            }
            return;
        }
        if (server.getTickCount() % EVERY_TICKS == 0) {
            hold(level, hollow);
        }
        raise(level, coast, hollow, BLOCKS_A_TICK);
    }

    static void begin(ServerLevel level, Hollow hollow) {
        long started = System.nanoTime();
        sketch = new Sketch();
        fell(level, Vec3.atCenterOf(hollow.cliff()), LAWN);
        for (int along = hollow.shore(); along < hollow.length(); along += TRAIL_CLEAR) {
            fell(level, hollow.line(along, 0), TRAIL_CLEAR + 1);
        }
        dig(level, hollow);
        trail(level, hollow);
        village(hollow);
        cliff(level, hollow);
        LOGGER.info("the village behind the wall of water goes up at {}, {} blocks, planned in {} ms", hollow.middle().toShortString(), sketch.blocks().size(), (System.nanoTime() - started) / 1_000_000);
    }

    private static void fell(ServerLevel level, Vec3 around, int radius) {
        Works.clear(level, Land.ground(level, Mth.floor(around.x), Mth.floor(around.z)).above(), radius, TREES);
    }

    static void raise(ServerLevel level, Coast coast, Hollow hollow, int most) {
        if (sketch.raise(level, most)) {
            finish(level, coast, hollow);
        }
    }

    private static void finish(ServerLevel level, Coast coast, Hollow hollow) {
        level.getEntitiesOfClass(WaterAnimal.class, new AABB(hollow.middle()).inflate(Hollow.RADIUS + 1, CHUNK * 2, Hollow.RADIUS + 1), animal -> hollow.dry(animal.blockPosition(), 0)).forEach(WaterAnimal::discard);
        lectern(level, hers(hollow).at(2, 0, 3));
        coast.make(plots, Moving.beds(level, hollow));
        coast.show(level.getServer());
        sketch = null;
        LOGGER.info("the village behind the wall of water stands");
    }

    private static int ground(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1, z);
        while (at.getY() > level.getMinBuildHeight() && soft(level.getBlockState(at))) {
            at.move(Direction.DOWN);
        }
        return at.getY();
    }

    private static boolean soft(BlockState state) {
        return state.isAir() || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || state.canBeReplaced() || !state.getFluidState().isEmpty();
    }

    private static Block bed(BlockPos at) {
        int mix = Works.mix(at, 13);
        return mix == 0 ? Blocks.GRAVEL : mix == 1 ? Blocks.SANDSTONE : mix == 2 ? Blocks.CLAY : Blocks.SAND;
    }

    private static Block trodden(BlockPos at) {
        int mix = Works.mix(at, 8);
        return mix < 4 ? Blocks.GRAVEL : mix < 6 ? Blocks.COARSE_DIRT : mix == 6 ? Blocks.PACKED_MUD : Blocks.SAND;
    }

    private static void column(ServerLevel level, BlockPos top, Block skin) {
        int ground = ground(level, top.getX(), top.getZ());
        int from = Math.max(Hollow.SEA + 1, level.getHeight(Heightmap.Types.WORLD_SURFACE, top.getX(), top.getZ()));
        for (int y = Math.min(from, top.getY() + TREES); y > top.getY(); y--) {
            if (!level.isEmptyBlock(top.atY(y))) {
                sketch.set(top.atY(y), Blocks.AIR);
            }
        }
        for (int y = Math.min(ground, top.getY() - 1); y < top.getY(); y++) {
            sketch.set(top.atY(y), Blocks.SANDSTONE);
        }
        sketch.set(top, skin);
    }

    private static void dig(ServerLevel level, Hollow hollow) {
        BlockPos middle = hollow.middle();
        int reach = Hollow.RADIUS + CHUNK / 2;
        for (int x = middle.getX() - reach; x <= middle.getX() + reach; x++) {
            for (int z = middle.getZ() - reach; z <= middle.getZ() + reach; z++) {
                if (hollow.out(x + 0.5, z + 0.5) < 1) {
                    BlockPos top = new BlockPos(x, middle.getY(), z);
                    column(level, top, bed(top));
                }
            }
        }
        for (int x = Math.min(middle.getX(), hollow.cliff().getX()) - CHUNK; x <= Math.max(middle.getX(), hollow.cliff().getX()) + CHUNK; x++) {
            for (int z = Math.min(middle.getZ(), hollow.cliff().getZ()) - CHUNK; z <= Math.max(middle.getZ(), hollow.cliff().getZ()) + CHUNK; z++) {
                if (hollow.out(x + 0.5, z + 0.5) >= 1 && hollow.path(x + 0.5, z + 0.5)) {
                    BlockPos top = new BlockPos(x, hollow.slope(hollow.along(x + 0.5, z + 0.5)), z);
                    column(level, top, Math.abs(hollow.aside(x + 0.5, z + 0.5)) < TRAIL_HALF + 0.5 ? trodden(top) : bed(top));
                }
            }
        }
    }

    static int[] climb(ServerLevel level, Hollow hollow) {
        int last = (int) hollow.length();
        int[] heights = new int[last + 1];
        int height = Hollow.SEA;
        for (int along = hollow.shore(); along <= last; along++) {
            Vec3 at = hollow.line(along, 0);
            height = Mth.clamp(Math.max(Hollow.SEA, ground(level, Mth.floor(at.x), Mth.floor(at.z))), height - 1, height + 1);
            heights[along] = height;
        }
        for (int along = last - 1; along >= hollow.shore(); along--) {
            heights[along] = Mth.clamp(heights[along], heights[along + 1] - 1, heights[along + 1] + 1);
        }
        return heights;
    }

    private static void trail(ServerLevel level, Hollow hollow) {
        int[] heights = climb(level, hollow);
        BlockPos middle = hollow.middle();
        BlockPos cliff = hollow.cliff();
        for (int x = Math.min(middle.getX(), cliff.getX()) - FOOTING; x <= Math.max(middle.getX(), cliff.getX()) + FOOTING; x++) {
            for (int z = Math.min(middle.getZ(), cliff.getZ()) - FOOTING; z <= Math.max(middle.getZ(), cliff.getZ()) + FOOTING; z++) {
                double along = hollow.along(x + 0.5, z + 0.5);
                double aside = Math.abs(hollow.aside(x + 0.5, z + 0.5));
                if (along < hollow.shore() || along >= heights.length || aside > TRAIL_HALF) {
                    continue;
                }
                BlockPos top = new BlockPos(x, heights[(int) along], z);
                int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                for (int y = Math.min(surface, top.getY() + HEADROOM + TREES); y > top.getY(); y--) {
                    BlockState there = level.getBlockState(top.atY(y));
                    if (!there.isAir() && (y <= top.getY() + HEADROOM || !soft(there))) {
                        sketch.set(top.atY(y), Blocks.AIR);
                    }
                }
                for (int y = Math.min(ground(level, x, z), top.getY()); y < top.getY(); y++) {
                    sketch.set(top.atY(y), Blocks.COBBLESTONE);
                }
                if (level.getFluidState(top).isEmpty() || top.getY() > Hollow.SEA - 1) {
                    sketch.set(top, trodden(top));
                }
            }
        }
    }

    static Frame square(Hollow hollow) {
        return new Frame(hollow.middle().above(), hollow.gate());
    }

    static Frame hers(Hollow hollow) {
        Frame square = square(hollow);
        return new Frame(square.at(0, 0, -(int) hollow.wall(square.back()) + 4), square.front());
    }

    static Frame childs(Hollow hollow) {
        Frame square = square(hollow);
        return new Frame(square.at(14, 0, -5), square.left());
    }

    static Frame twins(Hollow hollow) {
        Frame square = square(hollow);
        return new Frame(square.at(-14, 0, -6), square.right());
    }

    static Frame builders(Hollow hollow) {
        Frame square = square(hollow);
        return new Frame(square.at(13, 0, 10), square.left());
    }

    static Frame guests(Hollow hollow) {
        Frame square = square(hollow);
        return new Frame(square.at(-13, 0, 9), square.right());
    }

    static BlockPos fire(Hollow hollow) {
        return square(hollow).at(-7, 0, 7);
    }

    static BlockPos shard(Hollow hollow) {
        return square(hollow).at(0, 1, 0);
    }

    static BlockPos cliffFire(ServerLevel level, Hollow hollow) {
        BlockPos near = hollow.cliff();
        BlockPos ground = Land.ground(level, near.getX(), near.getZ());
        return level.getBlockState(ground).is(Blocks.CAMPFIRE) ? ground : ground.above();
    }

    private static void walk(Hollow hollow, BlockPos from, BlockPos to) {
        double length = Math.sqrt(from.distSqr(to));
        for (double along = 0; along <= length; along += 0.5) {
            double x = Mth.lerp(along / length, from.getX(), to.getX()) + Math.sin(along * 0.5) * 0.6;
            double z = Mth.lerp(along / length, from.getZ(), to.getZ()) + Math.cos(along * 0.5) * 0.6;
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = 0; dz <= 1; dz++) {
                    BlockPos at = new BlockPos(Mth.floor(x) + dx, hollow.middle().getY(), Mth.floor(z) + dz);
                    if (sketch.planned(at).is(Blocks.SAND) || sketch.planned(at).is(Blocks.SANDSTONE) || sketch.planned(at).is(Blocks.CLAY)) {
                        sketch.set(at, trodden(at));
                    }
                }
            }
        }
    }

    private static void village(Hollow hollow) {
        Frame square = square(hollow);
        BlockPos middle = hollow.middle();
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-6, 0, -6), middle.offset(6, 0, 6))) {
            if (Math.hypot(at.getX() - middle.getX(), at.getZ() - middle.getZ()) < 5 + Works.mix(at, 3) * 0.7) {
                sketch.set(at, trodden(at));
            }
        }
        Vec3 mouth = hollow.line(Hollow.RADIUS, 0);
        walk(hollow, middle, BlockPos.containing(mouth.x, middle.getY(), mouth.z));
        for (Frame boat : List.of(hers(hollow), childs(hollow), twins(hollow), builders(hollow), guests(hollow))) {
            walk(hollow, middle, boat.at(0, -1, Boats.FRONT + 1));
        }
        Boats boats = new Boats(sketch, hollow);
        boats.hers(hers(hollow), 4);
        boats.childs(childs(hollow));
        boats.twins(twins(hollow));
        boats.builders(builders(hollow));
        boats.guests(guests(hollow));
        table(square);
        hearth(square, fire(hollow));
        for (int[] post : new int[][] {{4, 5}, {-4, -5}, {5, -8}, {-5, 14}, {5, 16}}) {
            BlockPos foot = square.at(post[0], 0, post[1]);
            if (hollow.out(foot.getX() + 0.5, foot.getZ() + 0.5) < 0.95) {
                sketch.set(foot, Blocks.SPRUCE_FENCE);
                sketch.set(foot.above(), Blocks.SPRUCE_FENCE);
                sketch.set(foot.above(2), Blocks.LANTERN);
            }
        }
        strew(hollow);
    }

    private static void table(Frame square) {
        for (int out = -3; out <= 3; out++) {
            for (int right = -1; right <= 1; right++) {
                sketch.set(square.at(right, 0, out), Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
            }
            if (Math.abs(out) < 3) {
                for (int side = -1; side <= 1; side += 2) {
                    sketch.set(square.at(side * 2, 0, out), Sketch.stairs(out % 2 == 0 ? Blocks.SPRUCE_STAIRS : Blocks.DARK_OAK_STAIRS, side > 0 ? square.right() : square.left()));
                    sketch.set(square.at(side, 1, out), Things.TABLE_SETTING.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, side > 0 ? square.left() : square.right())
                            .setValue(TableSettingBlock.FOOD, out == 0 ? TableSettingBlock.Food.BREAD : Works.mix(square.at(side, 1, out), 3) == 0 ? TableSettingBlock.Food.EMPTY : TableSettingBlock.Food.STEW));
                }
            }
        }
        for (int out = -3; out <= 3; out += 6) {
            sketch.set(square.at(0, 1, out), Blocks.WHITE_CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
        }
        sketch.set(square.at(0, 1, 0), Things.COAST_SHARD.get());
    }

    private static void hearth(Frame square, BlockPos fire) {
        sketch.set(fire, Blocks.CAMPFIRE);
        for (int side = -1; side <= 1; side += 2) {
            for (int step = -1; step <= 1; step++) {
                BlockPos seat = fire.relative(square.right(), side * 3).relative(square.front(), step);
                if (side < 0 || step != 0) {
                    sketch.set(seat, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, square.front().getAxis()));
                }
            }
        }
        sketch.set(fire.relative(square.front(), 3), Blocks.CAULDRON);
    }

    private static void strew(Hollow hollow) {
        BlockPos middle = hollow.middle();
        int reach = Hollow.RADIUS + 2;
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-reach, 1, -reach), middle.offset(reach, 1, reach))) {
            double out = hollow.out(at.getX() + 0.5, at.getZ() + 0.5);
            if (out > 0.97 || out < 0.35 || hollow.path(at.getX() + 0.5, at.getZ() + 0.5) || !sketch.planned(at.below()).is(Blocks.SAND) || !sketch.planned(at).isAir()) {
                continue;
            }
            int mix = Works.mix(at, 96);
            if (mix < 2) {
                sketch.set(at, Things.SMALL_STONE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.from2DDataValue(mix)));
            } else if (mix < 5 && out > 0.6) {
                Block coral = List.of(Blocks.DEAD_TUBE_CORAL_FAN, Blocks.DEAD_BRAIN_CORAL_FAN, Blocks.DEAD_HORN_CORAL_FAN).get(mix - 2);
                sketch.set(at, coral.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, false));
            } else if (mix == 5 && out > 0.7) {
                sketch.set(at, Blocks.DEAD_BUSH);
            }
        }
    }

    private static void cliff(ServerLevel level, Hollow hollow) {
        BlockPos middle = hollow.cliff();
        BlockPos fire = cliffFire(level, hollow);
        sketch.set(fire, Blocks.CAMPFIRE);
        Direction gate = hollow.gate();
        for (Direction side : new Direction[] {gate, gate.getClockWise(), gate.getCounterClockWise()}) {
            for (int step = 0; step <= 1; step++) {
                BlockPos seat = fire.relative(side, 3).relative(side.getClockWise(), step);
                sketch.set(Land.ground(level, seat.getX(), seat.getZ()).above(), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, side.getClockWise().getAxis()));
            }
        }
        plots = plots(level, hollow);
        plots.forEach(plot -> stake(level, plot));
        BlockPos desk = fire.relative(gate, 1).relative(gate.getClockWise(), 5);
        sketch.set(Land.ground(level, desk.getX(), desk.getZ()).above(), Blocks.CARTOGRAPHY_TABLE);
    }

    private static int rough(ServerLevel level, BlockPos at) {
        int[] heights = IntStream.rangeClosed(-PLOT_LONG, PLOT_LONG).flatMap(dx -> IntStream.rangeClosed(-PLOT_LONG, PLOT_LONG).map(dz -> {
            BlockPos ground = Land.ground(level, at.getX() + dx, at.getZ() + dz);
            return level.getFluidState(ground).isEmpty() ? ground.getY() : -CHUNK;
        })).toArray();
        return IntStream.of(heights).max().orElse(0) - IntStream.of(heights).min().orElse(0);
    }

    private static List<BlockPos> plots(ServerLevel level, Hollow hollow) {
        BlockPos middle = hollow.cliff();
        record Plot(BlockPos at, double worth) {}
        List<Plot> spots = new ArrayList<>();
        for (int dx = -PLOTS_FAR; dx <= PLOTS_FAR; dx += 3) {
            for (int dz = -PLOTS_FAR; dz <= PLOTS_FAR; dz += 3) {
                BlockPos at = middle.offset(dx, 0, dz);
                double away = Math.hypot(dx, dz);
                boolean trail = hollow.along(at.getX(), at.getZ()) < hollow.length() + 2 && Math.abs(hollow.aside(at.getX(), at.getZ())) < PLOT_LONG + 3;
                if (away >= PLOTS_NEAR && away <= PLOTS_FAR && !trail && level.isLoaded(at)) {
                    spots.add(new Plot(Land.ground(level, at.getX(), at.getZ()), rough(level, at) * 4 + away / 4));
                }
            }
        }
        List<BlockPos> chosen = new ArrayList<>();
        spots.stream().sorted(Comparator.comparingDouble(Plot::worth)).forEach(plot -> {
            if (chosen.size() < Family.values().length && chosen.stream().allMatch(other -> Math.max(Math.abs(other.getX() - plot.at().getX()), Math.abs(other.getZ() - plot.at().getZ())) >= APART)) {
                chosen.add(plot.at());
            }
        });
        return List.copyOf(chosen);
    }

    private static void stake(ServerLevel level, BlockPos plot) {
        Works.clear(level, plot.above(), PLOT_LONG + 1, TREES);
        for (int dx = -PLOT_LONG; dx <= PLOT_LONG; dx++) {
            for (int dz = -PLOT_WIDE; dz <= PLOT_WIDE; dz++) {
                boolean edge = Math.abs(dx) == PLOT_LONG || Math.abs(dz) == PLOT_WIDE;
                BlockPos ground = Land.ground(level, plot.getX() + dx, plot.getZ() + dz);
                for (int up = 2; up >= 1; up--) {
                    BlockState plant = level.getBlockState(ground.above(up));
                    if (!plant.isAir() && soft(plant) && plant.getFluidState().isEmpty()) {
                        sketch.set(ground.above(up), Blocks.AIR);
                    }
                }
                if (edge && level.getBlockState(ground).is(BlockTags.DIRT)) {
                    sketch.set(ground, Works.mix(ground, 3) == 0 ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH);
                }
                if (Math.abs(dx) == PLOT_LONG && Math.abs(dz) == PLOT_WIDE) {
                    sketch.set(ground.above(), Blocks.SPRUCE_FENCE);
                }
            }
        }
    }

    private static void lectern(ServerLevel level, BlockPos at) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> pages = IntStream.rangeClosed(1, 3).mapToObj(page -> Filterable.passThrough((Component) Component.translatable("book.wayfarer.cliff." + page))).toList();
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("The Cliff, on Sundays"), "Grandpa", 0, pages, true));
        LecternBlock.tryPlaceBook(null, level, at, level.getBlockState(at), book);
    }

    static boolean visited(ServerLevel level, Hollow hollow, int blocks) {
        return level.players().stream().anyMatch(player -> player.isAlive() && !player.isSpectator() && (player.blockPosition().closerThan(hollow.middle(), blocks) || player.blockPosition().closerThan(hollow.cliff(), blocks)));
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        plots = List.of();
        sketch = null;
    }
}
