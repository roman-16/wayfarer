package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.RuneStoneBlock.Rune;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class StoneCircle {
    static final int RADIUS = 9;
    private static final String KNOWN = "circle.known";
    private static final double MIDDLE = 1.6;
    private static final int CHECK_TICKS = 20;
    private static final int GLANCE = 1;
    private static final int RUNE_UP = 4;
    private static final Rune[] ROUND = {Rune.FOREST, Rune.DESERT, Rune.COAST, Rune.JUNGLE, Rune.MOUNTAINS, Rune.SNOW, Rune.BURNED_TOWN, Rune.CASTLE};
    private static final int[] TALL = {7, 6, 7, 8, 6, 7, 6, 9};

    private StoneCircle() {}

    private static BlockPos stone(ServerLevel level, BlockPos middle, int each) {
        double angle = Math.PI * 2 * (each + 0.5) / ROUND.length;
        return Land.ground(level, middle.getX() + (int) Math.round(Math.cos(angle) * RADIUS), middle.getZ() + (int) Math.round(Math.sin(angle) * RADIUS));
    }

    private static Direction inward(int each) {
        double angle = Math.PI * 2 * (each + 0.5) / ROUND.length;
        return Direction.getNearest(-Math.cos(angle), 0, -Math.sin(angle));
    }

    private static Block rock(BlockPos at) {
        return switch (Works.mix(at, 8)) {
            case 0 -> Blocks.MOSSY_COBBLESTONE;
            case 1, 2 -> Blocks.ANDESITE;
            case 3 -> Blocks.TUFF;
            default -> Blocks.STONE;
        };
    }

    static BlockPos raise(ServerLevel level, Trip.Station station) {
        BlockPos middle = Land.ground(level, station.at().getX(), station.at().getZ());
        Works.clear(level, middle.above(), RADIUS + 3, 16);
        Works.trample(level, middle, RADIUS - 2);
        for (int each = 0; each < ROUND.length; each++) {
            stands(level, middle, each);
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos ground = Land.ground(level, middle.getX() + dx, middle.getZ() + dz);
                Works.set(level, ground, dx == 0 && dz == 0 ? Things.WORN_STONE.get() : Blocks.GRAVEL);
                Works.set(level, ground.above(), Blocks.AIR);
            }
        }
        BlockPos last = stone(level, middle, ROUND.length - 1);
        BlockPos piece = Land.ground(level, last.getX(), last.getZ()).relative(inward(ROUND.length - 1), 2);
        BlockPos lies = Land.ground(level, piece.getX(), piece.getZ()).above();
        Works.set(level, lies, Things.BEAM_GLASS.get());
        return middle;
    }

    private static void stands(ServerLevel level, BlockPos middle, int each) {
        BlockPos foot = stone(level, middle, each);
        Direction inward = inward(each);
        Direction aside = Works.mix(foot, 2) == 0 ? inward.getClockWise() : inward.getCounterClockWise();
        for (int wide = 0; wide < 2; wide++) {
            BlockPos column = foot.relative(aside, wide);
            int top = TALL[each] - wide * (1 + Works.mix(column, 2));
            for (int up = -2; up <= top; up++) {
                BlockPos at = column.above(up);
                Works.set(level, at, wide == 0 && up == RUNE_UP ? Things.RUNE_STONE.get().defaultBlockState().setValue(RuneStoneBlock.RUNE, ROUND[each]).setValue(HorizontalDirectionalBlock.FACING, inward) : rock(at).defaultBlockState());
            }
            if (wide == 1) {
                Works.set(level, column.above(top + 1), Blocks.STONE_SLAB);
            }
        }
        BlockPos moss = foot.relative(inward.getOpposite());
        if (level.isEmptyBlock(moss.above())) {
            Works.set(level, moss.above(), Blocks.MOSS_CARPET);
        }
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS != 0) {
            return;
        }
        ServerLevel level = server.overworld();
        Trip trip = Trip.of(server);
        trip.station(Trip.Kind.CIRCLE).filter(Trip.Station::raised).map(Trip.Station::at).filter(middle -> Land.loaded(level, middle, RADIUS + 2)).ifPresent(middle -> {
            glows(level, middle);
            if (!trip.said(KNOWN) && Truth.of(server).known() && !Talks.about(Voice.WAYFARER)) {
                level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.position().closerThan(Vec3.atBottomCenterOf(middle.above()), MIDDLE) && !Talks.hears(player)).stream().findFirst().ifPresent(player -> {
                    trip.say(KNOWN);
                    Talks.start(Talk.everywhere(Voice.WAYFARER, server).say(Voice.DRAGON, "circle.wayfarer.where").say(Voice.DRAGON, "circle.wayfarer.know"));
                });
            }
        });
    }

    private static void glows(ServerLevel level, BlockPos middle) {
        long now = level.getDayTime();
        boolean night = Beams.strength(level, now, true) > 0;
        List<Region> regions = Regions.all(level.getServer());
        BlockPos.betweenClosedStream(middle.offset(-RADIUS - 1, -6, -RADIUS - 1), middle.offset(RADIUS + 1, 12, RADIUS + 1)).filter(at -> level.getBlockState(at).is(Things.RUNE_STONE.get())).map(BlockPos::immutable).toList().forEach(at -> {
            BlockState state = level.getBlockState(at);
            String id = state.getValue(RuneStoneBlock.RUNE).getSerializedName();
            boolean lit = night && regions.stream().anyMatch(region -> region.id().equals(id) && region.lit(now));
            if (state.getValue(RuneStoneBlock.LIT) != lit) {
                level.setBlockAndUpdate(at, state.setValue(RuneStoneBlock.LIT, lit));
            }
        });
    }

    public static boolean inMiddle(Entity entity) {
        return BlockPos.betweenClosedStream(entity.blockPosition().offset(-GLANCE, -2, -GLANCE), entity.blockPosition().offset(GLANCE, 0, GLANCE)).anyMatch(at -> entity.level().getBlockState(at).is(Things.WORN_STONE.get()));
    }
}
