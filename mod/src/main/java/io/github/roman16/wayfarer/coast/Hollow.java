package io.github.roman16.wayfarer.coast;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public record Hollow(BlockPos middle, BlockPos cliff, int shore) {
    public static final StreamCodec<ByteBuf, Hollow> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Hollow::middle, BlockPos.STREAM_CODEC, Hollow::cliff, ByteBufCodecs.VAR_INT, Hollow::shore, Hollow::new);
    public static final int RADIUS = 27;
    public static final int SEA = 62;
    static final double RINGS = 0.6;
    private static final double PATH_HALF = 3.5;
    private static final double PATH_WAVES = 0.6;
    private static final int BELOW = 6;
    private static final int FARTHEST = 160;
    private static final int ONTO_LAND = 4;

    static Hollow read(CompoundTag tag) {
        return new Hollow(NbtUtils.readBlockPos(tag, "middle").orElseThrow(), NbtUtils.readBlockPos(tag, "cliff").orElseThrow(), tag.getInt("shore"));
    }

    CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.put("middle", NbtUtils.writeBlockPos(middle));
        tag.put("cliff", NbtUtils.writeBlockPos(cliff));
        tag.putInt("shore", shore);
        return tag;
    }

    public double length() {
        return Math.hypot(cliff.getX() - middle.getX(), cliff.getZ() - middle.getZ());
    }

    private double wayX() {
        return (cliff.getX() - middle.getX()) / length();
    }

    private double wayZ() {
        return (cliff.getZ() - middle.getZ()) / length();
    }

    public double along(double x, double z) {
        return (x - middle.getX() - 0.5) * wayX() + (z - middle.getZ() - 0.5) * wayZ();
    }

    double aside(double x, double z) {
        return (z - middle.getZ() - 0.5) * wayX() - (x - middle.getX() - 0.5) * wayZ();
    }

    public Vec3 line(double along, double aside) {
        return new Vec3(middle.getX() + 0.5 + wayX() * along - wayZ() * aside, middle.getY() + 1, middle.getZ() + 0.5 + wayZ() * along + wayX() * aside);
    }

    public Direction gate() {
        return Direction.getNearest(wayX(), 0, wayZ());
    }

    public double out(double x, double z) {
        double dx = x - middle.getX() - 0.5;
        double dz = z - middle.getZ() - 0.5;
        double angle = Math.atan2(dz, dx);
        return Math.hypot(dx, dz) / (RADIUS * (1 + 0.07 * Math.sin(3 * angle + 1) + 0.05 * Math.sin(5 * angle)));
    }

    public boolean path(double x, double z) {
        double along = along(x, z);
        return along > 0 && along < shore + ONTO_LAND && Math.abs(aside(x, z)) < PATH_HALF + PATH_WAVES * Math.sin(along * 0.4);
    }

    public boolean near(BlockPos at, int more) {
        return Math.abs(at.getX() - middle.getX()) < FARTHEST + more && Math.abs(at.getZ() - middle.getZ()) < FARTHEST + more;
    }

    public boolean holds(double x, double z) {
        return out(x, z) < 1 || path(x, z);
    }

    double turn(double x, double z) {
        return path(x, z) ? RINGS + (1 - RINGS) * Mth.clamp(along(x, z) / (shore + ONTO_LAND), 0, 1) : RINGS * (1 - Math.min(1, out(x, z)));
    }

    public boolean dry(BlockPos at, double fallen) {
        double x = at.getX() + 0.5;
        double z = at.getZ() + 0.5;
        return near(at, 0) && at.getY() > middle.getY() - BELOW && holds(x, z) && turn(x, z) >= fallen;
    }

    int slope(double along) {
        double from = RADIUS * 0.9;
        return middle.getY() + (int) Math.round((SEA - middle.getY()) * Mth.clamp((along - from) / (shore - from), 0, 1));
    }

    double wall(Direction way) {
        double reach = 1;
        while (out(middle.getX() + 0.5 + way.getStepX() * reach, middle.getZ() + 0.5 + way.getStepZ() * reach) < 1) {
            reach += 0.5;
        }
        return reach;
    }
}
