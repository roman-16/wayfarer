package io.github.roman16.wayfarer.trip;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

public final class Trip extends SavedData {
    static final String NAME = "wayfarer_trip";
    private static final Factory<Trip> FACTORY = new Factory<>(Trip::new, Trip::load);

    public enum Kind {
        TOWER,
        BRIDGE,
        GRAVE
    }

    enum Hunt {
        WAITING,
        COMING,
        ASKING,
        BETRAYED,
        FIGHTING,
        LEAVING,
        SAVED,
        OVER
    }

    record Station(BlockPos at, Direction facing, boolean raised) {}

    private final Map<UUID, BlockPos> fires = new HashMap<>();
    private final Set<UUID> met = new HashSet<>();
    private final Set<UUID> riders = new HashSet<>();
    private final Map<Kind, Station> stations = new EnumMap<>(Kind.class);
    private boolean beamTold;
    private BlockPos begin = BlockPos.ZERO;
    private boolean begun;
    private boolean dragonFlown;
    private Hunt hunt = Hunt.WAITING;
    private BlockPos mine = BlockPos.ZERO;
    private boolean man;
    private boolean mineRaised;
    private boolean shardTaken;
    private BlockPos stranger = BlockPos.ZERO;

    Trip() {}

    public static Trip of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static Trip load(CompoundTag tag, HolderLookup.Provider registries) {
        Trip trip = new Trip();
        trip.beamTold = tag.getBoolean("beam_told");
        trip.begun = tag.getBoolean("begun");
        trip.dragonFlown = tag.getBoolean("dragon_flown");
        trip.hunt = tag.contains("hunt") ? Hunt.valueOf(tag.getString("hunt")) : Hunt.WAITING;
        trip.man = tag.getBoolean("man");
        trip.mineRaised = tag.getBoolean("mine_raised");
        trip.shardTaken = tag.getBoolean("shard_taken");
        trip.begin = NbtUtils.readBlockPos(tag, "begin").orElse(BlockPos.ZERO);
        trip.mine = NbtUtils.readBlockPos(tag, "mine").orElse(BlockPos.ZERO);
        trip.stranger = NbtUtils.readBlockPos(tag, "stranger").orElse(BlockPos.ZERO);
        for (Tag entry : tag.getList("fires", Tag.TAG_COMPOUND)) {
            CompoundTag fire = (CompoundTag) entry;
            NbtUtils.readBlockPos(fire, "at").ifPresent(at -> trip.fires.put(fire.getUUID("player"), at));
        }
        for (Tag entry : tag.getList("met", Tag.TAG_INT_ARRAY)) {
            trip.met.add(NbtUtils.loadUUID(entry));
        }
        for (Tag entry : tag.getList("riders", Tag.TAG_INT_ARRAY)) {
            trip.riders.add(NbtUtils.loadUUID(entry));
        }
        CompoundTag stations = tag.getCompound("stations");
        for (String kind : stations.getAllKeys()) {
            CompoundTag station = stations.getCompound(kind);
            NbtUtils.readBlockPos(station, "at").ifPresent(at -> trip.stations.put(Kind.valueOf(kind),
                    new Station(at, Direction.from2DDataValue(station.getInt("facing")), station.getBoolean("raised"))));
        }
        return trip;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("beam_told", beamTold);
        tag.putBoolean("begun", begun);
        tag.putBoolean("dragon_flown", dragonFlown);
        tag.putString("hunt", hunt.name());
        tag.putBoolean("man", man);
        tag.putBoolean("mine_raised", mineRaised);
        tag.putBoolean("shard_taken", shardTaken);
        tag.put("begin", NbtUtils.writeBlockPos(begin));
        tag.put("mine", NbtUtils.writeBlockPos(mine));
        tag.put("stranger", NbtUtils.writeBlockPos(stranger));
        ListTag savedFires = new ListTag();
        fires.forEach((player, at) -> {
            CompoundTag fire = new CompoundTag();
            fire.putUUID("player", player);
            fire.put("at", NbtUtils.writeBlockPos(at));
            savedFires.add(fire);
        });
        tag.put("fires", savedFires);
        tag.put("met", ids(met));
        tag.put("riders", ids(riders));
        CompoundTag savedStations = new CompoundTag();
        stations.forEach((kind, station) -> {
            CompoundTag saved = new CompoundTag();
            saved.put("at", NbtUtils.writeBlockPos(station.at()));
            saved.putInt("facing", station.facing().get2DDataValue());
            saved.putBoolean("raised", station.raised());
            savedStations.put(kind.name(), saved);
        });
        tag.put("stations", savedStations);
        return tag;
    }

    private static ListTag ids(Set<UUID> ids) {
        ListTag saved = new ListTag();
        ids.forEach(id -> saved.add(NbtUtils.createUUID(id)));
        return saved;
    }

    boolean beamTold() {
        return beamTold;
    }

    void tellBeam() {
        beamTold = true;
        setDirty();
    }

    void begin(BlockPos at, BlockPos mine, BlockPos stranger) {
        this.begin = at;
        this.begun = true;
        this.mine = mine;
        this.stranger = stranger;
        setDirty();
    }

    BlockPos begin() {
        return begin;
    }

    public boolean begun() {
        return begun;
    }

    boolean dragonFlown() {
        return dragonFlown;
    }

    void dragonFlies() {
        if (!dragonFlown) {
            dragonFlown = true;
            setDirty();
        }
    }

    Optional<BlockPos> fire(UUID player) {
        return Optional.ofNullable(fires.get(player));
    }

    void fire(UUID player, BlockPos at) {
        fires.put(player, at.immutable());
        setDirty();
    }

    Hunt hunt() {
        return hunt;
    }

    void hunt(Hunt next) {
        hunt = next;
        setDirty();
    }

    boolean nobodyYet() {
        return met.isEmpty();
    }

    boolean meet(UUID player) {
        boolean first = met.add(player);
        if (first) {
            setDirty();
        }
        return first;
    }

    boolean man() {
        return man;
    }

    void man(boolean there) {
        man = there;
        setDirty();
    }

    Set<UUID> riders() {
        return Set.copyOf(riders);
    }

    void riderComes(UUID rider) {
        riders.add(rider);
        setDirty();
    }

    void riderGone(UUID rider) {
        if (riders.remove(rider)) {
            setDirty();
        }
    }

    BlockPos mine() {
        return mine;
    }

    void moveMine(BlockPos to) {
        mine = to;
        setDirty();
    }

    boolean mineRaised() {
        return mineRaised;
    }

    void raiseMine(BlockPos at) {
        mine = at;
        mineRaised = true;
        setDirty();
    }

    public boolean shardTaken() {
        return shardTaken;
    }

    void takeShard() {
        shardTaken = true;
        setDirty();
    }

    Optional<Station> station(Kind kind) {
        return Optional.ofNullable(stations.get(kind));
    }

    void drop(Kind kind) {
        stations.remove(kind);
        setDirty();
    }

    void station(Kind kind, Station station) {
        stations.put(kind, station);
        setDirty();
    }

    BlockPos stranger() {
        return stranger;
    }
}
