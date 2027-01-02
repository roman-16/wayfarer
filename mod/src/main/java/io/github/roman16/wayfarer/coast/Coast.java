package io.github.roman16.wayfarer.coast;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.region.Region.Shard;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

public final class Coast extends Region {
    public static final String ID = "coast";
    public static final String NAME = "wayfarer_coast";
    private static final Factory<Coast> FACTORY = new Factory<>(Coast::new, Coast::load);
    private static final int NEVER = -1;

    private static volatile Seen known = Seen.NONE;

    private boolean berthaBack;
    private long catchDay = NEVER;
    private double fallen;
    private long fallenDay;
    private Optional<Hollow> hollow = Optional.empty();
    private final Map<Family, Home> homes = new EnumMap<>(Family.class);
    private boolean made;
    private final List<BlockPos> plots = new ArrayList<>();
    private Optional<BlockPos> pond = Optional.empty();
    private final List<BlockPos> refused = new ArrayList<>();
    private boolean settled;
    private final List<BlockPos> strange = new ArrayList<>();
    private long supperDay = NEVER;

    public Coast() {}

    public record Home(BlockPos door, Direction out, List<BlockPos> beds, boolean built) {
        BlockPos step() {
            return door.relative(out, 2);
        }

        static Home read(CompoundTag tag) {
            List<BlockPos> beds = new ArrayList<>();
            for (long bed : tag.getLongArray("beds")) {
                beds.add(BlockPos.of(bed));
            }
            return new Home(NbtUtils.readBlockPos(tag, "door").orElseThrow(), Direction.from2DDataValue(tag.getInt("out")), List.copyOf(beds), tag.getBoolean("built"));
        }

        CompoundTag write() {
            CompoundTag tag = new CompoundTag();
            tag.put("door", NbtUtils.writeBlockPos(door));
            tag.putInt("out", out.get2DDataValue());
            tag.putLongArray("beds", beds.stream().map(BlockPos::asLong).toList());
            tag.putBoolean("built", built);
            return tag;
        }
    }

    public record Seen(Optional<Hollow> stands, boolean gift, Shard shard) implements CustomPacketPayload {
        public static final Seen NONE = new Seen(Optional.empty(), false, Shard.OPEN);
        public static final Type<Seen> TYPE = new Type<>(Wayfarer.id("coast"));
        public static final StreamCodec<ByteBuf, Seen> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.optional(Hollow.STREAM_CODEC), Seen::stands, ByteBufCodecs.BOOL, Seen::gift,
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

    public static Coast of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static Coast load(CompoundTag tag, HolderLookup.Provider registries) {
        Coast coast = new Coast();
        coast.restore(tag);
        coast.berthaBack = tag.getBoolean("bertha_back");
        coast.catchDay = tag.getLong("catch_day");
        coast.fallen = tag.getDouble("fallen");
        coast.fallenDay = tag.getLong("fallen_day");
        coast.hollow = tag.contains("hollow") ? Optional.of(Hollow.read(tag.getCompound("hollow"))) : Optional.empty();
        CompoundTag homes = tag.getCompound("homes");
        homes.getAllKeys().forEach(family -> coast.homes.put(Family.valueOf(family), Home.read(homes.getCompound(family))));
        coast.made = tag.getBoolean("made");
        for (long plot : tag.getLongArray("plots")) {
            coast.plots.add(BlockPos.of(plot));
        }
        coast.pond = NbtUtils.readBlockPos(tag, "pond");
        for (long bed : tag.getLongArray("refused")) {
            coast.refused.add(BlockPos.of(bed));
        }
        coast.settled = tag.getBoolean("settled");
        for (long bed : tag.getLongArray("strange")) {
            coast.strange.add(BlockPos.of(bed));
        }
        coast.supperDay = tag.getLong("supper_day");
        return coast;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        keep(tag);
        tag.putBoolean("bertha_back", berthaBack);
        tag.putLong("catch_day", catchDay);
        tag.putDouble("fallen", fallen);
        tag.putLong("fallen_day", fallenDay);
        hollow.ifPresent(place -> tag.put("hollow", place.write()));
        CompoundTag saved = new CompoundTag();
        homes.forEach((family, home) -> saved.put(family.name(), home.write()));
        tag.put("homes", saved);
        tag.putBoolean("made", made);
        tag.putLongArray("plots", plots.stream().map(BlockPos::asLong).toList());
        pond.ifPresent(at -> tag.put("pond", NbtUtils.writeBlockPos(at)));
        tag.putLongArray("refused", refused.stream().map(BlockPos::asLong).toList());
        tag.putBoolean("settled", settled);
        tag.putLongArray("strange", strange.stream().map(BlockPos::asLong).toList());
        tag.putLong("supper_day", supperDay);
        return tag;
    }

    public Seen seen() {
        return new Seen(hollow.filter(place -> fallen < 1), gift(), shard());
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
        return Balance.get().beam().coastColour();
    }

    @Override
    public Optional<BlockPos> beam() {
        return hollow.map(place -> place.middle().above(2));
    }

    public Optional<Hollow> hollow() {
        return hollow;
    }

    public void settle(Hollow place) {
        hollow = Optional.of(place);
        setDirty();
    }

    boolean made() {
        return made;
    }

    void make(List<BlockPos> found, List<BlockPos> beds) {
        made = true;
        plots.addAll(found);
        strange.addAll(beds);
        setDirty();
    }

    List<BlockPos> strange() {
        return List.copyOf(strange);
    }

    List<BlockPos> refused() {
        return List.copyOf(refused);
    }

    void refuse(List<BlockPos> beds) {
        refused.addAll(beds);
        setDirty();
    }

    void offer() {
        refused.clear();
        setDirty();
    }

    List<BlockPos> plots() {
        return List.copyOf(plots);
    }

    double fallen() {
        return fallen;
    }

    void fall(double to, long day) {
        fallen = Math.min(1, to);
        fallenDay = day;
        setDirty();
    }

    public boolean taken() {
        return shard() == Shard.TAKEN;
    }

    boolean falling() {
        return taken() && fallen < 1;
    }

    boolean drowned() {
        return fallen >= 1;
    }

    public boolean sinks(BlockPos at) {
        return taken() && at.getY() <= Hollow.SEA && hollow.filter(place -> place.holds(at.getX() + 0.5, at.getZ() + 0.5)).isPresent();
    }

    long fallenDay() {
        return fallenDay;
    }

    Optional<Home> home(Family family) {
        return Optional.ofNullable(homes.get(family));
    }

    void house(Family family, Home home) {
        homes.put(family, home);
        setDirty();
    }

    boolean moved(Family family) {
        return home(family).filter(home -> !home.built()).isPresent();
    }

    public boolean adrift(Who who) {
        return who.fishes() && taken() && !moved(Family.of(who));
    }

    public boolean builds() {
        return !taken() && (Moving.begun() || waiting().size() < Family.values().length);
    }

    public boolean everyoneMoved() {
        return waiting().isEmpty();
    }

    Set<Family> waiting() {
        Set<Family> waiting = EnumSet.allOf(Family.class);
        waiting.removeIf(this::moved);
        return waiting;
    }

    boolean isSettled() {
        return settled;
    }

    void settled(Optional<BlockPos> water) {
        settled = true;
        pond = water;
        setDirty();
    }

    Optional<BlockPos> pond() {
        return pond;
    }

    boolean berthaBack() {
        return berthaBack;
    }

    void bringBertha() {
        berthaBack = true;
        setDirty();
    }

    boolean supper(long day) {
        boolean first = supperDay != day;
        supperDay = day;
        setDirty();
        return first;
    }

    boolean fish(long day) {
        boolean first = catchDay != day;
        catchDay = day;
        setDirty();
        return first;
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
