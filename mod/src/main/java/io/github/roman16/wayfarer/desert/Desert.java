package io.github.roman16.wayfarer.desert;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Region;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Desert extends Region {
    public static final String ID = "desert";
    public static final String NAME = "wayfarer_desert";
    private static final Factory<Desert> FACTORY = new Factory<>(Desert::new, Desert::load);
    private static final int FOOT = 72;

    private static volatile Seen known = Seen.NONE;

    private Optional<Bed> bed = Optional.empty();
    private Optional<BlockPos> camp = Optional.empty();
    private double foot = FOOT;
    private boolean emptied;
    private boolean fatherKnown;
    private boolean goatGone;
    private Optional<BlockPos> middle = Optional.empty();
    private final List<BlockPos> plots = new ArrayList<>();
    private int pulls;
    private int village;
    private long villageDay;
    private double x;
    private double z;

    public Desert() {}

    public record Bed(BlockPos at, float yaw) {
        public static final StreamCodec<ByteBuf, Bed> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Bed::at, ByteBufCodecs.FLOAT, Bed::yaw, Bed::new);
    }

    public record Seen(Optional<BlockPos> middle, boolean gift, Shard shard) implements CustomPacketPayload {
        public static final Seen NONE = new Seen(Optional.empty(), false, Shard.OPEN);
        public static final Type<Seen> TYPE = new Type<>(Wayfarer.id("desert"));
        public static final StreamCodec<ByteBuf, Seen> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Seen::middle, ByteBufCodecs.BOOL, Seen::gift,
                ByteBufCodecs.idMapper(index -> Shard.values()[index], Shard::ordinal), Seen::shard, Seen::new);

        @Override
        public Type<Seen> type() {
            return TYPE;
        }
    }

    public static Seen known() {
        return known;
    }

    public static void know(Seen seen) {
        known = seen;
    }

    public static Desert of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static Desert load(CompoundTag tag, HolderLookup.Provider registries) {
        Desert desert = new Desert();
        desert.restore(tag);
        desert.bed = NbtUtils.readBlockPos(tag, "bed").map(at -> new Bed(at, tag.getFloat("bed_yaw")));
        desert.camp = NbtUtils.readBlockPos(tag, "camp");
        desert.emptied = tag.getBoolean("emptied");
        desert.fatherKnown = tag.getBoolean("father_known");
        desert.foot = tag.getDouble("foot");
        desert.goatGone = tag.getBoolean("goat_gone");
        desert.middle = NbtUtils.readBlockPos(tag, "middle");
        for (long plot : tag.getLongArray("plots")) {
            desert.plots.add(BlockPos.of(plot));
        }
        desert.pulls = tag.getInt("pulls");
        desert.village = tag.getInt("village");
        desert.villageDay = tag.getLong("village_day");
        desert.x = tag.getDouble("x");
        desert.z = tag.getDouble("z");
        return desert;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        keep(tag);
        bed.ifPresent(lies -> {
            tag.put("bed", NbtUtils.writeBlockPos(lies.at()));
            tag.putFloat("bed_yaw", lies.yaw());
        });
        camp.ifPresent(at -> tag.put("camp", NbtUtils.writeBlockPos(at)));
        tag.putBoolean("emptied", emptied);
        tag.putBoolean("father_known", fatherKnown);
        tag.putDouble("foot", foot);
        tag.putBoolean("goat_gone", goatGone);
        middle.ifPresent(at -> tag.put("middle", NbtUtils.writeBlockPos(at)));
        tag.putLongArray("plots", plots.stream().map(BlockPos::asLong).toList());
        tag.putInt("pulls", pulls);
        tag.putInt("village", village);
        tag.putLong("village_day", villageDay);
        tag.putDouble("x", x);
        tag.putDouble("z", z);
        return tag;
    }

    public Seen seen() {
        return new Seen(middle, gift(), shard());
    }

    @Override
    public void show(MinecraftServer server) {
        PacketDistributor.sendToAllPlayers(seen());
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public int colour() {
        return Balance.get().beam().desertColour();
    }

    @Override
    public Optional<BlockPos> beam() {
        return middle.map(at -> BlockPos.containing(x, foot, z));
    }

    public Optional<BlockPos> middle() {
        return middle;
    }

    public void settle(BlockPos at) {
        middle = Optional.of(at);
        x = at.getX();
        z = at.getZ();
        setDirty();
    }

    public boolean holds(double atX, double atZ, double share) {
        return middle.filter(at -> Math.hypot(atX - at.getX(), atZ - at.getZ()) <= Balance.get().desert().regionBlocks() * share).isPresent();
    }

    double x() {
        return x;
    }

    double z() {
        return z;
    }

    void moveTo(double toX, double toZ) {
        x = toX;
        z = toZ;
        setDirty();
    }

    void stand(double height) {
        if (foot != height) {
            foot = height;
            setDirty();
        }
    }

    public Optional<Bed> bed() {
        return bed;
    }

    void lieDown(Bed place) {
        bed = Optional.of(place);
        x = place.at().getX() + 0.5;
        z = place.at().getZ() + 0.5;
        setDirty();
    }

    Optional<BlockPos> camp() {
        return camp;
    }

    void camp(BlockPos at) {
        camp = Optional.of(at);
        setDirty();
    }

    boolean emptied() {
        return emptied;
    }

    void empty() {
        emptied = true;
        setDirty();
    }

    boolean fatherKnown() {
        return fatherKnown;
    }

    void meetFather() {
        fatherKnown = true;
        setDirty();
    }

    boolean goatGone() {
        return goatGone;
    }

    void loseGoat() {
        goatGone = true;
        setDirty();
    }

    List<BlockPos> plots() {
        return List.copyOf(plots);
    }

    void plot(BlockPos at) {
        plots.add(at.immutable());
        setDirty();
    }

    int pulls() {
        return pulls;
    }

    void pull() {
        pulls++;
        setDirty();
    }

    int village() {
        return village;
    }

    long villageDay() {
        return villageDay;
    }

    void grow(long day) {
        village++;
        villageDay = day;
        setDirty();
    }

    @EventBusSubscriber(modid = Wayfarer.MODID)
    static final class Telling {
        private Telling() {}

        @SubscribeEvent
        static void joined(PlayerEvent.PlayerLoggedInEvent event) {
            if (event.getEntity() instanceof ServerPlayer player) {
                PacketDistributor.sendToPlayer(player, of(player.server).seen());
            }
        }
    }
}
