package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.trip.Cottages.Cottage;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

final class Sickroom {
    private static final int CLEARED = 14;
    private static final int HEALERS = 14;
    private static final int HOME = 12;
    private static final int TALL = 16;

    private Sickroom() {}

    static Cottage home(Trip.Station station) {
        return new Cottage(new Frame(station.at(), station.facing().getOpposite()), HOME, 4, 4);
    }

    static Cottage healers(Trip.Station station) {
        return new Cottage(new Frame(station.at(), station.facing().getOpposite()), HEALERS, 5, 4);
    }

    static BlockPos pillow(Cottage cottage) {
        return cottage.bed();
    }

    static BlockPos beside(Cottage cottage) {
        return cottage.frame().at(3 - cottage.wide(), 1, 2 - cottage.deep());
    }

    private static Trip.Station level(ServerLevel level, Trip.Station station) {
        BlockPos base = Land.ground(level, station.at().getX(), station.at().getZ());
        Works.clear(level, base.above(), CLEARED, TALL);
        return new Trip.Station(base, station.facing(), true);
    }

    static BlockPos raiseHome(ServerLevel level, Trip.Station station) {
        Trip.Station stands = level(level, station);
        Cottage cottage = home(stands);
        Frame frame = cottage.frame();
        Cottages.ground(level, cottage);
        Cottages.stand(level, cottage);
        Works.set(level, beside(cottage).relative(frame.right()), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, LayeredCauldronBlock.MAX_FILL_LEVEL));
        Works.set(level, frame.at(0, 1, 0), Blocks.AIR);
        Works.set(level, frame.at(1, 1, 0), Blocks.WHITE_CARPET);
        Works.set(level, frame.at(1 - cottage.wide(), 1, 4 - cottage.deep()), Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        Works.set(level, frame.at(1 - cottage.wide(), 2, 4 - cottage.deep()), Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true));
        for (int post : new int[] {-3, 0, 3}) {
            BlockPos foot = Land.ground(level, frame.at(post, 0, cottage.deep() + 5).getX(), frame.at(post, 0, cottage.deep() + 5).getZ());
            Works.set(level, foot.above(), Blocks.OAK_FENCE);
            Works.set(level, foot.above(2), Blocks.OAK_FENCE);
        }
        for (int right = -2; right <= 2; right++) {
            BlockPos foot = Land.ground(level, frame.at(right, 0, cottage.deep() + 5).getX(), frame.at(right, 0, cottage.deep() + 5).getZ());
            if (right != 0) {
                Works.set(level, foot.above(2), Math.floorMod(right, 2) == 0 ? Blocks.WHITE_WOOL : Blocks.LIGHT_GRAY_WOOL);
            }
        }
        return stands.at();
    }

    static BlockPos raiseHealers(ServerLevel level, Trip.Station station) {
        Trip.Station stands = level(level, station);
        Cottage cottage = healers(stands);
        Frame frame = cottage.frame();
        int deep = cottage.deep();
        int wide = cottage.wide();
        Cottages.ground(level, cottage);
        Cottages.stand(level, cottage);
        Works.set(level, frame.at(wide - 1, 1, 1 - deep), Blocks.BREWING_STAND);
        Works.set(level, frame.at(wide - 1, 1, 2 - deep), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        Works.set(level, frame.at(wide - 1, 2, 2 - deep), Blocks.POTTED_DANDELION);
        Works.set(level, frame.at(wide - 2, 1, 1 - deep), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, LayeredCauldronBlock.MAX_FILL_LEVEL));
        for (int right = 1 - wide; right < wide; right += 2) {
            Works.set(level, frame.at(right, 3, deep - 1), Blocks.CAVE_VINES.defaultBlockState().setValue(BlockStateProperties.BERRIES, right % 3 == 0));
        }
        BlockPos[] pots = {frame.at(2 - wide, 1, deep - 1), frame.at(1 - wide, 1, deep - 1), frame.at(1 - wide, 1, deep - 2)};
        Block[] herbs = {Blocks.POTTED_AZURE_BLUET, Blocks.POTTED_FERN, Blocks.POTTED_ALLIUM};
        for (int each = 0; each < pots.length; each++) {
            Works.set(level, pots[each], herbs[each]);
        }
        Block[] beds = {Blocks.DANDELION, Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY, Blocks.ALLIUM, Blocks.DANDELION, Blocks.LILY_OF_THE_VALLEY};
        for (int right = -wide; right <= wide; right++) {
            for (int out = deep + 4; out <= deep + 6; out++) {
                if (Math.abs(right) < 2) {
                    continue;
                }
                BlockPos at = frame.at(right, 0, out);
                BlockPos ground = Land.ground(level, at.getX(), at.getZ());
                if (Math.abs(ground.getY() - frame.origin().getY()) < 3 && level.getBlockState(ground).is(BlockTags.DIRT) && level.getBlockState(ground.above()).canBeReplaced()) {
                    Works.set(level, ground.above(), beds[Math.floorMod(right * 2 + out, beds.length)]);
                }
            }
        }
        BlockPos fire = Land.ground(level, frame.at(wide + 3, 0, 3).getX(), frame.at(wide + 3, 0, 3).getZ());
        Works.set(level, fire, Blocks.HAY_BLOCK);
        Works.set(level, fire.above(), Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.SIGNAL_FIRE, true));
        return stands.at();
    }
}
