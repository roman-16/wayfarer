package io.github.roman16.wayfarer.town;

import io.github.roman16.wayfarer.Things;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;

final class Room {
    static final Direction BACK = Direction.NORTH;
    static final Direction FRONT = Direction.SOUTH;
    static final Direction LEFT = Direction.WEST;
    static final Direction RIGHT = Direction.EAST;
    private static final int LINTEL = 3;
    private static final int UNDER_GALLERY = 7;

    private final Brush brush;
    final int deep;
    final int half;
    final int tall;

    record Look(Block base, Block wall, Block frame, Block roof, Block door, Block floor) {}

    Room(Brush brush, int half, int deep, int tall) {
        this.brush = brush;
        this.deep = deep;
        this.half = half;
        this.tall = tall;
    }

    void set(int a, int u, int d, Block block) {
        brush.set(a, u, -d, block);
    }

    void set(int a, int u, int d, BlockState state) {
        brush.set(a, u, -d, state);
    }

    void set(int a, int u, int d, Block block, Direction facing) {
        brush.set(a, u, -d, block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing));
    }

    void fill(int a0, int u0, int d0, int a1, int u1, int d1, Block block) {
        brush.fill(a0, u0, -d0, a1, u1, -d1, block);
    }

    void lamp(int a, int u, int d, boolean hanging) {
        brush.lamp(a, u, -d, hanging);
    }

    void hang(int a, int d) {
        set(a, tall, d, Blocks.CHAIN);
        lamp(a, tall - 1, d, true);
    }

    static BlockState log(Block log, Direction.Axis axis) {
        return log.defaultBlockState().trySetValue(RotatedPillarBlock.AXIS, axis);
    }

    private int mix(int a, int u, int d, int kinds) {
        return Brush.mix(brush.at(a, u, -d).getX(), brush.at(a, u, -d).getY(), brush.at(a, u, -d).getZ(), kinds);
    }

    void shell(Look look) {
        for (int a = -half; a <= half; a++) {
            for (int d = 0; d <= deep; d++) {
                boolean side = Math.abs(a) == half || d == 0 || d == deep;
                boolean corner = Math.abs(a) == half && (d == 0 || d == deep);
                set(a, 0, d, look.floor());
                for (int u = 1; u <= tall; u++) {
                    set(a, u, d, !side ? Blocks.AIR : corner ? look.frame() : u == 1 ? look.base() : look.wall());
                }
                set(a, tall + 1, d, look.roof());
            }
        }
        for (int d = 2; d < deep - 1; d += 3) {
            for (int a = -half + 1; a < half; a++) {
                set(a, tall + 1, d, log(look.frame(), Direction.Axis.X));
            }
        }
    }

    void front(Look look, int door, int... windows) {
        for (int a = -half; a <= half; a++) {
            for (int u = 1; u <= UNDER_GALLERY; u++) {
                boolean post = Math.abs(a) == half;
                boolean beam = u == LINTEL + 1 || u == UNDER_GALLERY;
                set(a, u, 0, post ? look.frame().defaultBlockState() : beam ? log(look.frame(), Direction.Axis.X) : (u == 1 ? look.base() : look.wall()).defaultBlockState());
            }
        }
        for (int window : windows) {
            set(window, 2, 0, Blocks.GLASS_PANE);
            set(window, 6, 0, Blocks.GLASS_PANE);
            set(window, 6, 1, Blocks.BLACK_WOOL);
            shutter(window - 1, look, Direction.WEST);
            shutter(window + 1, look, Direction.EAST);
        }
        door(door, look.door(), mix(door, 1, 0, 3) == 0);
        set(door, 3, 0, look.wall());
    }

    private void shutter(int a, Look look, Direction side) {
        if (Math.abs(a) < half) {
            set(a, 6, -1, trapdoor(look, FRONT, side == Direction.WEST ? Half.BOTTOM : Half.TOP, true));
        }
    }

    private static BlockState trapdoor(Look look, Direction facing, Half half, boolean open) {
        Block block = look.door() == Blocks.OAK_DOOR ? Blocks.OAK_TRAPDOOR : look.door() == Blocks.DARK_OAK_DOOR ? Blocks.DARK_OAK_TRAPDOOR : Blocks.SPRUCE_TRAPDOOR;
        return block.defaultBlockState().setValue(TrapDoorBlock.FACING, facing).setValue(TrapDoorBlock.HALF, half).setValue(TrapDoorBlock.OPEN, open);
    }

    void door(int a, Block door, boolean open) {
        door(a, 1, 0, door, FRONT, open);
    }

    void door(int a, int u, int d, Block door, Direction facing, boolean open) {
        BlockState low = door.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.OPEN, open).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
        set(a, u, d, low.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(a, u + 1, d, low.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    void bracket(int a) {
        set(a, LINTEL + 1, -1, Blocks.SPRUCE_FENCE);
        lamp(a, LINTEL, -1, true);
    }

    void awning(Block slab, Block stairs) {
        for (int a = -half; a <= half; a++) {
            set(a, LINTEL + 1, -1, Streets.stair(stairs, BACK, false));
        }
        set(-half, LINTEL, -1, Streets.stair(stairs, BACK, true));
        set(half, LINTEL, -1, Streets.stair(stairs, BACK, true));
        set(0, LINTEL + 2, -1, Streets.slab(slab, false));
    }

    void open(int from, int to, Look look) {
        for (int a = from; a <= to; a++) {
            for (int u = 1; u <= LINTEL; u++) {
                set(a, u, 0, Blocks.AIR);
            }
        }
        set(from, LINTEL, 0, Streets.stair(stairsOf(look), LEFT, true));
        set(to, LINTEL, 0, Streets.stair(stairsOf(look), RIGHT, true));
    }

    private static Block stairsOf(Look look) {
        return look.frame() == Blocks.DARK_OAK_LOG || look.frame() == Blocks.STRIPPED_DARK_OAK_LOG ? Blocks.DARK_OAK_STAIRS : Blocks.SPRUCE_STAIRS;
    }

    void table(int from, int to, int d, Block stairs, Block slab) {
        for (int a = from; a <= to; a++) {
            set(a, 1, d, from == to ? Streets.slab(slab, true) : a == from ? Streets.stair(stairs, LEFT, true) : a == to ? Streets.stair(stairs, RIGHT, true) : Streets.slab(slab, true));
        }
    }

    void chair(int a, int d, Block stairs, Direction back) {
        set(a, 1, d, Streets.stair(stairs, back, false));
    }

    void setting(int a, int u, int d, Direction facing, TableSettingBlock.Food food) {
        set(a, u, d, Things.TABLE_SETTING.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing).setValue(TableSettingBlock.FOOD, food));
    }

    void bed(int a, int d, Block bed, Direction head) {
        BlockState state = bed.defaultBlockState().setValue(BedBlock.FACING, head);
        set(a, 1, d, state.setValue(BedBlock.PART, BedPart.FOOT));
        set(a + head.getStepX(), 1, d - head.getStepZ(), state.setValue(BedBlock.PART, BedPart.HEAD));
    }

    void chest(int a, int d, Direction facing, String loot) {
        brush.held(a, 1, -d, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), loot);
    }

    void barrel(int a, int u, int d, Direction facing, String loot) {
        brush.held(a, u, -d, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing), loot);
    }

    void sign(int a, int u, int d, Direction facing, String... lines) {
        brush.sign(a, u, -d, Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing), lines);
    }

    void rug(int a0, int d0, int a1, int d1, Block middle, Block edge) {
        for (int a = a0; a <= a1; a++) {
            for (int d = d0; d <= d1; d++) {
                set(a, 1, d, a == a0 || a == a1 || d == d0 || d == d1 ? edge : middle);
            }
        }
    }
}
