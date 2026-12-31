package io.github.roman16.wayfarer.jungle;

import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

public record Grounds(BlockPos base, Direction front) {
    public static final StreamCodec<ByteBuf, Grounds> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Grounds::base, Direction.STREAM_CODEC, Grounds::front, Grounds::new);
    static final int DOOR = 23;
    static final int EDGE = 31;
    static final int FOOT = 17;
    static final int HALF = 16;
    static final int LANE = 29;
    static final int PLAZA = 24;
    static final int ROOMS = 4;
    static final int TERRACE = 5;
    static final int TOP = 18;
    static final int WALL = 5;
    private static final double GATE_HALF = 2.5;
    private static final int[] FLOORS = {1, 3, 5, 7};

    record Local(double along, double up, double out) {}

    static int floor(int room) {
        return FLOORS[room];
    }

    static int landing(int corner) {
        return FLOORS[Math.max(0, corner - 1)];
    }

    static int seat(int room, int out) {
        return out > FOOT ? floor(room) : floor(room) + 1 + (int) Math.ceil((FOOT - out + 1) * (TOP - floor(room) - 1) / (double) (FOOT - TERRACE + 1));
    }

    Frame side(int room) {
        Direction out = front;
        for (int turn = 0; turn < room; turn++) {
            out = out.getCounterClockWise();
        }
        return new Frame(base, out);
    }

    Local local(int room, Vec3 at) {
        Frame side = side(room);
        Vec3 off = at.subtract(Vec3.atBottomCenterOf(base));
        return new Local(off.dot(Vec3.atLowerCornerOf(side.right().getNormal())), off.y, off.dot(Vec3.atLowerCornerOf(side.front().getNormal())));
    }

    Vec3 at(int room, double along, double up, double out) {
        Frame side = side(room);
        return Vec3.atBottomCenterOf(base).add(Vec3.atLowerCornerOf(side.right().getNormal()).scale(along)).add(Vec3.atLowerCornerOf(side.front().getNormal()).scale(out)).add(0, up, 0);
    }

    Optional<Integer> room(Vec3 at) {
        return IntStream.range(0, ROOMS).filter(room -> {
            Local local = local(room, at);
            return Math.abs(local.along()) <= HALF + 0.5 && local.out() >= FOOT + 0.5 && local.out() <= LANE + 0.5;
        }).boxed().findFirst();
    }

    Optional<Integer> corner(Vec3 at) {
        return IntStream.range(0, ROOMS).filter(room -> {
            Local local = local(room, at);
            return local.along() > HALF + 0.5 && local.along() <= LANE + 0.5 && local.out() >= FOOT + 0.5 && local.out() <= LANE + 0.5;
        }).boxed().findFirst();
    }

    Vec3 start(int room) {
        return room == ROOMS ? at(ROOMS - 1, -HALF + 3, floor(ROOMS - 1) + 1, DOOR + 0.5) : at(room, LANE - 4, landing(room) + 1, DOOR + 0.5);
    }

    float startYaw(int room) {
        return room == ROOMS ? side(ROOMS - 1).back().toYRot() : side(room).left().toYRot();
    }

    Vec3 spout() {
        return at(0, -DOOR, 4, EDGE + 4);
    }

    boolean throat(Vec3 at) {
        Local local = local(0, at);
        return Math.abs(local.along() - DOOR) <= GATE_HALF && local.up() < WALL && local.out() > LANE + 0.5 && local.out() < EDGE + 3;
    }

    boolean before(Vec3 at) {
        return local(0, at).out() >= EDGE + 3;
    }

    BlockPos shard() {
        return base.above(TOP + 2);
    }

    boolean onTop(Vec3 at) {
        double middle = Math.max(Math.abs(at.x - base.getX() - 0.5), Math.abs(at.z - base.getZ() - 0.5));
        return middle <= TERRACE + 1 && at.y >= base.getY() + TOP;
    }

    boolean within(Vec3 at) {
        return Math.max(Math.abs(at.x - base.getX() - 0.5), Math.abs(at.z - base.getZ() - 0.5)) <= EDGE + 1.5;
    }

    public double away(Vec3 at) {
        return Math.max(Math.abs(at.x - base.getX() - 0.5), Math.abs(at.z - base.getZ() - 0.5));
    }

    boolean near(BlockPos at, int blocks) {
        return away(Vec3.atCenterOf(at)) <= blocks;
    }

    static Grounds read(CompoundTag tag) {
        return new Grounds(NbtUtils.readBlockPos(tag, "base").orElseThrow(), Direction.from2DDataValue(tag.getInt("front")));
    }

    CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.put("base", NbtUtils.writeBlockPos(base));
        tag.putInt("front", front.get2DDataValue());
        return tag;
    }
}
