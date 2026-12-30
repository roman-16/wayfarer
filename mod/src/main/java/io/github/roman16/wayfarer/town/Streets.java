package io.github.roman16.wayfarer.town;

import io.github.roman16.wayfarer.Things;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

final class Streets {
    private static final int BANK = 18;
    private static final int BEAM_EVERY = 5;
    private static final int EDGE = 13;
    private static final int EDGE_CORNER = 19;
    private static final int HALL = 11;
    private static final int HALL_HIGH = 9;
    private static final int HEADROOM = 5;
    private static final int LANE_HIGH = 4;
    private static final int OPEN_FLOORS = 4;
    private static final int ROCK = 20;
    private static final int WALK = 17;
    private static final int WALK_CORNER = 26;
    private static final int WALK_HIGH = 8;

    private final Brush brush;

    record Cut(int x, int y, int z, int radius) {
        boolean holds(int atX, int atY, int atZ) {
            double dx = atX - x;
            double dy = (atY - y) * 1.2;
            double dz = atZ - z;
            return dx * dx + dy * dy + dz * dz < (radius + 0.4) * (radius + 0.4);
        }
    }

    static final List<Cut> CUTS = List.of(
            new Cut(16, floor(2) + 3, 0, 5),
            new Cut(-16, floor(2) + 3, -12, 7),
            new Cut(-27, floor(3) + 3, -5, 7),
            new Cut(16, floor(3) - 6, 1, 4),
            new Cut(26, floor(5) + 3, -11, 5),
            new Cut(10, floor(5) + 3, -3, 4),
            new Cut(26, floor(5) + 3, 23, 5));

    private Streets(Brush brush) {
        this.brush = brush;
    }

    static int floor(int number) {
        return -Town.PITCH * (number - 1);
    }

    static void paint(Brush brush) {
        Streets streets = new Streets(brush);
        streets.dig();
        for (int number = 1; number <= OPEN_FLOORS; number++) {
            streets.gallery(floor(number), number == OPEN_FLOORS);
        }
        streets.top();
        streets.market();
        streets.gate();
        streets.houses();
        streets.stairs(Direction.SOUTH, floor(1), 1);
        streets.stairs(Direction.NORTH, floor(2), -1);
        streets.stairs(Direction.EAST, floor(3), 1);
        streets.bridges();
        streets.alleys();
        streets.depths();
        streets.cut();
        brush.finish();
    }

    private static boolean shaft(int x, int z) {
        return Math.abs(x) <= EDGE && Math.abs(z) <= EDGE && Math.abs(x) + Math.abs(z) <= EDGE_CORNER;
    }

    private static boolean walk(int x, int z) {
        return Math.abs(x) <= WALK && Math.abs(z) <= WALK && Math.abs(x) + Math.abs(z) <= WALK_CORNER;
    }

    private void dig() {
        int square = floor(OPEN_FLOORS);
        for (int x = -Town.HALF; x <= Town.HALF; x++) {
            for (int z = -Town.HALF; z <= Town.HALF; z++) {
                if (!brush.inside(x, z)) {
                    continue;
                }
                int out = Math.max(Math.abs(x), Math.abs(z));
                for (int y = Town.BOTTOM; y <= Town.TOP; y++) {
                    if (y <= square || !opens(x, y, z)) {
                        Block rock = y > floor(5) + 6 ? Brush.rock(x, y, z) : Brush.deep(x, y, z);
                        if (out <= ROCK && y >= square) {
                            brush.set(x, y, z, rock);
                        } else {
                            brush.solid(x, y, z, rock);
                        }
                    } else {
                        brush.set(x, y, z, Blocks.AIR);
                    }
                }
            }
        }
    }

    private static boolean opens(int x, int y, int z) {
        if (shaft(x, z)) {
            return y < Town.TOP - 3 - (x * x + z * z) / 32;
        }
        int in = Math.floorMod(y, Town.PITCH);
        return walk(x, z) && in >= 1 && in <= WALK_HIGH - (Math.abs(x) + Math.abs(z) > WALK_CORNER - 4 ? 1 : 0) && y <= WALK_HIGH;
    }

    private static boolean rim(int x, int z) {
        return !shaft(x, z) && (shaft(x + 1, z) || shaft(x - 1, z) || shaft(x, z + 1) || shaft(x, z - 1));
    }

    private void gallery(int y, boolean square) {
        for (int x = -WALK; x <= WALK; x++) {
            for (int z = -WALK; z <= WALK; z++) {
                if (!walk(x, z) || shaft(x, z)) {
                    continue;
                }
                int mix = Brush.mix(x, y, z, 9);
                brush.set(x, y, z, rim(x, z) && !square ? Blocks.STRIPPED_SPRUCE_WOOD : mix < 3 ? Blocks.COBBLESTONE : mix < 5 ? Blocks.SPRUCE_PLANKS : mix == 5 ? Blocks.GRAVEL : Blocks.STONE_BRICKS);
                if (rim(x, z)) {
                    railing(x, y, z, square);
                }
            }
        }
        for (int side = 0; side < 4; side++) {
            Brush turned = brush.turned(Rotation.values()[side]);
            for (int along : new int[] {-8, 0, 8}) {
                if (Math.floorMod(along + side * 3 + y, 7) != 2) {
                    turned.set(along, y + WALK_HIGH - 1, -15, Blocks.CHAIN);
                    turned.lamp(along, y + WALK_HIGH - 2, -15, true);
                }
            }
            for (int along = -8; along <= 8; along += 4) {
                for (int out = EDGE + 1; out <= WALK; out++) {
                    turned.set(along, y + WALK_HIGH, -out, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                }
            }
        }
    }

    private void railing(int x, int y, int z, boolean square) {
        boolean post = Math.floorMod(x + z * 3, 6) == 0;
        for (int up = 1; post && up <= WALK_HIGH; up++) {
            brush.set(x, y + up, z, up == 1 ? Blocks.STONE_BRICKS : up == WALK_HIGH - 1 ? Blocks.STRIPPED_SPRUCE_WOOD : Blocks.STRIPPED_OAK_LOG);
        }
        if (!post) {
            if (!square) {
                brush.set(x, y + 1, z, Blocks.SPRUCE_FENCE);
            }
            brush.set(x, y + WALK_HIGH, z, Blocks.SPRUCE_PLANKS);
        }
    }

    private void top() {
        for (int y = floor(3) + 5; y < Town.TOP - 3; y++) {
            brush.set(0, y, 0, Blocks.CHAIN);
        }
        brush.lamp(0, floor(3) + 4, 0, true);
        for (int[] rope : new int[][] {{-6, 3}, {5, -4}, {4, 6}}) {
            int low = floor(1) - rope[0] / 2 - 2;
            for (int y = low; opens(rope[0], y, rope[1]); y++) {
                brush.set(rope[0], y, rope[1], Blocks.CHAIN);
            }
            brush.lamp(rope[0], low - 1, rope[1], true);
        }
    }

    private void bridges() {
        bridge(brush.turned(Rotation.CLOCKWISE_90), floor(2));
        bridge(brush, floor(3));
    }

    private static void bridge(Brush way, int y) {
        for (int z = -EDGE; z <= EDGE; z++) {
            for (int x = -1; x <= 1; x++) {
                way.set(x, y, z, x == 0 ? Blocks.SPRUCE_PLANKS : Blocks.STRIPPED_OAK_WOOD);
            }
            for (int x : new int[] {-1, 1}) {
                boolean post = Math.floorMod(z, 6) == 0;
                way.set(x, y + 1, z, post ? Blocks.STRIPPED_OAK_LOG : Blocks.SPRUCE_FENCE);
                if (z == -6 && x == 1 || z == 6 && x == -1) {
                    way.lamp(x, y + 2, z, false);
                }
            }
        }
        for (int z : new int[] {-EDGE - 1, EDGE + 1}) {
            for (int x = -1; x <= 1; x++) {
                way.set(x, y + 1, z, Blocks.AIR);
            }
        }
    }

    private void market() {
        int y = floor(OPEN_FLOORS);
        for (int x = -EDGE; x <= EDGE; x++) {
            for (int z = -EDGE; z <= EDGE; z++) {
                if (shaft(x, z)) {
                    int mix = Brush.mix(x, y, z, 10);
                    double ring = Math.sqrt(x * x + z * z);
                    boolean band = ring > 5.5 && ring < 6.5 || ring > 10.5 && ring < 11.5;
                    brush.set(x, y, z, band ? Blocks.POLISHED_ANDESITE : mix < 5 ? Blocks.STONE_BRICKS : mix < 7 ? Blocks.CRACKED_STONE_BRICKS : mix < 9 ? Blocks.COBBLESTONE : Blocks.ANDESITE);
                }
            }
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2;
                boolean ring = Math.max(Math.abs(x), Math.abs(z)) == 2;
                brush.set(x, y, z, Blocks.STONE_BRICKS);
                brush.set(x, y + 1, z, ring ? corner ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS : Blocks.WATER);
                for (int up = 2; corner && up <= 4; up++) {
                    brush.set(x, y + up, z, Blocks.SPRUCE_FENCE);
                }
                if (Math.abs(x) == 2 || Math.abs(z) == 2) {
                    brush.set(x, y + 5, z, slab(Blocks.SPRUCE_SLAB, false));
                } else {
                    brush.set(x, y + 5, z, x == 0 && z == 0 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.SPRUCE_PLANKS);
                }
            }
        }
        brush.lamp(0, y + 4, 0, true);
        for (int[] post : new int[][] {{-9, 5}, {8, -7}, {7, 9}, {-8, -7}}) {
            brush.set(post[0], y + 1, post[1], Blocks.STONE_BRICK_WALL);
            brush.set(post[0], y + 2, post[1], Blocks.SPRUCE_FENCE);
            brush.set(post[0], y + 3, post[1], Blocks.SPRUCE_FENCE);
            brush.lamp(post[0], y + 4, post[1], false);
        }
        stall(brush.moved(-7, y, 0).turned(Rotation.CLOCKWISE_90), Blocks.RED_WOOL, Blocks.WHITE_WOOL, Blocks.HAY_BLOCK);
        stall(brush.moved(6, y, 4).turned(Rotation.COUNTERCLOCKWISE_90), Blocks.YELLOW_WOOL, Blocks.WHITE_WOOL, Blocks.BROWN_MUSHROOM_BLOCK);
        stall(brush.moved(2, y, -8).turned(Rotation.CLOCKWISE_180), Blocks.GREEN_WOOL, Blocks.LIGHT_GRAY_WOOL, Blocks.BARREL);
    }

    private static void stall(Brush at, Block cloth, Block other, Block ware) {
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 2; z++) {
                boolean post = Math.abs(x) == 2 && z != 1;
                for (int up = 1; post && up <= 3; up++) {
                    at.set(x, up, z, Blocks.OAK_FENCE);
                }
                at.set(x, 4, z, x % 2 == 0 ? cloth : other);
            }
            if (Math.abs(x) < 2) {
                at.set(x, 1, 0, stair(Blocks.SPRUCE_STAIRS, Direction.NORTH, true));
            }
        }
        at.set(-1, 2, 0, Blocks.POTTED_BROWN_MUSHROOM);
        at.set(1, 1, 2, ware);
        at.set(0, 1, 2, Blocks.BARREL);
    }

    static BlockState stair(Block block, Direction facing, boolean upside) {
        return block.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, upside ? Half.TOP : Half.BOTTOM);
    }

    static BlockState slab(Block block, boolean top) {
        return block.defaultBlockState().setValue(SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
    }

    private void gate() {
        for (int out = BANK; out <= Town.HALF; out++) {
            for (int x = -2; x <= 2; x++) {
                for (int up = 0; up <= 5; up++) {
                    boolean wall = Math.abs(x) == 2 || up == 0 || up == 5;
                    int mix = Brush.mix(x, up, -out, 6);
                    Block stone = up == 0 ? mix < 3 ? Blocks.STONE_BRICKS : mix < 5 ? Blocks.COBBLESTONE : Blocks.GRAVEL : mix < 4 ? Blocks.STONE_BRICKS : mix == 4 ? Blocks.CRACKED_STONE_BRICKS : Blocks.ANDESITE;
                    brush.set(x, up, -out, wall ? stone : Blocks.AIR);
                }
            }
            if ((out - BANK) % BEAM_EVERY == 0) {
                frame(brush, -out, 5);
            }
        }
        brush.lamp(0, 4, -BANK - 3, true);
        brush.lamp(0, 4, -Town.HALF + 3, true);
        for (int x : new int[] {-2, 2}) {
            for (int up = 1; up <= 6; up++) {
                brush.set(x, up, -WALK, up == 1 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS);
            }
        }
        for (int x = -2; x <= 2; x++) {
            brush.set(x, 6, -WALK, Math.abs(x) == 2 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS);
        }
        brush.set(-1, 5, -WALK, stair(Blocks.STONE_BRICK_STAIRS, Direction.WEST, true));
        brush.set(1, 5, -WALK, stair(Blocks.STONE_BRICK_STAIRS, Direction.EAST, true));
        brush.set(0, 5, -WALK, slab(Blocks.STONE_BRICK_SLAB, true));
    }

    private static void frame(Brush at, int z, int up) {
        for (int x : new int[] {-1, 1}) {
            at.set(x, up - 1, z, stair(Blocks.SPRUCE_STAIRS, x < 0 ? Direction.WEST : Direction.EAST, true));
        }
        for (int x = -2; x <= 2; x++) {
            at.set(x, up, z, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        }
        for (int y = 1; y < up; y++) {
            at.set(-2, y, z, Blocks.STRIPPED_SPRUCE_LOG);
            at.set(2, y, z, Blocks.STRIPPED_SPRUCE_LOG);
        }
    }

    private Room room(Rotation side, int along, int number, int half, int deep, int tall) {
        return new Room(brush.turned(side).moved(along, floor(number), -BANK), half, deep, tall);
    }

    private void houses() {
        Rotation north = Rotation.NONE;
        Rotation east = Rotation.CLOCKWISE_90;
        Rotation south = Rotation.CLOCKWISE_180;
        Rotation west = Rotation.COUNTERCLOCKWISE_90;
        Rooms.guards(room(north, -6, 1, 3, 8, 4));
        Rooms.lampStore(room(north, 6, 1, 3, 7, 4));
        Rooms.smithy(room(east, -3, 1, 6, 9, 6));
        Rooms.coal(room(east, 7, 1, 2, 4, 3));
        Rooms.stable(room(west, 0, 1, 8, 8, 5));
        Rooms.inn(room(east, 0, 2, 8, 11, 5));
        Rooms.bakery(room(west, -5, 2, 4, 8, 4));
        Rooms.carpenter(room(west, 5, 2, 4, 9, 5));
        Rooms.widow(room(south, 5, 2, 3, 6, 4));
        Rooms.school(room(west, 0, 3, 7, 11, 6));
        Rooms.doctor(room(east, -6, 3, 3, 8, 4));
        Rooms.weaver(room(east, 6, 3, 3, 7, 5));
        Rooms.minersHome(room(north, 5, 3, 4, 7, 4));
        Rooms.twoFloors(room(south, 0, 3, 6, 10, 4), room(south, 0, 4, 6, 10, 4), Town.PITCH);
        Rooms.townHall(room(west, 0, 4, 8, 12, 7));
        Rooms.blueDoor(room(east, 5, 4, 4, 8, 4));
        Rooms.bigFamily(room(north, -5, 4, 4, 9, 4));
        Rooms.cobbler(room(east, -5, 4, 3, 6, 4));
    }

    private void stairs(Direction side, int y, int way) {
        Brush turned = brush.turned(switch (side) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        });
        Direction up = way > 0 ? Direction.WEST : Direction.EAST;
        for (int step = 0; step < Town.PITCH; step++) {
            int x = (step - Town.PITCH / 2) * way;
            for (int out = EDGE + 1; out <= EDGE + 3; out++) {
                for (int over = 1; over <= (step <= HEADROOM ? step + WALK_HIGH - 1 : HEADROOM); over++) {
                    turned.set(x, y - step + over, -out, Blocks.AIR);
                }
                int mix = Brush.mix(x, y - step, out, 5);
                turned.set(x, y - step, -out, stair(mix == 0 ? Blocks.STONE_BRICK_STAIRS : Blocks.COBBLESTONE_STAIRS, up, false));
                if (step < Town.PITCH - 1) {
                    turned.set(x, y - step - 1, -out, out == EDGE + 2 ? Blocks.SPRUCE_PLANKS : Blocks.STRIPPED_SPRUCE_WOOD);
                }
            }
            if (step > 0 && step < Town.PITCH - 1) {
                turned.set(x, y - step + 1, -EDGE - 1, Blocks.SPRUCE_FENCE);
                turned.set(x, y - step, -EDGE - 1, Blocks.STRIPPED_SPRUCE_WOOD);
            }
        }
        for (int step = 1; step <= HEADROOM; step++) {
            turned.set((step - Town.PITCH / 2) * way, y + 1, -EDGE - 1, Blocks.SPRUCE_FENCE);
        }
    }

    private void corridor(int[] from, int[] to, int y) {
        for (int x = Math.min(from[0], to[0]) - 1; x <= Math.max(from[0], to[0]) + 1; x++) {
            for (int z = Math.min(from[1], to[1]) - 1; z <= Math.max(from[1], to[1]) + 1; z++) {
                int ceiling = LANE_HIGH - (Brush.mix(x / 2, y, z / 2, 5) == 0 ? 1 : 0);
                for (int up = 1; up <= LANE_HIGH; up++) {
                    brush.set(x, y + up, z, up <= ceiling ? Blocks.AIR : Brush.deep(x, y + up, z));
                }
                int mix = Brush.mix(x, y, z, 10);
                brush.set(x, y, z, mix < 4 ? Blocks.DEEPSLATE_BRICKS : mix < 6 ? Blocks.COBBLED_DEEPSLATE : mix < 8 ? Blocks.TUFF_BRICKS : mix == 8 ? Blocks.GRAVEL : Blocks.CRACKED_DEEPSLATE_BRICKS);
            }
        }
    }

    private void walls(int[] from, int[] to, int y) {
        for (int x = Math.min(from[0], to[0]) - 2; x <= Math.max(from[0], to[0]) + 2; x++) {
            for (int z = Math.min(from[1], to[1]) - 2; z <= Math.max(from[1], to[1]) + 2; z++) {
                for (int up = 0; up <= LANE_HIGH; up++) {
                    brush.set(x, y + up, z, up == 1 && Brush.mix(x, y, z, 3) == 0 ? Blocks.POLISHED_DEEPSLATE : Brush.deep(x, y + up, z));
                }
            }
        }
    }

    private void lanes(int y, int[][][] lanes) {
        for (int[][] lane : lanes) {
            for (int leg = 1; leg < lane.length; leg++) {
                walls(lane[leg - 1], lane[leg], y);
            }
        }
        for (int[][] lane : lanes) {
            for (int leg = 1; leg < lane.length; leg++) {
                corridor(lane[leg - 1], lane[leg], y);
            }
        }
    }

    private void buttress(int x, int z, int y, boolean alongX) {
        for (int across = -2; across <= 2; across++) {
            int atX = alongX ? x : x + across;
            int atZ = alongX ? z + across : z;
            for (int up = 1; Math.abs(across) == 2 && up < LANE_HIGH; up++) {
                brush.set(atX, y + up, atZ, up == 1 ? Blocks.POLISHED_DEEPSLATE : Blocks.STRIPPED_DARK_OAK_LOG);
            }
            brush.set(atX, y + LANE_HIGH, atZ, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, alongX ? Direction.Axis.Z : Direction.Axis.X));
        }
    }

    private void steps(int x, int z, int y, Direction down) {
        Direction side = down.getClockWise();
        for (int step = 0; step < Town.PITCH; step++) {
            int atX = x + down.getStepX() * step;
            int atZ = z + down.getStepZ() * step;
            for (int across = -2; across <= 2; across++) {
                int px = atX + side.getStepX() * across;
                int pz = atZ + side.getStepZ() * across;
                boolean wall = Math.abs(across) == 2;
                for (int up = wall ? -1 : 1; up <= 5; up++) {
                    brush.set(px, y - step + up, pz, wall || up == 5 ? Brush.deep(px, y - step + up, pz) : Blocks.AIR);
                }
                if (!wall) {
                    Block kind = Brush.mix(px, y - step, pz, 4) == 0 ? Blocks.COBBLED_DEEPSLATE_STAIRS : Blocks.DEEPSLATE_BRICK_STAIRS;
                    brush.set(px, y - step, pz, stair(kind, down.getOpposite(), false));
                    brush.set(px, y - step - 1, pz, Blocks.DEEPSLATE_BRICKS);
                }
            }
        }
        int half = Town.PITCH / 2;
        brush.lamp(x + down.getStepX() * half, y - half + 4, z + down.getStepZ() * half, true);
    }

    private void alleys() {
        int y = floor(5);
        lanes(y, new int[][][] {{{5, -32}, {-14, -32}, {-14, -12}, {10, -12}, {10, 6}, {-20, 6}, {-20, 24}, {3, 24}}, {{5, -32}, {25, -32}, {25, -12}}, {{-14, -20}, {-23, -20}}, {{10, 6}, {26, 6}, {26, 22}},
                {{-20, 6}, {-23, 6}}});
        for (int[] beam : new int[][] {{0, -32, 1}, {-7, -32, 1}, {-14, -25, 0}, {-14, -16, 0}, {-7, -12, 1}, {4, -12, 1}, {10, -8, 0}, {10, 2, 0}, {5, 6, 1}, {-5, 6, 1}, {-13, 6, 1}, {-20, 11, 0}, {-20, 18, 0},
                {-14, 24, 1}, {-6, 24, 1}, {12, -32, 1}, {19, -32, 1}, {25, -24, 0}, {25, -18, 0}, {17, 6, 1}, {26, 12, 0}}) {
            buttress(beam[0], beam[1], y, beam[2] == 1);
        }
        for (int[] lamp : new int[][] {{0, -32}, {-14, -16}, {4, -12}, {-5, 6}, {-20, 18}, {-6, 24}, {17, 6}, {12, -32}}) {
            brush.lamp(lamp[0], y + LANE_HIGH - 1, lamp[1], true);
        }
        steps(5, -BANK - 1, floor(OPEN_FLOORS), Direction.NORTH);
        arch(5, floor(OPEN_FLOORS));
        Rooms.oldestHome(new Room(brush.moved(-25, y, -20).turned(Rotation.COUNTERCLOCKWISE_90), 3, 7, 3), Blocks.DARK_OAK_DOOR);
        Rooms.oldHearth(new Room(brush.moved(-25, y, 6).turned(Rotation.COUNTERCLOCKWISE_90), 3, 7, 3), Blocks.SPRUCE_DOOR);
        Rooms.mushrooms(new Room(brush.moved(0, y, -10).turned(Rotation.CLOCKWISE_180), 7, 14, 5));
        Rooms.cistern(new Room(brush.moved(18, y, 4), 5, 12, 5));
    }

    private void arch(int x, int y) {
        for (int across = -2; across <= 2; across++) {
            for (int up = 1; up <= 6; up++) {
                boolean open = Math.abs(across) < 2 && up < 5;
                brush.set(x + across, y + up, -BANK, open ? Blocks.AIR : up == 5 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS);
            }
            brush.set(x + across, y, -BANK, Blocks.STONE_BRICKS);
        }
        brush.lamp(x, y + 4, -BANK, true);
    }

    private void depths() {
        int y = floor(6);
        lanes(y, new int[][][] {{{17, 24}, {18, 24}, {18, 17}, {-8, 17}}, {{0, 17}, {0, 12}}});
        for (int[] beam : new int[][] {{18, 21, 0}, {12, 17, 1}, {4, 17, 1}, {-4, 17, 1}}) {
            buttress(beam[0], beam[1], y, beam[2] == 1);
        }
        brush.lamp(18, y + LANE_HIGH - 1, 21, true);
        brush.lamp(4, y + LANE_HIGH - 1, 17, true);
        steps(4, 24, floor(5), Direction.EAST);
        Rooms.store(new Room(brush.moved(20, y, 20).turned(Rotation.CLOCKWISE_90), 4, 9, 4));
        Rooms.foreman(new Room(brush.moved(-8, y, 19).turned(Rotation.CLOCKWISE_180), 4, 8, 4));
        hall(y);
    }

    private void hall(int y) {
        for (int x = -HALL - 1; x <= HALL + 1; x++) {
            for (int z = -HALL - 1; z <= HALL + 1; z++) {
                double out = Math.sqrt(x * x + z * z);
                if (out > HALL + 1.2) {
                    continue;
                }
                double dome = HALL_HIGH * Math.sqrt(Math.max(0, 1 - Math.pow(Math.max(0, out - 3) / (HALL - 2), 2)));
                for (int up = 1; up <= HALL_HIGH + 1; up++) {
                    boolean inside = out <= HALL + 0.3 && up <= Math.max(dome, out <= HALL + 0.3 ? 4 : 0);
                    boolean doorway = Math.abs(x) <= 1 && z >= HALL && up <= 4;
                    brush.set(x, y + up, z, inside || doorway ? Blocks.AIR : up == 1 ? Blocks.POLISHED_DEEPSLATE : Brush.deep(x, y + up, z));
                }
                int mix = Brush.mix(x, y, z, 8);
                boolean band = out > 6.5 && out < 7.5 || out > 3.5 && out < 4.5;
                brush.set(x, y, z, band ? Blocks.POLISHED_DEEPSLATE : mix < 5 ? Blocks.DEEPSLATE_TILES : mix < 7 ? Blocks.DEEPSLATE_BRICKS : Blocks.CRACKED_DEEPSLATE_TILES);
                hooks(x, y, z, out);
            }
        }
        for (int side = 0; side < 4; side++) {
            Brush turned = brush.turned(Rotation.values()[side]);
            for (int x : new int[] {-4, 4}) {
                for (int up = 1; up <= 7; up++) {
                    turned.set(x, y + up, -8, up == 1 || up == 7 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE);
                }
                turned.set(x, y + 8, -8, Blocks.DEEPSLATE_BRICKS);
            }
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2;
                boolean heart = x == 0 && z == 0;
                brush.set(x, y + 1, z, corner ? Blocks.POLISHED_DEEPSLATE_WALL : heart ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE_SLAB);
            }
        }
        brush.set(0, y + 2, 0, Blocks.CHISELED_DEEPSLATE);
        brush.set(Town.SHARD.getX(), Town.SHARD.getY(), Town.SHARD.getZ(), Things.FOREST_SHARD.get());
    }

    private void hooks(int x, int y, int z, double out) {
        boolean ring = Math.round(out) == 6 || Math.round(out) == 9;
        if (!ring || Math.floorMod(x + z, 2) != 0) {
            return;
        }
        double dome = HALL_HIGH * Math.sqrt(Math.max(0, 1 - Math.pow(Math.max(0, out - 3) / (HALL - 2), 2)));
        int up = (int) Math.max(dome, 4);
        int length = 1 + Brush.mix(x, y, z, 2);
        for (int link = 0; link < length; link++) {
            brush.set(x, y + up - link, z, Blocks.CHAIN);
        }
        if (Brush.mix(z, y, x, 6) == 0) {
            brush.lamp(x, y + up - length, z, true);
        }
    }

    private void cut() {
        for (Cut cut : CUTS) {
            for (int x = cut.x() - cut.radius(); x <= cut.x() + cut.radius(); x++) {
                for (int y = cut.y() - cut.radius(); y <= cut.y() + cut.radius(); y++) {
                    for (int z = cut.z() - cut.radius(); z <= cut.z() + cut.radius(); z++) {
                        if (cut.holds(x, y, z)) {
                            brush.set(x, y, z, Things.NOTHING.get());
                        }
                    }
                }
            }
        }
    }
}
