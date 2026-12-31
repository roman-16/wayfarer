package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.walk.StoneGiant;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class GiantRuin {
    private static final int CLEARED = 15;
    private static final int[][] WALLS = {{8, 1, 6}, {68, 0, 5}, {128, 1, 6}, {196, 0, 6}, {262, 1, 5}, {318, 0, 6}};
    private static final int LONG = 3;
    private static final int LOOK_BLOCKS = 48;
    private static final int OUT = 9;
    private static final int TALL = 20;

    private GiantRuin() {}

    static BlockPos raise(ServerLevel level, Trip.Station station) {
        BlockPos base = Land.ground(level, station.at().getX(), station.at().getZ());
        Frame frame = new Frame(base, station.facing().getOpposite());
        Works.clear(level, base.above(), CLEARED, TALL);
        floor(level, base);
        for (int[] wall : WALLS) {
            wall(level, base, wall[0], wall[1] == 0, wall[2]);
        }
        BlockPos chest = chest(frame);
        Works.foot(level, chest, Blocks.STONE_BRICKS.defaultBlockState());
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, frame.front()));
        if (level.getBlockEntity(chest) instanceof ChestBlockEntity box) {
            box.setItem(11, new ItemStack(Items.GOLD_INGOT, 5));
            box.setItem(13, new ItemStack(Items.EMERALD, 7));
            box.setItem(15, new ItemStack(Items.GOLDEN_APPLE, 1));
            box.setItem(4, new ItemStack(Items.ARROW, 12));
        }
        Works.spawn(level, Things.STONE_GIANT.get(), Vec3.atBottomCenterOf(base.above()), frame.front().toYRot(), giant -> giant.lie(base.above(), level.getServer().getPlayerCount()));
        return base;
    }

    private static BlockPos chest(Frame frame) {
        return frame.at(0, 1, 4);
    }

    private static Block brick(BlockPos at) {
        return switch (Works.mix(at, 8)) {
            case 0, 1, 2 -> Blocks.STONE_BRICKS;
            case 3, 4, 5 -> Blocks.MOSSY_STONE_BRICKS;
            case 6 -> Blocks.CRACKED_STONE_BRICKS;
            default -> Blocks.MOSSY_COBBLESTONE;
        };
    }

    private static void floor(ServerLevel level, BlockPos base) {
        for (int dx = -CLEARED + 2; dx <= CLEARED - 2; dx++) {
            for (int dz = -CLEARED + 2; dz <= CLEARED - 2; dz++) {
                BlockPos ground = Land.ground(level, base.getX() + dx, base.getZ() + dz);
                double away = Math.hypot(dx, dz);
                if (away < 5) {
                    for (int y = ground.getY(); y > base.getY(); y--) {
                        Works.set(level, ground.atY(y), Blocks.AIR);
                    }
                    Works.set(level, ground.atY(base.getY()), brick(ground));
                    Works.foot(level, ground.atY(base.getY()), Blocks.STONE.defaultBlockState());
                } else if (away < CLEARED - 2 && Works.mix(ground, 5) < 2) {
                    Works.set(level, ground, Works.mix(ground, 3) == 0 ? Blocks.COARSE_DIRT : brick(ground));
                }
            }
        }
    }

    private static void wall(ServerLevel level, BlockPos base, int degrees, boolean climbs, int high) {
        Vec3 out = Vec3.directionFromRotation(0, degrees);
        Vec3 along = new Vec3(-out.z, 0, out.x);
        Vec3 middle = Vec3.atCenterOf(base).add(out.scale(OUT));
        for (double step = -LONG; step <= LONG; step += 0.5) {
            for (double deep = 0; deep <= 1; deep += 0.5) {
                BlockPos column = BlockPos.containing(middle.add(along.scale(step)).add(out.scale(deep)));
                int up = high - (Math.abs(step) > LONG - 1 ? Works.mix(column, 3) : 0);
                for (int y = -2; y <= up; y++) {
                    boolean window = Math.abs(step) < 0.75 && y >= 2 && y <= 3 && !climbs;
                    BlockPos at = column.atY(base.getY() + y);
                    Works.set(level, at, window ? Blocks.AIR : y == up && Works.mix(at, 4) == 0 ? Blocks.STONE_BRICK_SLAB : brick(at));
                }
                Works.foot(level, column.atY(base.getY() - 2), Blocks.STONE.defaultBlockState());
            }
        }
        for (int step = 0; step < high; step++) {
            for (double wide = 1.5; wide <= 3; wide += 0.5) {
                BlockPos column = BlockPos.containing(middle.add(along.scale(-LONG + step * 1.1)).add(out.scale(wide)));
                for (int y = -2; y <= step + 1; y++) {
                    BlockPos at = column.atY(base.getY() + y);
                    if (level.getBlockState(at).canBeReplaced() || y <= step) {
                        Works.set(level, at, brick(at));
                    }
                }
                Works.foot(level, column.atY(base.getY() - 2), Blocks.STONE.defaultBlockState());
            }
        }
        BlockPos vine = BlockPos.containing(middle.add(along.scale(LONG + 1)));
        Works.set(level, Land.ground(level, vine.getX(), vine.getZ()).above(), Blocks.FERN);
    }

    private static Optional<StoneGiant> giant(ServerLevel level, BlockPos base) {
        return level.getEntitiesOfClass(StoneGiant.class, new AABB(base).inflate(LOOK_BLOCKS), StoneGiant::isAlive).stream().findFirst();
    }

    private static void rouse(Player by, BlockPos at) {
        if (by instanceof ServerPlayer player && player.level().dimension() == Level.OVERWORLD) {
            Trip.of(player.server).station(Trip.Kind.GIANT).filter(Trip.Station::raised).filter(station -> chest(new Frame(station.at(), station.facing().getOpposite())).equals(at)).flatMap(station -> giant(player.serverLevel(), station.at())).ifPresent(StoneGiant::wake);
        }
    }

    @SubscribeEvent
    static void opens(PlayerInteractEvent.RightClickBlock event) {
        rouse(event.getEntity(), event.getPos());
    }

    @SubscribeEvent
    static void breaks(BlockEvent.BreakEvent event) {
        rouse(event.getPlayer(), event.getPos());
    }
}
