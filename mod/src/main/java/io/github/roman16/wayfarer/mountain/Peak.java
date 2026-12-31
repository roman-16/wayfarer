package io.github.roman16.wayfarer.mountain;

import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public record Peak(BlockPos base, Direction front, List<BlockPos> way) {
    public static final StreamCodec<ByteBuf, Peak> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Peak::base, Direction.STREAM_CODEC, Peak::front, BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()), Peak::way, Peak::new);
    static final int TERRACE = 21;
    static final int WIDE = 512;
    private static final int LEANS_DEGREES = 30;
    private static final int LOW = 112;
    private static final int RISES = 40;

    record Step(Vec3 at, Vec3 along) {
        Vec3 side() {
            return new Vec3(-along.z, 0, along.x);
        }
    }

    Frame frame() {
        return new Frame(base, front);
    }

    public Vec3 door() {
        return Vec3.atBottomCenterOf(frame().at(0, 1, TERRACE - 6));
    }

    public BlockPos foot() {
        return way.getFirst();
    }

    double length() {
        double length = 0;
        for (int each = 1; each < way.size(); each++) {
            length += flat(way.get(each - 1), way.get(each));
        }
        return length;
    }

    private static double flat(BlockPos one, BlockPos other) {
        return Math.hypot(one.getX() - other.getX(), one.getZ() - other.getZ());
    }

    Step step(double far) {
        double left = Math.max(0, far);
        for (int each = 1; each < way.size(); each++) {
            BlockPos from = way.get(each - 1);
            BlockPos to = way.get(each);
            double length = flat(from, to);
            if (left <= length || each == way.size() - 1) {
                Vec3 along = new Vec3(to.getX() - from.getX(), 0, to.getZ() - from.getZ()).normalize();
                return new Step(Vec3.atLowerCornerOf(from).lerp(Vec3.atLowerCornerOf(to), Math.min(1, left / length)).add(0.5, 0, 0.5), along);
            }
            left -= length;
        }
        throw new IllegalStateException("a way needs two places");
    }

    private Vec3 prevailing() {
        Vec3 up = new Vec3(base.getX() - foot().getX(), 0, base.getZ() - foot().getZ()).normalize();
        Vec3 across = new Vec3(-up.z, 0, up.x);
        return Works.mix(base, 2) == 0 ? across : across.scale(-1);
    }

    public Vec3 wind(long gust) {
        int lean = Works.mix(base.offset((int) (gust * 31), 0, (int) (gust * 17)), 3) - 1;
        return prevailing().yRot((float) Math.toRadians(lean * LEANS_DEGREES));
    }

    public double windy(Vec3 at) {
        double away = Math.hypot(at.x - base.getX(), at.z - base.getZ());
        return away > WIDE ? 0 : Mth.clamp((at.y - (base.getY() - LOW)) / RISES, 0, 1);
    }

    CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.put("base", NbtUtils.writeBlockPos(base));
        tag.putInt("front", front.get2DDataValue());
        tag.putLongArray("way", way.stream().map(BlockPos::asLong).toList());
        return tag;
    }

    static Peak read(CompoundTag tag) {
        return new Peak(NbtUtils.readBlockPos(tag, "base").orElseThrow(), Direction.from2DDataValue(tag.getInt("front")), Arrays.stream(tag.getLongArray("way")).mapToObj(BlockPos::of).toList());
    }
}
