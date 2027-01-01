package io.github.roman16.wayfarer.burned;

import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;

final class Square {
    private static final int TENT_DEEP = 2;
    private static final int TENT_HIGH = 3;
    private static final Block[] CANVAS = {Blocks.WHITE_WOOL, Blocks.BROWN_WOOL, Blocks.LIGHT_GRAY_WOOL, Blocks.RED_WOOL, Blocks.WHITE_WOOL, Blocks.LIGHT_BLUE_WOOL};
    private static final int[][] TENTS = {{-12, 18}, {13, 17}, {-16, -4}, {17, -2}, {-2, -17}, {9, -16}};

    private Square() {}

    static BlockPos fire(Frame town) {
        return town.at(4, 1, 11);
    }

    static BlockPos pan(Frame town) {
        return town.at(-5, 3, 10);
    }

    static BlockPos board(Frame town) {
        return town.at(4, 2, Streets.WALL - 5);
    }

    static BlockPos[] benches(Frame town) {
        return new BlockPos[] {town.at(4, 1, 13), town.at(2, 1, 11), town.at(6, 1, 11), town.at(4, 1, 9)};
    }

    private static void hearth(Sketch sketch, Frame town) {
        BlockPos fire = fire(town);
        sketch.set(fire.below(), Blocks.COBBLESTONE);
        sketch.set(fire, Blocks.CAMPFIRE);
        BlockPos[] benches = benches(town);
        Direction[] backs = {town.front(), town.left(), town.right(), town.back()};
        for (int each = 0; each < benches.length; each++) {
            sketch.set(benches[each].below(), Blocks.COARSE_DIRT);
            sketch.set(benches[each], Sketch.stairs(each % 2 == 0 ? Blocks.OAK_STAIRS : Blocks.SPRUCE_STAIRS, backs[each]));
        }
    }

    static void rebuilt(Sketch sketch, Frame town) {
        hearth(sketch, town);
        well(sketch, town);
        timberYard(sketch, town);
        for (int up = 1; up <= 4; up++) {
            sketch.set(town.at(-6, up, 10), Blocks.OAK_FENCE);
        }
        sketch.set(town.at(-5, 4, 10), Blocks.OAK_FENCE);
        int[][] washing = {{-12, 30}, {-11, 30}, {-10, 30}, {-9, 30}, {-8, 30}};
        for (int each = 0; each < washing.length; each++) {
            BlockPos foot = town.at(washing[each][0], 1, washing[each][1]);
            if (each == 0 || each == washing.length - 1) {
                sketch.set(foot, Blocks.OAK_FENCE);
                sketch.set(foot.above(), Blocks.OAK_FENCE);
                sketch.set(foot.above(2), Blocks.OAK_FENCE);
            } else {
                sketch.set(foot.above(2), Soot.beam(Blocks.CHAIN, town.right().getAxis()));
                sketch.set(foot.above(), CANVAS[(each * 2 + 1) % CANVAS.length]);
            }
        }
    }

    private static void well(Sketch sketch, Frame town) {
        for (int right = -1; right <= 1; right++) {
            for (int out = -1; out <= 1; out++) {
                BlockPos at = town.at(-10 + right, 0, -4 + out);
                boolean middle = right == 0 && out == 0;
                for (int down = 0; down <= 3; down++) {
                    sketch.set(at.below(down), middle && down < 3 ? Blocks.WATER : Soot.stone(at.below(down), 0));
                }
                sketch.set(at.above(), middle ? Blocks.AIR : Soot.stone(at, 0));
                if (right != 0 && out != 0) {
                    sketch.set(at.above(2), Blocks.OAK_FENCE);
                    sketch.set(at.above(3), Blocks.OAK_FENCE);
                }
                sketch.set(at.above(4), Blocks.OAK_SLAB);
            }
        }
        sketch.set(town.at(-10, 3, -4), Blocks.CHAIN);
    }

    private static void timberYard(Sketch sketch, Frame town) {
        for (int out = 0; out < 4; out++) {
            for (int up = 1; up <= 3 - out / 2; up++) {
                for (int right = 0; right < 3; right++) {
                    sketch.set(town.at(8 + right, up, -12 + out), Soot.beam(up == 2 ? Blocks.STRIPPED_OAK_LOG : Blocks.OAK_LOG, town.right().getAxis()));
                }
            }
        }
        for (int right = 0; right < 3; right++) {
            sketch.set(town.at(8 + right, 1, -7), Blocks.OAK_PLANKS);
            sketch.set(town.at(8 + right, 2, -7), Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, right == 1 ? SlabType.DOUBLE : SlabType.BOTTOM));
        }
        sketch.set(town.at(12, 1, -9), Blocks.STONECUTTER);
        sketch.set(town.at(12, 1, -11), Blocks.CRAFTING_TABLE);
    }

    static void camp(Sketch sketch, Frame town) {
        hearth(sketch, town);
        for (int each = 0; each < TENTS.length; each++) {
            Direction front = Math.abs(TENTS[each][0]) > Math.abs(TENTS[each][1]) ? TENTS[each][0] > 0 ? town.left() : town.right() : TENTS[each][1] > 0 ? town.back() : town.front();
            tent(sketch, new Frame(town.at(TENTS[each][0], 0, TENTS[each][1]), front), CANVAS[each], each);
        }
        for (int[] heap : new int[][] {{-7, 9}, {8, -8}, {-9, -9}, {10, 5}}) {
            for (int right = -2; right <= 2; right++) {
                for (int out = -2; out <= 2; out++) {
                    BlockPos foot = town.at(heap[0] + right, 1, heap[1] + out);
                    int high = 3 - Math.abs(right) - Math.abs(out) + Works.mix(foot, 2);
                    for (int up = 0; up < high; up++) {
                        sketch.set(foot.above(up), Soot.stone(foot.above(up), 3));
                    }
                }
            }
        }
    }

    private static void tent(Sketch sketch, Frame tent, Block canvas, int kind) {
        for (int out = -TENT_DEEP; out <= TENT_DEEP; out++) {
            for (int right = -TENT_HIGH; right <= TENT_HIGH; right++) {
                int up = TENT_HIGH + 1 - Math.abs(right);
                sketch.set(tent.at(right, 0, out), Blocks.COARSE_DIRT);
                sketch.set(tent.at(right, up, out), canvas);
                for (int under = 1; under < up; under++) {
                    sketch.set(tent.at(right, under, out), out == -TENT_DEEP ? canvas : Blocks.AIR);
                }
            }
        }
        for (int up = 1; up <= TENT_HIGH; up++) {
            sketch.set(tent.at(0, up, TENT_DEEP), up < TENT_HIGH ? Blocks.AIR.defaultBlockState() : Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        sketch.bed(tent.at(-1, 1, 0), tent.back(), kind % 2 == 0 ? Blocks.LIGHT_GRAY_BED : Blocks.BROWN_BED);
        sketch.set(tent.at(1, 1, -1), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        sketch.set(tent.at(1, 1, 0), kind % 3 == 0 ? Blocks.HAY_BLOCK : Blocks.BROWN_CARPET);
    }
}
