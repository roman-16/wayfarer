package io.github.roman16.wayfarer.town;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Region;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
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
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Forest extends Region {
    public static final String ID = "forest";
    public static final String NAME = "wayfarer_forest";
    private static final Factory<Forest> FACTORY = new Factory<>(Forest::new, Forest::load);
    private static final int NOT_YET = Integer.MIN_VALUE;

    public enum Told {
        NOTHING,
        LIE,
        TRUTH
    }

    private static volatile Seen known = Seen.NONE;

    private long crossUntil;
    private Optional<BlockPos> head = Optional.empty();
    private boolean headRaised;
    private boolean horseBack;
    private Optional<Home> home = Optional.empty();
    private int risen = NOT_YET;
    private boolean shardLies;
    private Optional<BlockPos> shine = Optional.empty();
    private Optional<Town.Site> site = Optional.empty();
    private Told told = Told.NOTHING;
    private long toldAt;

    public Forest() {}

    public record Home(BlockPos middle, Direction facing) {
        private static final int LAMP_ASIDE = 3;
        private static final int LAMP_OUT = 6;
        private static final int LAMP_UP = 3;

        public BlockPos at(int right, int up, int out) {
            return middle.relative(facing.getClockWise(), right).above(up).relative(facing, out);
        }

        public BlockPos lamp() {
            return at(LAMP_ASIDE, LAMP_UP, LAMP_OUT);
        }
    }

    public record Seen(Optional<Town.Site> site, Optional<BlockPos> head, boolean gift, Shard shard) implements CustomPacketPayload {
        public static final Seen NONE = new Seen(Optional.empty(), Optional.empty(), false, Shard.OPEN);
        public static final Type<Seen> TYPE = new Type<>(Wayfarer.id("forest"));
        public static final StreamCodec<ByteBuf, Seen> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.optional(Town.Site.STREAM_CODEC), Seen::site,
                ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Seen::head, ByteBufCodecs.BOOL, Seen::gift,
                ByteBufCodecs.idMapper(index -> Shard.values()[index], Shard::ordinal), Seen::shard, Seen::new);

        @Override
        public Type<Seen> type() {
            return TYPE;
        }

        public Optional<Town.Way> way() {
            return site.flatMap(town -> head.map(entrance -> new Town.Way(town, entrance)));
        }

        public boolean dark(BlockPos at) {
            return way().map(way -> way.dark(at)).orElseGet(() -> site.filter(town -> town.box().isInside(at)).isPresent());
        }
    }

    public static Seen known() {
        return known;
    }

    public static void know(Seen seen) {
        known = seen;
    }

    public static Forest of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static Forest load(CompoundTag tag, HolderLookup.Provider registries) {
        Forest forest = new Forest();
        forest.restore(tag);
        forest.crossUntil = tag.getLong("cross_until");
        forest.head = NbtUtils.readBlockPos(tag, "head");
        forest.headRaised = tag.getBoolean("head_raised");
        forest.horseBack = tag.getBoolean("horse_back");
        forest.home = NbtUtils.readBlockPos(tag, "home").map(middle -> new Home(middle, Direction.from2DDataValue(tag.getInt("home_facing"))));
        forest.risen = tag.getInt("risen");
        forest.shardLies = tag.getBoolean("shard_lies");
        forest.shine = NbtUtils.readBlockPos(tag, "shine");
        forest.site = NbtUtils.readBlockPos(tag, "site").map(middle -> new Town.Site(middle, Direction.from2DDataValue(tag.getInt("gate"))));
        forest.told = Told.valueOf(tag.getString("told"));
        forest.toldAt = tag.getLong("told_at");
        return forest;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        keep(tag);
        tag.putLong("cross_until", crossUntil);
        head.ifPresent(at -> tag.put("head", NbtUtils.writeBlockPos(at)));
        tag.putBoolean("head_raised", headRaised);
        tag.putBoolean("horse_back", horseBack);
        home.ifPresent(hut -> {
            tag.put("home", NbtUtils.writeBlockPos(hut.middle()));
            tag.putInt("home_facing", hut.facing().get2DDataValue());
        });
        tag.putInt("risen", risen);
        tag.putBoolean("shard_lies", shardLies);
        shine.ifPresent(at -> tag.put("shine", NbtUtils.writeBlockPos(at)));
        site.ifPresent(town -> {
            tag.put("site", NbtUtils.writeBlockPos(town.middle()));
            tag.putInt("gate", town.gate().get2DDataValue());
        });
        tag.putString("told", told.name());
        tag.putLong("told_at", toldAt);
        return tag;
    }

    public Seen seen() {
        return new Seen(site, head.filter(at -> headRaised), gift(), shard());
    }

    @Override
    public void show(MinecraftServer server) {
        PacketDistributor.sendToAllPlayers(seen());
    }

    public Optional<Town.Site> site() {
        return site;
    }

    public void settle(Town.Site town) {
        site = Optional.of(town);
        Town.build(town);
        setDirty();
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public int colour() {
        return Balance.get().beam().forestColour();
    }

    @Override
    public Optional<BlockPos> beam() {
        return site.map(town -> town.middle().above(Town.COVER));
    }

    public Optional<Town.Way> way() {
        return seen().way();
    }

    public Optional<BlockPos> head() {
        return head;
    }

    public boolean headRaised() {
        return headRaised;
    }

    public void raiseHead(BlockPos at, Home hut) {
        head = Optional.of(at);
        headRaised = true;
        home = Optional.of(hut);
        setDirty();
    }

    public Optional<Home> home() {
        return home;
    }

    public long crossUntil() {
        return crossUntil;
    }

    public void cross(long until) {
        crossUntil = until;
        setDirty();
    }

    public boolean horseBack() {
        return horseBack;
    }

    public void bringHorse() {
        horseBack = true;
        setDirty();
    }

    public boolean shardLies() {
        return shardLies;
    }

    void shardLies(boolean lies) {
        if (shardLies != lies) {
            shardLies = lies;
            setDirty();
        }
    }

    Optional<BlockPos> shine() {
        return shine;
    }

    void shine(Optional<BlockPos> at) {
        if (!shine.equals(at)) {
            shine = at;
            setDirty();
        }
    }

    public Told told() {
        return told;
    }

    public void tell(Told what, long dayTime) {
        told = what;
        toldAt = dayTime;
        setDirty();
    }

    public long toldAt() {
        return toldAt;
    }

    int risen() {
        return risen;
    }

    boolean rising() {
        return risen != NOT_YET;
    }

    void rise(int to) {
        risen = to;
        setDirty();
    }

    @SubscribeEvent
    static void loaded(LevelEvent.Load event) {
        if (event.getLevel() instanceof Level level && level.getServer() != null && level.dimension() == Level.OVERWORLD) {
            of(level.getServer()).site.ifPresent(Town::build);
        }
    }

    @SubscribeEvent
    static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, of(player.server).seen());
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        Town.forget();
    }
}
