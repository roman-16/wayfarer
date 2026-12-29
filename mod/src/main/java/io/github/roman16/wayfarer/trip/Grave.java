package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.SlabType;

final class Grave {
    private static final int BOOK_SLOT = 12;
    private static final int PAGES = 4;
    private static final int RING = 4;
    private static final int SCALE_SLOT = 14;
    private static final int TRUNK = 8;

    private Grave() {}

    static void raise(ServerLevel level, Trip.Station station) {
        BlockPos middle = Land.ground(level, station.at().getX(), station.at().getZ());
        Direction facing = station.facing().getOpposite();
        Direction side = facing.getClockWise();
        Works.clear(level, middle.above(), RING + 2, TRUNK * 3);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos ground = Land.ground(level, middle.getX() + side.getStepX() * dx + facing.getStepX() * dz, middle.getZ() + side.getStepZ() * dx + facing.getStepZ() * dz);
                Works.set(level, ground.above(), Blocks.AIR);
                Works.set(level, ground, Works.mix(ground, 4) == 0 ? Blocks.PODZOL : Blocks.COARSE_DIRT);
            }
        }
        headstone(level, middle.relative(facing.getOpposite(), 2), side);
        mound(level, middle, facing);
        barrel(level, middle.relative(side, 2).relative(facing.getOpposite(), 1));
        ring(level, middle);
        tree(level, middle.relative(side.getOpposite(), 3).relative(facing.getOpposite(), 3), side);
    }

    private static BlockPos top(ServerLevel level, BlockPos near) {
        return Land.ground(level, near.getX(), near.getZ()).above();
    }

    private static void headstone(ServerLevel level, BlockPos near, Direction side) {
        BlockPos foot = top(level, near);
        Works.set(level, foot, Blocks.CHISELED_STONE_BRICKS);
        Works.set(level, foot.above(), Blocks.MOSSY_STONE_BRICKS);
        Works.set(level, foot.above(2), Blocks.STONE_BRICK_SLAB);
        for (Direction out : new Direction[] {side, side.getOpposite()}) {
            Works.join(level, top(level, near.relative(out)), Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState());
        }
    }

    private static void mound(ServerLevel level, BlockPos middle, Direction facing) {
        for (int along = -1; along <= 1; along++) {
            BlockPos at = top(level, middle.relative(facing, along));
            Works.set(level, at, (along == 0 ? Blocks.MOSSY_COBBLESTONE_SLAB : Blocks.COBBLESTONE_SLAB).defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        }
        BlockPos flowers = top(level, middle.relative(facing, 2));
        Works.set(level, flowers.below(), Blocks.PODZOL);
        Works.set(level, flowers, Blocks.LILY_OF_THE_VALLEY);
    }

    private static void barrel(ServerLevel level, BlockPos near) {
        BlockPos at = top(level, near);
        level.setBlockAndUpdate(at, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        if (level.getBlockEntity(at) instanceof BarrelBlockEntity barrel) {
            barrel.setItem(BOOK_SLOT, page());
            barrel.setItem(SCALE_SLOT, new ItemStack(Things.DRAGON_SCALE.get()));
        }
    }

    static ItemStack page() {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> pages = IntStream.rangeClosed(1, PAGES)
                .mapToObj(page -> Filterable.passThrough((Component) Component.translatable("book.wayfarer.ansel." + page))).toList();
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Ansel's Last Page"), "Ansel", 0, pages, true));
        return book;
    }

    private static void ring(ServerLevel level, BlockPos middle) {
        for (int step = 0; step < 16; step++) {
            double angle = Math.PI * 2 * step / 16;
            if (step % 5 == 2 || step % 7 == 3) {
                continue;
            }
            BlockPos at = top(level, middle.offset((int) Math.round(Math.cos(angle) * RING), 0, (int) Math.round(Math.sin(angle) * RING)));
            Block stone = step % 3 == 0 ? Blocks.MOSSY_COBBLESTONE : step % 3 == 1 ? Blocks.COBBLESTONE_WALL : Blocks.MOSSY_COBBLESTONE_SLAB;
            if (level.getBlockState(at).canBeReplaced()) {
                Works.join(level, at, stone.defaultBlockState());
            }
        }
    }

    private static void tree(ServerLevel level, BlockPos near, Direction side) {
        BlockPos foot = top(level, near);
        Direction back = side.getClockWise();
        for (int y = 0; y < TRUNK; y++) {
            Works.set(level, foot.above(y).relative(back, y < TRUNK / 2 ? 0 : 1), Blocks.SPRUCE_WOOD);
        }
        Works.set(level, foot.relative(side), Blocks.SPRUCE_WOOD);
        Works.set(level, foot.above(TRUNK / 2), Blocks.SPRUCE_WOOD);
        BlockPos crown = foot.above(TRUNK).relative(back);
        BlockPos low = foot.above(TRUNK - 2).relative(back).relative(side);
        Works.set(level, low, Blocks.SPRUCE_WOOD);
        Works.set(level, crown.relative(side.getOpposite()), Blocks.SPRUCE_WOOD);
        BlockPos twig = low.relative(side);
        BlockPos high = crown.relative(side.getOpposite(), 2);
        BlockPos[] twigs = {twig, twig.above(), twig.above().relative(back.getOpposite()), crown, crown.above(), crown.above(2), high, high.above(), high.relative(back),
                foot.above(2).relative(side.getOpposite()), foot.above(3).relative(side.getOpposite())};
        for (BlockPos branch : twigs) {
            Works.join(level, branch, Blocks.SPRUCE_FENCE.defaultBlockState());
        }
        level.setBlockAndUpdate(twig.below(), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }
}
