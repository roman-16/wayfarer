package io.github.roman16.wayfarer.trip;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

public final class Trip extends SavedData {
    static final String NAME = "wayfarer_trip";
    private static final Factory<Trip> FACTORY = new Factory<>(Trip::new, Trip::load);

    enum Evening {
        TALKING,
        DYING,
        DEAD,
        BURIED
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

    public enum Kind {
        TOWER,
        BRIDGE,
        GRAVE,
        STAGE,
        RAVEN,
        KING,
        MEADOW,
        ARCHER,
        CELLAR,
        DRAWING,
        EMBERS,
        AGREEMENT,
        FRIEND,
        GIANT,
        SMITHY,
        VILLAGE,
        COUNT,
        SISTERS,
        NEST,
        FEVER,
        CIRCLE,
        HEALER;

        private static final List<Kind> FIRST = List.of(TOWER, BRIDGE, GRAVE);
        private static final List<Kind> SECOND = List.of(STAGE, RAVEN);
        private static final List<Kind> THIRD = List.of(KING, MEADOW);
        private static final List<Kind> FOURTH = List.of(CELLAR, DRAWING, ARCHER);
        private static final List<Kind> FIFTH = List.of(AGREEMENT, GIANT, FRIEND);
        private static final List<Kind> SIXTH = List.of(SMITHY, VILLAGE);
        private static final List<Kind> SEVENTH = List.of(COUNT, SISTERS, NEST);
        private static final List<Kind> EIGHTH = List.of(FEVER, CIRCLE);
        private static final List<List<Kind>> WALKS = List.of(FIRST, SECOND, THIRD, FOURTH, FIFTH, SIXTH, SEVENTH, EIGHTH);

        static List<Kind> onWalk(int walk, boolean read) {
            return Stream.concat(read ? Stream.of(EMBERS) : Stream.empty(), WALKS.stream().limit(walk + 1L).flatMap(List::stream)).toList();
        }
    }

    record Station(BlockPos at, Direction facing, boolean raised) {}

    private final Map<UUID, BlockPos> fires = new HashMap<>();
    private final Set<UUID> met = new HashSet<>();
    private final Set<UUID> riders = new HashSet<>();
    private final Set<String> said = new HashSet<>();
    private final Map<Kind, Station> stations = new EnumMap<>(Kind.class);
    private boolean beamTold;
    private BlockPos begin = BlockPos.ZERO;
    private boolean begun;
    private boolean dragonFlown;
    private Evening evening = Evening.TALKING;
    private Hunt hunt = Hunt.WAITING;
    private boolean man;
    private long passesAgain;
    private BlockPos quietFire = BlockPos.ZERO;
    private long quietUntil;
    private BlockPos setOut = BlockPos.ZERO;
    private long spokeAt;

    Trip() {}

    public static Trip of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static Trip load(CompoundTag tag, HolderLookup.Provider registries) {
        Trip trip = new Trip();
        trip.beamTold = tag.getBoolean("beam_told");
        trip.begin = NbtUtils.readBlockPos(tag, "begin").orElse(BlockPos.ZERO);
        trip.begun = tag.getBoolean("begun");
        trip.dragonFlown = tag.getBoolean("dragon_flown");
        trip.evening = Evening.valueOf(tag.getString("evening"));
        trip.hunt = Hunt.valueOf(tag.getString("hunt"));
        trip.man = tag.getBoolean("man");
        trip.passesAgain = tag.getLong("passes_again");
        trip.quietFire = NbtUtils.readBlockPos(tag, "quiet_fire").orElse(BlockPos.ZERO);
        trip.quietUntil = tag.getLong("quiet_until");
        trip.setOut = NbtUtils.readBlockPos(tag, "set_out").orElse(trip.begin);
        trip.spokeAt = tag.getLong("spoke_at");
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
        for (Tag entry : tag.getList("said", Tag.TAG_STRING)) {
            trip.said.add(entry.getAsString());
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
        tag.put("begin", NbtUtils.writeBlockPos(begin));
        tag.putBoolean("begun", begun);
        tag.putBoolean("dragon_flown", dragonFlown);
        tag.putString("evening", evening.name());
        tag.putString("hunt", hunt.name());
        tag.putBoolean("man", man);
        tag.putLong("passes_again", passesAgain);
        tag.put("quiet_fire", NbtUtils.writeBlockPos(quietFire));
        tag.putLong("quiet_until", quietUntil);
        tag.put("set_out", NbtUtils.writeBlockPos(setOut));
        tag.putLong("spoke_at", spokeAt);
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
        ListTag savedSaid = new ListTag();
        said.stream().sorted().forEach(line -> savedSaid.add(StringTag.valueOf(line)));
        tag.put("said", savedSaid);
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

    void begin(BlockPos at) {
        begin = at;
        begun = true;
        setOut = at;
        setDirty();
    }

    public BlockPos begin() {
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

    Evening evening() {
        return evening;
    }

    void evening(Evening next) {
        evening = next;
        setDirty();
    }

    Optional<BlockPos> fire(UUID player) {
        return Optional.ofNullable(fires.get(player));
    }

    void fire(UUID player, BlockPos at) {
        fires.put(player, at.immutable());
        setDirty();
    }

    public List<BlockPos> homes(ServerLevel level) {
        return Stream.concat(fires.values().stream(), level.getServer().getPlayerList().getPlayers().stream().filter(player -> player.getRespawnDimension() == Level.OVERWORLD).flatMap(player -> Optional.ofNullable(player.getRespawnPosition()).stream())).toList();
    }

    public void moveFires(Predicate<BlockPos> which, BlockPos to) {
        fires.replaceAll((player, at) -> which.test(at) ? to.immutable() : at);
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

    long passesAgain() {
        return passesAgain;
    }

    void passed(long again) {
        passesAgain = again;
        setDirty();
    }

    public boolean quiet(BlockPos fire, long gameTime) {
        return quietFire.equals(fire) && gameTime < quietUntil;
    }

    public void quiet(BlockPos fire, long gameTime, long until) {
        quietFire = fire.immutable();
        quietUntil = gameTime + until;
        setDirty();
    }

    BlockPos setOut() {
        return setOut;
    }

    void setOut(BlockPos from) {
        setOut = from;
        setDirty();
    }

    long spokeAt() {
        return spokeAt;
    }

    void speaks(long gameTime) {
        spokeAt = gameTime;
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

    public boolean said(String line) {
        return said.contains(line);
    }

    public void say(String line) {
        if (said.add(line)) {
            setDirty();
        }
    }

    public void unsay(String line) {
        if (said.remove(line)) {
            setDirty();
        }
    }

    public List<BlockPos> places() {
        return stations.values().stream().map(Station::at).toList();
    }

    Optional<Station> station(Kind kind) {
        return Optional.ofNullable(stations.get(kind));
    }

    public Optional<BlockPos> ford() {
        return station(Kind.KING).filter(Station::raised).map(Station::at);
    }

    void drop(Kind kind) {
        stations.remove(kind);
        setDirty();
    }

    void station(Kind kind, Station station) {
        stations.put(kind, station);
        setDirty();
    }
}
