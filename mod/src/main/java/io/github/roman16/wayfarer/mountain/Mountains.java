package io.github.roman16.wayfarer.mountain;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.region.Region;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Mountains extends Region {
    public static final String ID = "mountains";
    public static final String NAME = "wayfarer_mountains";
    private static final Factory<Mountains> FACTORY = new Factory<>(Mountains::new, Mountains::load);

    private static volatile Seen known = Seen.NONE;

    private Optional<Who> guest = Optional.empty();
    private long guestAt;
    private boolean guestHere;
    private final Set<Integer> laid = new HashSet<>();
    private boolean made;
    private Optional<Peak> peak = Optional.empty();

    public Mountains() {}

    public record Seen(Optional<Peak> peak, boolean gift, Shard shard) implements CustomPacketPayload {
        public static final Seen NONE = new Seen(Optional.empty(), false, Shard.OPEN);
        public static final Type<Seen> TYPE = new Type<>(Wayfarer.id("mountains"));
        public static final StreamCodec<ByteBuf, Seen> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.optional(Peak.STREAM_CODEC), Seen::peak, ByteBufCodecs.BOOL, Seen::gift, ByteBufCodecs.idMapper(index -> Shard.values()[index], Shard::ordinal), Seen::shard, Seen::new);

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

    public static Mountains of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static Mountains load(CompoundTag tag, HolderLookup.Provider registries) {
        Mountains mountains = new Mountains();
        mountains.restore(tag);
        mountains.guest = tag.contains("guest") ? Optional.of(Who.valueOf(tag.getString("guest"))) : Optional.empty();
        mountains.guestAt = tag.getLong("guest_at");
        mountains.guestHere = tag.getBoolean("guest_here");
        Arrays.stream(tag.getIntArray("laid")).forEach(mountains.laid::add);
        mountains.made = tag.getBoolean("made");
        mountains.peak = tag.contains("peak") ? Optional.of(Peak.read(tag.getCompound("peak"))) : Optional.empty();
        return mountains;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        keep(tag);
        guest.ifPresent(who -> tag.putString("guest", who.name()));
        tag.putLong("guest_at", guestAt);
        tag.putBoolean("guest_here", guestHere);
        tag.putIntArray("laid", laid.stream().sorted().toList());
        tag.putBoolean("made", made);
        peak.ifPresent(place -> tag.put("peak", place.write()));
        return tag;
    }

    public Seen seen() {
        return new Seen(peak, gift(), shard());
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
        return Balance.get().beam().mountainsColour();
    }

    @Override
    public Optional<BlockPos> beam() {
        return peak.map(place -> Library.stove(place.frame()));
    }

    public Optional<Peak> peak() {
        return peak;
    }

    void settle(Peak place) {
        peak = Optional.of(place);
        setDirty();
    }

    boolean made() {
        return made;
    }

    void make() {
        made = true;
        setDirty();
    }

    boolean laid(int part) {
        return laid.contains(part);
    }

    void lay(int part) {
        laid.add(part);
        setDirty();
    }

    Optional<Peak> library() {
        return peak.filter(place -> made);
    }

    public boolean taken() {
        return shard() == Shard.TAKEN;
    }

    public Optional<Who> guest() {
        return guest;
    }

    long guestAt() {
        return guestAt;
    }

    boolean guestHere() {
        return guestHere;
    }

    void invite(Who who, long gameTime) {
        guest = Optional.of(who);
        guestAt = gameTime;
        setDirty();
    }

    void guestComes() {
        guestHere = true;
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
