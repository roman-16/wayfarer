package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.talk.Talks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.Vec3;

final class Mine {
    private static final ResourceLocation TEMPLATE = ResourceLocation.fromNamespaceAndPath("structory", "outcast_villager/mine/start");
    private static final int CHAMBER = 7;
    private static final int FLIGHTS = 3;
    private static final int FRAME_EVERY = 5;
    private static final int GALLERY = 24;
    private static final int HIGH = 3;
    private static final int LANTERN_EVERY = 8;
    private static final int LENGTH = 21;
    private static final int MIDDLE_X = 8;
    private static final int MIDDLE_Z = 10;
    private static final int ROOM_LEFT = 9;
    private static final int ROOM_RIGHT = 16;
    private static final int STAIR_Z = 11;
    private static final int STEPS = 12;
    private static final int TURNED = 2;
    private static final int UPHILL = 3;
    private static final int WIDTH = 17;
    private static final int YARD = 8;
    private static final int YARD_HALF = 3;

    private final ServerLevel level;
    private final Set<BlockPos> hollow = new HashSet<>();
    private final List<BlockPos> lamps = new ArrayList<>();

    private Mine(ServerLevel level) {
        this.level = level;
    }

    static BlockPos raise(ServerLevel level, BlockPos near, Direction arriving) {
        BlockPos base = Land.ground(level, near.getX(), near.getZ());
        Works.clear(level, base, LENGTH, LENGTH + 4);
        Direction door = door(level, base, arriving.getOpposite());
        Works.Placed placed = Works.place(level, TEMPLATE, base, MIDDLE_X, MIDDLE_Z, Works.turn(Direction.SOUTH, door))
                .orElseThrow(() -> new IllegalStateException(TEMPLATE + " is missing: the mine needs Structory"));
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < LENGTH; z++) {
                BlockPos ground = placed.at(x, 0, z);
                if (!level.getBlockState(ground).isAir()) {
                    Works.foot(level, ground, Blocks.DIRT.defaultBlockState());
                }
            }
        }
        Works.ease(level, base.relative(door, LENGTH - MIDDLE_Z - 1), door, YARD_HALF);
        return new Mine(level).dig(placed);
    }

    private static Direction door(ServerLevel level, BlockPos base, Direction wanted) {
        return Direction.Plane.HORIZONTAL.stream().min(Comparator.comparingInt(door -> {
            BlockPos front = base.relative(door, LENGTH - MIDDLE_Z + YARD / 2);
            int rise = Land.ground(level, front.getX(), front.getZ()).getY() - base.getY();
            return (rise > 0 ? rise * UPHILL : -rise) + (door == wanted ? 0 : TURNED);
        })).orElse(wanted);
    }

    private BlockPos dig(Works.Placed placed) {
        Direction way = placed.rotation().rotate(Direction.NORTH);
        for (int x = MIDDLE_X - 1; x <= MIDDLE_X + 1; x++) {
            for (int z = STAIR_Z + 1; z <= STAIR_Z + 2; z++) {
                Works.set(level, placed.at(x, -1, z), Blocks.COBBLESTONE);
            }
        }
        BlockPos floor = placed.at(MIDDLE_X, -2, STAIR_Z);
        for (int flight = 0; flight < FLIGHTS; flight++) {
            floor = stairs(floor, way);
            floor = landing(floor, way);
            way = way.getClockWise();
            floor = floor.relative(way, 2);
        }
        BlockPos end = gallery(floor, way);
        BlockPos shard = chamber(end.relative(way, CHAMBER - 2), way);
        line(placed.at(MIDDLE_X, 0, STAIR_Z).getY());
        light(floor, way);
        return shard;
    }

    private void open(BlockPos at) {
        Works.set(level, at, Blocks.AIR);
        hollow.add(at.immutable());
    }

    private void slice(BlockPos floor, Direction side, int half, int high) {
        for (int across = -half; across <= half; across++) {
            for (int up = 1; up <= high; up++) {
                open(floor.relative(side, across).above(up));
            }
            BlockPos under = floor.relative(side, across);
            if (Works.hollow(level.getBlockState(under)) || level.getBlockState(under).getBlock() instanceof FallingBlock) {
                Works.set(level, under, rock(under));
            }
        }
    }

    private static BlockState rock(BlockPos at) {
        int mix = Works.mix(at, 9);
        Block block = at.getY() < 0 ? mix < 3 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE : mix < 2 ? Blocks.MOSSY_COBBLESTONE : mix < 5 ? Blocks.COBBLESTONE : Blocks.STONE;
        return block.defaultBlockState();
    }

    private void frame(BlockPos floor, Direction side) {
        for (int across : new int[] {-2, 2}) {
            for (int up = 1; up <= HIGH; up++) {
                Works.set(level, floor.relative(side, across).above(up), Blocks.STRIPPED_OAK_LOG);
            }
        }
        for (int across = -2; across <= 2; across++) {
            Works.set(level, floor.relative(side, across).above(HIGH + 1), Blocks.STRIPPED_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, side.getAxis()));
        }
    }

    private BlockPos stairs(BlockPos from, Direction way) {
        Direction side = way.getClockWise();
        BlockPos floor = from;
        for (int step = 0; step < STEPS; step++) {
            slice(floor, side, 1, HIGH + 1);
            for (int across = -1; across <= 1; across++) {
                Block stair = Works.mix(floor.relative(side, across), 5) == 0 ? Blocks.MOSSY_COBBLESTONE_STAIRS : Blocks.COBBLESTONE_STAIRS;
                Works.set(level, floor.relative(side, across).above(), stair.defaultBlockState().setValue(StairBlock.FACING, way.getOpposite()));
                hollow.remove(floor.relative(side, across).above());
            }
            if (step % FRAME_EVERY == FRAME_EVERY - 1) {
                frame(floor.above(), side);
            }
            if (step == STEPS / 2) {
                lamps.add(floor.above(HIGH + 1));
            }
            floor = floor.relative(way).below();
        }
        return floor.above();
    }

    private BlockPos landing(BlockPos from, Direction way) {
        for (int step = 0; step < HIGH; step++) {
            slice(from.relative(way, step), way.getClockWise(), 1, HIGH);
        }
        lamps.add(from.relative(way).above(HIGH));
        return from.relative(way);
    }

    private BlockPos gallery(BlockPos from, Direction way) {
        Direction side = way.getClockWise();
        for (int step = 0; step < GALLERY; step++) {
            BlockPos floor = from.relative(way, step);
            slice(floor, side, 1, HIGH);
            if (step % FRAME_EVERY == 2 && step != ROOM_LEFT && step != ROOM_RIGHT) {
                frame(floor, side);
            }
        }
        room(from.relative(way, ROOM_LEFT).relative(side.getOpposite(), 4), true);
        room(from.relative(way, ROOM_RIGHT).relative(side, 4), false);
        return from.relative(way, GALLERY);
    }

    private void room(BlockPos middle, boolean diggers) {
        for (int step = -2; step <= 2; step++) {
            slice(middle.relative(Direction.SOUTH, step), Direction.EAST, 2, HIGH);
        }
        for (int each = 0; each < 2; each++) {
            Vec3 at = Vec3.atBottomCenterOf(middle.above().offset(each, 0, 1 - each));
            if (diggers) {
                Works.spawn(level, EntityType.ZOMBIE, at, 0, zombie -> arm(zombie, Items.IRON_PICKAXE, Items.LEATHER_HELMET));
            } else {
                Works.spawn(level, EntityType.SKELETON, at, 0, skeleton -> arm(skeleton, Items.BOW, Items.CHAINMAIL_HELMET));
            }
        }
        BlockPos corner = middle.offset(diggers ? -2 : 2, 1, 2);
        Works.set(level, corner, Blocks.BARREL);
        hollow.remove(corner);
        if (level.getBlockEntity(corner) instanceof RandomizableContainerBlockEntity container) {
            container.setLootTable(BuiltInLootTables.ABANDONED_MINESHAFT, corner.asLong());
        }
    }

    private static void arm(Mob mob, Item hand, Item head) {
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(hand));
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(head));
        mob.setDropChance(EquipmentSlot.HEAD, 0);
        mob.setPersistenceRequired();
    }

    private BlockPos chamber(BlockPos middle, Direction way) {
        for (int dx = -CHAMBER; dx <= CHAMBER; dx++) {
            for (int dz = -CHAMBER; dz <= CHAMBER; dz++) {
                for (int dy = 1; dy <= CHAMBER; dy++) {
                    double out = (dx * dx + dz * dz) / (double) (CHAMBER * CHAMBER) + dy * dy / (double) (CHAMBER * CHAMBER);
                    if (out <= 1) {
                        open(middle.offset(dx, dy, dz));
                    }
                }
                BlockPos floor = middle.offset(dx, 0, dz);
                if (dx * dx + dz * dz <= CHAMBER * CHAMBER) {
                    int mix = Works.mix(floor, 7);
                    Works.set(level, floor, mix < 2 ? Blocks.MOSS_BLOCK.defaultBlockState() : rock(floor));
                    if (mix == 4 && dx * dx + dz * dz > 12) {
                        Works.set(level, floor.above(), Blocks.MOSS_CARPET);
                    }
                }
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                Works.set(level, middle.offset(dx, 1, dz), corner ? Blocks.DEEPSLATE_BRICK_WALL : dx == 0 && dz == 0 ? Blocks.CHISELED_DEEPSLATE : Blocks.DEEPSLATE_BRICK_SLAB);
            }
        }
        BlockPos shard = middle.above(2);
        level.setBlockAndUpdate(shard, Things.SHARD.get().defaultBlockState());
        Works.spawn(level, EntityType.ZOMBIE, Vec3.atBottomCenterOf(middle.relative(way, 4).above()), way.getOpposite().toYRot(), zombie -> {
            arm(zombie, Items.IRON_AXE, Items.IRON_HELMET);
            zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            zombie.setDropChance(EquipmentSlot.CHEST, 0);
        });
        return shard;
    }

    private void line(int head) {
        for (BlockPos open : hollow) {
            if (open.getY() >= head) {
                continue;
            }
            for (Direction direction : Direction.values()) {
                BlockPos beside = open.relative(direction);
                BlockState state = level.getBlockState(beside);
                boolean loose = state.isAir() || !state.getFluidState().isEmpty() || state.getBlock() instanceof FallingBlock;
                if (loose && !hollow.contains(beside)) {
                    Works.set(level, beside, rock(beside));
                }
            }
        }
    }

    private void light(BlockPos from, Direction way) {
        for (int step = 0; step < GALLERY; step++) {
            BlockPos floor = from.relative(way, step);
            if (step > 1 && step < GALLERY - 2) {
                level.setBlockAndUpdate(floor.above(), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE,
                        way.getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH));
            }
            if (step % LANTERN_EVERY == 4) {
                lamps.add(floor.above(HIGH));
            }
        }
        lamps.forEach(lamp -> level.setBlockAndUpdate(lamp, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true)));
    }

    static void take(ServerLevel level, BlockPos at, Player by) {
        Trip trip = Trip.of(level.getServer());
        if (trip.shardTaken()) {
            return;
        }
        trip.takeShard();
        level.removeBlock(at, false);
        ItemStack shard = new ItemStack(Things.SHARD_IN_HAND.get());
        if (!by.getInventory().add(shard)) {
            by.drop(shard, false);
        }
        level.sendParticles(ParticleTypes.END_ROD, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 64, 0.3, 0.6, 0.3, 0.12);
        level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2, 0.6f);
        level.playSound(null, at, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.5f, 0.8f);
        Beams.show(level.getServer());
        Talks.narrate(level.getServer(), "trip.wayfarer.shard");
    }
}
