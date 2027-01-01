package io.github.roman16.wayfarer.snow;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Beams;
import io.github.roman16.wayfarer.trip.Trip;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Snow extends Region {
    public static final String ID = "snow";
    public static final String NAME = "wayfarer_snow";
    private static final Factory<Snow> FACTORY = new Factory<>(Snow::new, Snow::load);
    private static final int RISES_AFTER = 3;

    private static volatile Seen known = Seen.NONE;

    private boolean green;
    private boolean home;
    private boolean lakeMade;
    private boolean glenMade;
    private long risesOn = -1;
    private Optional<Tarn> tarn = Optional.empty();
    private Told told = Told.NOTHING;
    private long toldOn;

    public Snow() {}

    public enum Told {
        NOTHING,
        NOTES,
        TRUTH
    }

    public record Seen(Optional<Tarn> tarn, boolean gift) implements CustomPacketPayload {
        public static final Seen NONE = new Seen(Optional.empty(), false);
        public static final Type<Seen> TYPE = new Type<>(Wayfarer.id("snow"));
        public static final StreamCodec<ByteBuf, Seen> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.optional(Tarn.STREAM_CODEC), Seen::tarn, ByteBufCodecs.BOOL, Seen::gift, Seen::new);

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

    public static boolean warms(Player player) {
        return player instanceof ServerPlayer server ? of(server.server).gift() : player.level().isClientSide() && known.gift();
    }

    public static Snow of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static Snow load(CompoundTag tag, HolderLookup.Provider registries) {
        Snow snow = new Snow();
        snow.restore(tag);
        snow.green = tag.getBoolean("green");
        snow.home = tag.getBoolean("home");
        snow.glenMade = tag.getBoolean("glen_made");
        snow.lakeMade = tag.getBoolean("lake_made");
        snow.risesOn = tag.getLong("rises_on");
        snow.tarn = tag.contains("tarn") ? Optional.of(Tarn.read(tag.getCompound("tarn"))) : Optional.empty();
        snow.told = Told.valueOf(tag.getString("told"));
        snow.toldOn = tag.getLong("told_on");
        return snow;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        keep(tag);
        tag.putBoolean("green", green);
        tag.putBoolean("home", home);
        tag.putBoolean("glen_made", glenMade);
        tag.putBoolean("lake_made", lakeMade);
        tag.putLong("rises_on", risesOn);
        tarn.ifPresent(place -> tag.put("tarn", place.write()));
        tag.putString("told", told.name());
        tag.putLong("told_on", toldOn);
        return tag;
    }

    public Seen seen() {
        return new Seen(tarn, gift());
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
        return Balance.get().beam().snowColour();
    }

    @Override
    public Optional<BlockPos> beam() {
        return tarn.map(Tarn::shard);
    }

    @Override
    public boolean risen(long dayTime) {
        return risesOn >= 0 && dayTime / Level.TICKS_PER_DAY >= risesOn;
    }

    boolean waits() {
        return risesOn < 0;
    }

    void rise(int done, long dayTime) {
        if (waits() && done >= RISES_AFTER) {
            boolean dark = Math.floorMod(dayTime, (long) Level.TICKS_PER_DAY) >= Balance.get().beam().duskTicks();
            risesOn = dayTime / Level.TICKS_PER_DAY + (dark ? 1 : 0);
            setDirty();
        }
    }

    public Optional<Tarn> tarn() {
        return tarn;
    }

    void settle(Tarn place) {
        tarn = Optional.of(place);
        setDirty();
    }

    Optional<Tarn> lake() {
        return tarn.filter(place -> lakeMade);
    }

    Optional<Tarn> glen() {
        return tarn.filter(place -> glenMade);
    }

    void makeLake() {
        lakeMade = true;
        setDirty();
    }

    void makeGlen() {
        glenMade = true;
        setDirty();
    }

    public boolean green() {
        return green;
    }

    void thaw(boolean thaws) {
        green = thaws;
        setDirty();
    }

    boolean home() {
        return home;
    }

    void home(boolean stands) {
        home = stands;
        setDirty();
    }

    public Told told() {
        return told;
    }

    long toldOn() {
        return toldOn;
    }

    void tell(Told what, long dayTime) {
        told = what;
        toldOn = dayTime / Level.TICKS_PER_DAY;
        setDirty();
    }

    @EventBusSubscriber(modid = Wayfarer.MODID)
    static final class Telling {
        private static final int CHECK_TICKS = 20;

        private Telling() {}

        @SubscribeEvent
        static void joined(PlayerEvent.PlayerLoggedInEvent event) {
            if (event.getEntity() instanceof ServerPlayer player) {
                PacketDistributor.sendToPlayer(player, of(player.server).seen());
            }
        }

        @SubscribeEvent
        static void tick(ServerTickEvent.Post event) {
            MinecraftServer server = event.getServer();
            Snow snow = of(server);
            if (server.getTickCount() % CHECK_TICKS != 0 || snow.tarn.isEmpty()) {
                return;
            }
            long time = server.overworld().getDayTime();
            snow.rise(Regions.done(server), time);
            Trip trip = Trip.of(server);
            if (!trip.said("snow.risen") && snow.risen(time) && !snow.done() && Beams.strength(server.overworld()) > 0.5f) {
                trip.say("snow.risen");
                Talks.narrate(server, "beam.wayfarer.snow.rises");
            }
        }
    }
}
