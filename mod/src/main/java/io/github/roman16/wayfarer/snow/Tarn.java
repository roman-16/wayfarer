package io.github.roman16.wayfarer.snow;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

public record Tarn(BlockPos lake, BlockPos glen) {
    public static final StreamCodec<ByteBuf, Tarn> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Tarn::lake, BlockPos.STREAM_CODEC, Tarn::glen, Tarn::new);
    static final int DEEP = 31;
    static final int FIRES = 5;
    static final int RADIUS = 34;
    private static final double AHEAD = 1.7;
    private static final double BOWL = 2.2;
    private static final double[][] DENS = {{75, 19, 10}, {190, 20, 16}, {305, 19, 21}, {130, 18, 25}};
    private static final int BELOW = 12;
    private static final int CHAMBER = 43;
    private static final int CHAMBER_DEGREES = 190;
    private static final int CHAMBER_OUT = 18;
    private static final int SHORE = 4;

    record Den(BlockPos floor, Vec3 out) {
        BlockPos fire() {
            return BlockPos.containing(Vec3.atCenterOf(floor).subtract(out.scale(AHEAD))).above();
        }
    }

    private double bearing() {
        return Math.atan2(glen.getZ() - lake.getZ(), glen.getX() - lake.getX());
    }

    private BlockPos around(double degrees, double out, int down) {
        double angle = bearing() + Math.toRadians(degrees);
        return new BlockPos((int) Math.round(lake.getX() + Math.cos(angle) * out), lake.getY() - down, (int) Math.round(lake.getZ() + Math.sin(angle) * out));
    }

    private static Vec3 flat(BlockPos from, BlockPos to) {
        return new Vec3(to.getX() - from.getX(), 0, to.getZ() - from.getZ()).normalize();
    }

    private BlockPos floor(int fire) {
        if (fire == 0) {
            return shore();
        }
        double[] den = DENS[fire - 1];
        return around(den[0], den[1], (int) den[2]);
    }

    BlockPos shore() {
        return around(0, RADIUS + SHORE, -1);
    }

    BlockPos chamber() {
        return around(CHAMBER_DEGREES, CHAMBER_OUT, CHAMBER);
    }

    BlockPos shard() {
        return chamber().above(2);
    }

    Den den(int fire) {
        BlockPos next = fire + 1 < FIRES ? floor(fire + 1) : chamber();
        return new Den(floor(fire), flat(floor(fire), next));
    }

    Vec3 back(int fire) {
        return flat(floor(fire), floor(fire - 1));
    }

    BlockPos fire(int which) {
        return which == 0 ? shore() : den(which).fire();
    }

    Vec3 gate(int fire, Vec3 way, double out) {
        Vec3 at = Vec3.atCenterOf(floor(fire).below(2)).add(way.scale(out));
        return at.with(Direction.Axis.Y, Math.max(at.y, lake.getY() - depth(away(at.x, at.z)) + 2));
    }

    Vec3 points(int fire) {
        return fire == 0 ? flat(shore(), floor(1)) : den(fire).out();
    }

    double depth(double away) {
        return away >= RADIUS ? 0 : DEEP * (1 - Math.pow(away / RADIUS, BOWL));
    }

    double away(double x, double z) {
        return Math.hypot(x - lake.getX() - 0.5, z - lake.getZ() - 0.5);
    }

    boolean over(BlockPos at) {
        return away(at.getX() + 0.5, at.getZ() + 0.5) <= RADIUS;
    }

    public boolean holds(BlockPos at) {
        return over(at) && at.getY() <= lake.getY() && at.getY() >= lake.getY() - CHAMBER - BELOW;
    }

    public double sunk(double y) {
        return Math.clamp((lake.getY() - y) / DEEP, 0, 1);
    }

    CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.put("lake", NbtUtils.writeBlockPos(lake));
        tag.put("glen", NbtUtils.writeBlockPos(glen));
        return tag;
    }

    static Tarn read(CompoundTag tag) {
        return new Tarn(NbtUtils.readBlockPos(tag, "lake").orElseThrow(), NbtUtils.readBlockPos(tag, "glen").orElseThrow());
    }
}
