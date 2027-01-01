package io.github.roman16.wayfarer.snow;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch;
import io.github.roman16.wayfarer.trip.Works;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

final class Lake {
    static final int REACH = 52;
    private static final double MOUTH = 3.6;
    private static final double NINTH = 2;
    private static final double POCKET = 4.6;
    private static final double POOL = 3.2;
    private static final double ROOM = 6.4;
    private static final double SHELL = 7;
    private static final double TUNNEL = 1.6;
    private static final int BANK = 14;
    private static final int CLEARED = 24;
    private static final int DUCKS = 4;
    private static final int THICK = 3;

    private final ServerLevel level;
    private final Sketch sketch = new Sketch();
    private final Tarn tarn;

    private Lake(ServerLevel level, Tarn tarn) {
        this.level = level;
        this.tarn = tarn;
    }

    static Sketch plan(ServerLevel level, Tarn tarn) {
        Lake lake = new Lake(level, tarn);
        lake.bank();
        lake.bowl();
        for (int fire = 1; fire < Tarn.FIRES; fire++) {
            lake.den(fire);
        }
        lake.chamber();
        for (int fire = 0; fire < Tarn.FIRES; fire++) {
            lake.fire(fire);
        }
        return lake.sketch;
    }

    private static double noise(double x, double z, double size) {
        return Math.sin(x / size) * Math.cos(z / size * 1.3 + 1) + Math.sin((x + z) / size * 0.7 + 2) * 0.6;
    }

    private static Block rock(BlockPos at) {
        return switch (Works.mix(new BlockPos(at.getX() / 2, at.getY() / 2, at.getZ() / 2), 9)) {
            case 0, 1, 2 -> Blocks.STONE;
            case 3, 4 -> Blocks.ANDESITE;
            case 5 -> Blocks.TUFF;
            case 6 -> Blocks.COBBLESTONE;
            case 7 -> Blocks.PACKED_ICE;
            default -> Blocks.DEEPSLATE;
        };
    }

    private boolean open(BlockPos at) {
        return level.getBlockState(at).getCollisionShape(level, at).isEmpty();
    }

    private void bank() {
        for (int dx = -Tarn.RADIUS - BANK; dx <= Tarn.RADIUS + BANK; dx++) {
            for (int dz = -Tarn.RADIUS - BANK; dz <= Tarn.RADIUS + BANK; dz++) {
                double beyond = Math.hypot(dx, dz) - Tarn.RADIUS;
                if (beyond > BANK) {
                    continue;
                }
                BlockPos column = tarn.lake().offset(dx, 0, dz);
                BlockPos was = Land.ground(level, column.getX(), column.getZ());
                double share = Math.clamp((beyond - THICK) / (BANK - THICK), 0, 1);
                int height = beyond <= 0 ? column.getY() : (int) Math.round(Mth.lerp(share, column.getY() + 0.6, was.getY()));
                for (int y = Math.max(was.getY(), height) + CLEARED; y > height; y--) {
                    if (!level.isEmptyBlock(column.atY(y))) {
                        sketch.set(column.atY(y), Blocks.AIR);
                    }
                }
                if (beyond <= 0) {
                    continue;
                }
                for (int y = was.getY(); y < height; y++) {
                    sketch.set(column.atY(y), rock(column.atY(y)));
                }
                sketch.set(column.atY(height), beyond < 1.5 && Works.mix(column, 3) != 0 ? Blocks.PACKED_ICE : Works.mix(column, 9) == 0 ? Blocks.GRAVEL : Blocks.SNOW_BLOCK);
                if (Works.mix(column, 3) != 0 && beyond > 1.5) {
                    sketch.set(column.atY(height + 1), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + Works.mix(column.above(), 3)));
                }
            }
        }
    }

    private void bowl() {
        int surface = tarn.lake().getY();
        for (int dx = -Tarn.RADIUS - THICK; dx <= Tarn.RADIUS + THICK; dx++) {
            for (int dz = -Tarn.RADIUS - THICK; dz <= Tarn.RADIUS + THICK; dz++) {
                double away = Math.hypot(dx, dz);
                if (away > Tarn.RADIUS + THICK) {
                    continue;
                }
                BlockPos column = tarn.lake().offset(dx, 0, dz);
                double deep = tarn.depth(away);
                int floor = surface - (int) Math.round(deep < 3 ? deep : Math.max(3, deep + noise(dx, dz, 5) * 1.6));
                for (int y = surface - 1; y > floor; y--) {
                    sketch.set(column.atY(y), Blocks.WATER);
                }
                for (int y = floor; y >= floor - THICK; y--) {
                    BlockPos at = column.atY(y);
                    if (open(at) || !level.getFluidState(at).isEmpty() || y == floor && away < Tarn.RADIUS) {
                        sketch.set(at, y == floor && Works.mix(at, 4) < 2 ? Works.mix(at, 5) == 0 ? Blocks.CLAY : Blocks.GRAVEL : rock(at));
                    }
                }
                if (away <= Tarn.RADIUS && floor < surface) {
                    sketch.set(column, Blocks.ICE);
                    if (noise(dx + 40, dz, 6) > 0.7) {
                        sketch.set(column.above(), Blocks.SNOW.defaultBlockState());
                    }
                }
            }
        }
    }

    private void den(int fire) {
        Tarn.Den den = tarn.den(fire);
        BlockPos floor = den.floor();
        int bed = tarn.lake().getY() - (int) tarn.depth(tarn.away(floor.getX() + 0.5, floor.getZ() + 0.5)) - THICK;
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                double away = Math.hypot(dx, dz) + noise(floor.getX() + dx, floor.getZ() + dz, 2.5) * 0.4;
                for (int dy = bed - floor.getY(); dy <= 8; dy++) {
                    BlockPos at = floor.offset(dx, dy, dz);
                    boolean blob = Math.pow(away / SHELL, 2) + Math.pow((dy - 1.5) / 5.6, 2) <= 1;
                    boolean pillar = dy < 0 && away < SHELL - 1.5 - Math.sin(dy * 0.5) * 0.8;
                    if (blob || pillar) {
                        sketch.set(at, dy > 4 && Works.mix(at, 3) != 0 ? Blocks.PACKED_ICE : rock(at));
                    }
                }
            }
        }
        pocket(floor, POCKET, 4);
        for (Vec3 way : fire + 1 < Tarn.FIRES ? List.of(tarn.back(fire), den.out()) : List.of(tarn.back(fire))) {
            pool(floor, way);
            Vec3 gate = tarn.gate(fire, way, SHELL + 2.5);
            tunnel(Vec3.atCenterOf(floor.below(2)).add(way.scale(POOL)), gate, false);
            lichen(BlockPos.containing(gate.subtract(way.scale(1.5))), MOUTH, 2);
        }
        lichen(floor.above(2), POCKET + 1, 7);
        litter(floor, fire);
    }

    private void pocket(BlockPos floor, double wide, double high) {
        int reach = (int) wide + 1;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double away = Math.hypot(dx, dz);
                for (int dy = 0; dy <= high + 1; dy++) {
                    BlockPos at = floor.offset(dx, dy, dz);
                    if (dy == 0 && away < wide) {
                        sketch.set(at, Works.mix(at, 5) == 0 ? Blocks.PACKED_ICE : Works.mix(at, 3) == 0 ? Blocks.GRAVEL : Blocks.STONE);
                    } else if (dy > 0 && Math.pow(away / wide, 2) + Math.pow((dy - 1) / high, 2) < 1) {
                        sketch.set(at, Blocks.AIR);
                    }
                }
            }
        }
    }

    private void pool(BlockPos floor, Vec3 way) {
        Vec3 middle = Vec3.atCenterOf(floor).add(way.scale(POOL));
        for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(middle).offset(-2, -3, -2), BlockPos.containing(middle).offset(2, 2, 2))) {
            if (Vec3.atCenterOf(at).subtract(middle).horizontalDistance() < 1.5) {
                sketch.set(at, at.getY() <= floor.getY() ? Blocks.WATER : Blocks.AIR);
            }
        }
    }

    private void tunnel(Vec3 from, Vec3 to, boolean walled) {
        double length = from.distanceTo(to);
        if (walled) {
            tube(from, to, length, TUNNEL + 1.6, at -> sketch.planned(at).is(Blocks.WATER) || sketch.planned(at).is(Blocks.AIR) ? null : rock(at).defaultBlockState());
        }
        tube(from, to, length, TUNNEL, at -> Blocks.WATER.defaultBlockState());
    }

    private void tube(Vec3 from, Vec3 to, double length, double wide, Function<BlockPos, BlockState> block) {
        for (double far = 0; far <= length; far += 0.5) {
            Vec3 middle = from.lerp(to, far / length);
            int reach = (int) Math.ceil(wide);
            for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(middle).offset(-reach, -reach, -reach), BlockPos.containing(middle).offset(reach, reach, reach))) {
                if (Vec3.atCenterOf(at).distanceTo(middle) < wide) {
                    BlockState state = block.apply(at);
                    if (state != null) {
                        sketch.set(at, state);
                    }
                }
            }
        }
    }

    private void lichen(BlockPos middle, double wide, int every) {
        int reach = (int) Math.ceil(wide);
        List<BlockPos> glows = BlockPos.betweenClosedStream(middle.offset(-reach, -reach, -reach), middle.offset(reach, reach, reach)).map(BlockPos::immutable)
                .filter(at -> Vec3.atCenterOf(at).distanceTo(Vec3.atCenterOf(middle)) < wide && Works.mix(at, every) == 0 && (sketch.planned(at).is(Blocks.WATER) || sketch.planned(at).is(Blocks.AIR))).toList();
        for (BlockPos at : glows) {
            Direction.stream().filter(side -> sketch.planned(at.relative(side)).isSolidRender(level, at.relative(side))).findFirst()
                    .ifPresent(side -> sketch.set(at, Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(side), true).setValue(BlockStateProperties.WATERLOGGED, sketch.planned(at).is(Blocks.WATER))));
        }
    }

    private void litter(BlockPos floor, int fire) {
        Vec3 side = tarn.den(fire).out().yRot((float) Math.PI / 2);
        BlockPos bed = BlockPos.containing(Vec3.atCenterOf(floor.above()).add(side.scale(3.2)));
        if (fire % 2 == 0) {
            sketch.set(bed, Blocks.GRAY_CARPET);
            sketch.set(BlockPos.containing(Vec3.atCenterOf(floor.above()).add(side.scale(-3.2))), Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        } else {
            sketch.set(bed, Things.COLD_TORCH.get());
        }
    }

    private void chamber() {
        BlockPos floor = tarn.chamber();
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                for (int dy = -3; dy <= 6; dy++) {
                    BlockPos at = floor.offset(dx, dy, dz);
                    boolean shell = Math.pow(Math.hypot(dx, dz) / (ROOM + 2.4), 2) + Math.pow((dy - 1) / 5.4, 2) <= 1;
                    if (shell && !sketch.planned(at).is(Blocks.WATER)) {
                        sketch.set(at, dy > 1 ? Works.mix(at, 3) == 0 ? Blocks.PACKED_ICE : Blocks.BLUE_ICE : rock(at));
                    }
                }
            }
        }
        pocket(floor, ROOM, 4);
        int last = Tarn.FIRES - 1;
        Tarn.Den den = tarn.den(last);
        Vec3 way = den.out();
        Vec3 from = Vec3.atCenterOf(den.floor().below(2)).add(way.scale(POOL));
        Vec3 to = Vec3.atCenterOf(floor.below(DUCKS)).subtract(way.scale(POOL + 1.4));
        Vec3 turn = Vec3.atCenterOf(floor.below(DUCKS)).subtract(way.scale(ROOM + 5));
        tunnel(from, turn, true);
        tunnel(turn, to, true);
        pool(den.floor(), way);
        Vec3 middle = Vec3.atCenterOf(floor).subtract(way.scale(POOL + 1.4));
        for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(middle).offset(-2, -DUCKS, -2), BlockPos.containing(middle).offset(2, 2, 2))) {
            if (Vec3.atCenterOf(at).subtract(middle).horizontalDistance() < 1.5) {
                sketch.set(at, at.getY() <= floor.getY() ? Blocks.WATER : Blocks.AIR);
            }
        }
        Direction along = Direction.getNearest(way.x, 0, way.z);
        for (int out = -1; out <= 2; out++) {
            for (int side : new int[] {-1, 1}) {
                sketch.set(floor.above().relative(along, out).relative(along.getClockWise(), side), Sketch.stairs(Blocks.SPRUCE_STAIRS, side > 0 ? along.getClockWise() : along.getCounterClockWise()));
            }
            sketch.set(floor.above().relative(along, out), Blocks.SPRUCE_PLANKS);
        }
        sketch.set(tarn.shard(), Things.SNOW_SHARD.get());
        sketch.set(floor.above(2).relative(along, 1), Blocks.WHITE_CARPET);
    }

    private void fire(int which) {
        BlockPos fire = tarn.fire(which);
        if (which == 0) {
            for (BlockPos at : BlockPos.betweenClosed(fire.offset(-3, 0, -3), fire.offset(3, 3, 3))) {
                if (!tarn.over(at)) {
                    sketch.set(at, Blocks.AIR);
                    sketch.set(at.atY(fire.getY() - 1), Works.mix(at.atY(0), 3) == 0 ? Blocks.COARSE_DIRT : Works.mix(at.atY(0), 3) == 1 ? Blocks.GRAVEL : Blocks.SNOW_BLOCK);
                }
            }
        }
        sketch.set(fire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        stones(sketch, fire, tarn.points(which));
        Vec3 way = tarn.points(which);
        BlockPos beside = BlockPos.containing(Vec3.atCenterOf(fire).subtract(way.scale(2.2)));
        sketch.set(beside.atY(fire.getY()), Things.NOTE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.getNearest(way.x, 0, way.z)));
        if (which == 0) {
            BlockPos bag = BlockPos.containing(Vec3.atCenterOf(fire).add(way.yRot((float) Math.PI / 2).scale(2.4))).atY(fire.getY());
            BlockPos dry = tarn.over(bag) ? BlockPos.containing(Vec3.atCenterOf(fire).subtract(way.yRot((float) Math.PI / 2).scale(2.4))).atY(fire.getY()) : bag;
            sketch.set(dry, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        }
    }

    static void stones(Sketch sketch, BlockPos fire, Vec3 way) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx != 0 || dz != 0) {
                    stone(sketch, fire.offset(dx, 0, dz));
                }
            }
        }
        stone(sketch, ninth(fire, way));
    }

    static BlockPos ninth(BlockPos fire, Vec3 way) {
        return BlockPos.containing(Vec3.atCenterOf(fire).add(way.scale(NINTH / Math.max(Math.abs(way.x), Math.abs(way.z)))));
    }

    static void stone(Sketch sketch, BlockPos at) {
        sketch.set(at, Things.SMALL_STONE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.from2DDataValue(Works.mix(at, 4))));
    }

    static void stock(ServerLevel level, Tarn tarn) {
        BlockPos fire = tarn.shore();
        BlockPos.betweenClosedStream(fire.offset(-4, -1, -4), fire.offset(4, 1, 4)).forEach(at -> {
            if (level.getBlockEntity(at) instanceof BarrelBlockEntity bag) {
                ItemStack flint = new ItemStack(Items.FLINT_AND_STEEL);
                flint.set(DataComponents.UNBREAKABLE, new Unbreakable(false));
                flint.set(DataComponents.ITEM_NAME, Component.translatable("item.wayfarer.wends_flint"));
                bag.setItem(12, flint);
                bag.setItem(14, new ItemStack(Items.BREAD, 3));
            }
        });
        for (int den = 2; den < Tarn.FIRES; den += 2) {
            BlockPos floor = tarn.den(den).floor();
            BlockPos.betweenClosedStream(floor.offset(-5, 0, -5), floor.offset(5, 2, 5)).forEach(at -> {
                if (level.getBlockEntity(at) instanceof BarrelBlockEntity barrel) {
                    barrel.setItem(11, new ItemStack(Items.COOKED_COD, 4));
                    barrel.setItem(13, new ItemStack(Items.EMERALD, 3));
                    barrel.setItem(16, new ItemStack(Items.TORCH, 5));
                }
            });
        }
    }
}
