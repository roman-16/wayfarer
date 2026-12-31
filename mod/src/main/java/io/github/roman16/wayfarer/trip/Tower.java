package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.people.Person;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class Tower {
    private static final ResourceLocation TEMPLATE = ResourceLocation.fromNamespaceAndPath("structory", "outcast_villager/tower/grassy_small1");
    static final String HIS_HORSE = "wayfarer.his_horse";
    private static final Direction DOOR = Direction.WEST;
    private static final double HORSE_HEALTH = 26;
    private static final double HORSE_JUMP = 0.75;
    private static final double HORSE_SPEED = 0.29;
    private static final int AROUND = 48;
    private static final int HALF = 5;
    private static final int POST = 8;
    private static final int ROOM_X = 5;
    private static final int ROOM_Y = 12;
    private static final int ROOM_Z = 6;

    private Tower() {}

    static void raise(ServerLevel level, Trip.Station station) {
        BlockPos middle = station.at();
        int[] heights = new int[(HALF * 2 + 1) * (HALF * 2 + 1)];
        int index = 0;
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                heights[index++] = Land.ground(level, middle.getX() + dx, middle.getZ() + dz).getY();
            }
        }
        Arrays.sort(heights);
        BlockPos base = middle.atY(heights[heights.length / 2]);
        Works.clear(level, base, HALF + 3, ROOM_Y * 2);
        Works.Placed placed = Works.place(level, TEMPLATE, base, HALF, HALF, Works.turn(DOOR, station.facing().getOpposite()))
                .orElseThrow(() -> new IllegalStateException(TEMPLATE + " is missing: the tower needs Structory"));
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                BlockPos ground = base.offset(dx, 0, dz);
                if (level.getBlockState(ground).is(Blocks.GRASS_BLOCK)) {
                    Works.foot(level, ground, Blocks.DIRT.defaultBlockState());
                }
            }
        }
        Works.spawn(level, Things.PERSON.get(), Vec3.atBottomCenterOf(placed.at(ROOM_X, ROOM_Y, ROOM_Z)), station.facing().getOpposite().toYRot(), person -> {
            person.who(Person.Who.DESERTER);
            person.posture(Person.Posture.SITTING);
        });
        Trip.of(level.getServer()).man(true);
        tether(level, base.relative(station.facing().getClockWise(), POST));
    }

    private static void tether(ServerLevel level, BlockPos beside) {
        BlockPos post = Land.ground(level, beside.getX(), beside.getZ()).above();
        Works.clear(level, post, 3, ROOM_Y);
        level.setBlockAndUpdate(post, Blocks.OAK_FENCE.defaultBlockState());
        Works.spawn(level, EntityType.HORSE, Vec3.atBottomCenterOf(Land.ground(level, post.getX() + 2, post.getZ()).above()), 0, horse -> {
            horse.setTamed(true);
            horse.equipSaddle(new ItemStack(Items.SADDLE), SoundSource.NEUTRAL);
            horse.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HORSE_HEALTH);
            horse.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(HORSE_SPEED);
            horse.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(HORSE_JUMP);
            horse.setHealth(horse.getMaxHealth());
            horse.setPersistenceRequired();
            horse.addTag(HIS_HORSE);
            horse.setLeashedTo(LeashFenceKnotEntity.getOrCreateKnot(level, post), true);
        });
    }

    static Optional<Horse> horse(ServerLevel level, BlockPos tower) {
        return level.getEntitiesOfClass(Horse.class, new AABB(tower).inflate(AROUND), horse -> horse.getTags().contains(HIS_HORSE)).stream().findFirst();
    }

    static Optional<Person> deserter(ServerLevel level, BlockPos tower) {
        return level.getEntitiesOfClass(Person.class, new AABB(tower).inflate(AROUND), person -> person.isAlive() && person.who() == Person.Who.DESERTER).stream().findFirst();
    }

    static void mount(Horse horse, Person by) {
        horse.dropLeash(true, false);
        horse.teleportTo(by.getX(), by.getY(), by.getZ());
        by.startRiding(horse, true);
    }

    static void hand(Horse horse, Player to) {
        horse.setOwnerUUID(to.getUUID());
        horse.dropLeash(true, false);
        horse.removeTag(HIS_HORSE);
    }
}
