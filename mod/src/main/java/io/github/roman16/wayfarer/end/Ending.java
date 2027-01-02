package io.github.roman16.wayfarer.end;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

public final class Ending extends SavedData {
    public static final String NAME = "wayfarer_ending";
    private static final Factory<Ending> FACTORY = new Factory<>(Ending::new, Ending::load);

    private final Set<UUID> faced = new HashSet<>();
    private final List<BlockPos> holes = new ArrayList<>();
    private final List<String> pages = new ArrayList<>();
    private final Set<UUID> read = new HashSet<>();
    private final Map<UUID, ListTag> things = new HashMap<>();
    private boolean asked;
    private Fate fate = Fate.OPEN;
    private Optional<BlockPos> grave = Optional.empty();
    private long holeOn;
    private boolean risen;
    private boolean shield;

    public Ending() {}

    public enum Fate {
        EYES,
        KILLED,
        OPEN,
        SEES,
        WALKED
    }

    public static Ending of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static Ending load(CompoundTag tag, HolderLookup.Provider registries) {
        Ending ending = new Ending();
        tag.getList("faced", Tag.TAG_INT_ARRAY).forEach(id -> ending.faced.add(NbtUtils.loadUUID(id)));
        tag.getList("read", Tag.TAG_INT_ARRAY).forEach(id -> ending.read.add(NbtUtils.loadUUID(id)));
        tag.getList("pages", Tag.TAG_STRING).forEach(page -> ending.pages.add(page.getAsString()));
        for (long hole : tag.getLongArray("holes")) {
            ending.holes.add(BlockPos.of(hole));
        }
        CompoundTag kept = tag.getCompound("things");
        kept.getAllKeys().forEach(id -> ending.things.put(UUID.fromString(id), kept.getList(id, Tag.TAG_COMPOUND)));
        ending.asked = tag.getBoolean("asked");
        ending.fate = Fate.valueOf(tag.getString("fate"));
        ending.grave = NbtUtils.readBlockPos(tag, "grave");
        ending.holeOn = tag.getLong("hole_on");
        ending.risen = tag.getBoolean("risen");
        ending.shield = tag.getBoolean("shield");
        return ending;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("faced", ids(faced));
        tag.put("read", ids(read));
        ListTag written = new ListTag();
        pages.forEach(page -> written.add(StringTag.valueOf(page)));
        tag.put("pages", written);
        tag.putLongArray("holes", holes.stream().map(BlockPos::asLong).toList());
        CompoundTag kept = new CompoundTag();
        things.forEach((id, list) -> kept.put(id.toString(), list));
        tag.put("things", kept);
        tag.putBoolean("asked", asked);
        tag.putString("fate", fate.name());
        grave.ifPresent(at -> tag.put("grave", NbtUtils.writeBlockPos(at)));
        tag.putLong("hole_on", holeOn);
        tag.putBoolean("risen", risen);
        tag.putBoolean("shield", shield);
        return tag;
    }

    private static ListTag ids(Set<UUID> all) {
        ListTag list = new ListTag();
        all.forEach(id -> list.add(NbtUtils.createUUID(id)));
        return list;
    }

    public Fate fate() {
        return fate;
    }

    public boolean over() {
        return fate == Fate.EYES || fate == Fate.KILLED || fate == Fate.SEES;
    }

    public boolean mute() {
        return fate == Fate.KILLED || fate == Fate.SEES;
    }

    public boolean risen() {
        return risen && !over();
    }

    void rise() {
        risen = true;
        setDirty();
    }

    void walk() {
        fate = Fate.WALKED;
        setDirty();
    }

    void decide(Fate how, List<String> told) {
        fate = how;
        pages.clear();
        pages.addAll(told);
        read.clear();
        setDirty();
    }

    boolean asked() {
        return asked;
    }

    void asks() {
        asked = true;
        setDirty();
    }

    List<String> pages() {
        return List.copyOf(pages);
    }

    boolean unread(UUID player) {
        return over() && !read.contains(player);
    }

    void reads(UUID player) {
        read.add(player);
        setDirty();
    }

    boolean faced(UUID player) {
        return faced.contains(player);
    }

    boolean faces(UUID player) {
        faced.add(player);
        boolean first = !shield;
        shield = true;
        setDirty();
        return first;
    }

    public List<BlockPos> holes() {
        return List.copyOf(holes);
    }

    long holeOn() {
        return holeOn;
    }

    void next(long day) {
        holeOn = day;
        setDirty();
    }

    void hole(BlockPos at) {
        holes.add(at.immutable());
        setDirty();
    }

    Optional<BlockPos> grave() {
        return grave;
    }

    void buries(BlockPos at, Map<UUID, ListTag> belongings) {
        grave = Optional.of(at.immutable());
        things.putAll(belongings);
        setDirty();
    }

    boolean keeps(UUID player) {
        return things.containsKey(player);
    }

    Optional<ListTag> takes(UUID player) {
        Optional<ListTag> found = Optional.ofNullable(things.remove(player));
        setDirty();
        return found;
    }
}
