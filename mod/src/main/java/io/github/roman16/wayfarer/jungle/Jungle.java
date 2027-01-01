package io.github.roman16.wayfarer.jungle;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Region;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Jungle extends Region {
    public static final String ID = "jungle";
    public static final String NAME = "wayfarer_jungle";
    private static final Factory<Jungle> FACTORY = new Factory<>(Jungle::new, Jungle::load);

    private static volatile Seen known = Seen.NONE;

    private Captive captain = Captive.HANGS;
    private boolean doorOpen;
    private final Map<Integer, Integer> falls = new HashMap<>();
    private CompoundTag given = new CompoundTag();
    private Optional<Grounds> grounds = Optional.empty();
    private boolean home;
    private boolean made;
    private final Map<UUID, Integer> reached = new HashMap<>();

    public Jungle() {}

    enum Captive {
        FREE,
        GONE,
        HANGS
    }

    public record Seen(Optional<Grounds> festival, boolean gift, Shard shard) implements CustomPacketPayload {
        public static final Seen NONE = new Seen(Optional.empty(), false, Shard.OPEN);
        public static final Type<Seen> TYPE = new Type<>(Wayfarer.id("jungle"));
        public static final StreamCodec<ByteBuf, Seen> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.optional(Grounds.STREAM_CODEC), Seen::festival, ByteBufCodecs.BOOL, Seen::gift,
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

    public static Jungle of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static Jungle load(CompoundTag tag, HolderLookup.Provider registries) {
        Jungle jungle = new Jungle();
        jungle.restore(tag);
        jungle.captain = Captive.valueOf(tag.getString("captain"));
        jungle.doorOpen = tag.getBoolean("door_open");
        CompoundTag falls = tag.getCompound("falls");
        falls.getAllKeys().forEach(room -> jungle.falls.put(Integer.parseInt(room), falls.getInt(room)));
        jungle.given = tag.getCompound("given");
        jungle.grounds = tag.contains("grounds") ? Optional.of(Grounds.read(tag.getCompound("grounds"))) : Optional.empty();
        jungle.home = tag.getBoolean("home");
        jungle.made = tag.getBoolean("made");
        CompoundTag reached = tag.getCompound("reached");
        reached.getAllKeys().forEach(player -> jungle.reached.put(UUID.fromString(player), reached.getInt(player)));
        return jungle;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        keep(tag);
        tag.putString("captain", captain.name());
        tag.putBoolean("door_open", doorOpen);
        CompoundTag savedFalls = new CompoundTag();
        falls.forEach((room, times) -> savedFalls.putInt(room.toString(), times));
        tag.put("falls", savedFalls);
        tag.put("given", given);
        grounds.ifPresent(place -> tag.put("grounds", place.write()));
        tag.putBoolean("home", home);
        tag.putBoolean("made", made);
        CompoundTag savedReached = new CompoundTag();
        reached.forEach((player, room) -> savedReached.putInt(player.toString(), room));
        tag.put("reached", savedReached);
        return tag;
    }

    public Seen seen() {
        return new Seen(festival(), gift(), shard());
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
        return Balance.get().beam().jungleColour();
    }

    @Override
    public Optional<BlockPos> beam() {
        return grounds.map(Grounds::shard);
    }

    public Optional<Grounds> grounds() {
        return grounds;
    }

    void settle(Grounds place) {
        grounds = Optional.of(place);
        setDirty();
    }

    boolean made() {
        return made;
    }

    void make() {
        made = true;
        setDirty();
    }

    Optional<Grounds> festival() {
        return grounds.filter(place -> made && !home);
    }

    Optional<Grounds> afterwards() {
        return grounds.filter(place -> home);
    }

    public boolean hears(Vec3 at) {
        return festival().filter(place -> place.away(at) < Crowd.NEAR_BLOCKS).isPresent();
    }

    boolean taken() {
        return shard() == Shard.TAKEN;
    }

    void goHome() {
        home = true;
        setDirty();
    }

    int reached(UUID player) {
        return reached.getOrDefault(player, 0);
    }

    void reach(UUID player, int room) {
        if (room > reached(player)) {
            reached.put(player, room);
            setDirty();
        }
    }

    int furthest() {
        return reached.values().stream().mapToInt(Integer::intValue).max().orElse(0);
    }

    int falls(int room) {
        return falls.getOrDefault(room, 0);
    }

    void falls(int room, int times) {
        falls.put(room, times);
        setDirty();
    }

    boolean helped(int room) {
        return falls(room) >= Balance.get().temple().helpFalls();
    }

    Captive captain() {
        return captain;
    }

    void captain(Captive now) {
        captain = now;
        setDirty();
    }

    boolean doorOpen() {
        return doorOpen;
    }

    void openDoor() {
        doorOpen = true;
        setDirty();
    }

    public Optional<CompoundTag> given() {
        return Optional.of(given).filter(thing -> !thing.isEmpty());
    }

    public void returned() {
        given = new CompoundTag();
        setDirty();
    }

    public boolean freedCaptain() {
        return captain != Captive.HANGS;
    }

    void put(CompoundTag thing) {
        given = thing;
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
