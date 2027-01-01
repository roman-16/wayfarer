package io.github.roman16.wayfarer.burned;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.region.LateRegion;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

public final class BurnedTown extends LateRegion {
    public static final String ID = "burned_town";
    public static final String NAME = "wayfarer_burned_town";
    static final int SOFTEST = 3;
    private static final Factory<BurnedTown> FACTORY = new Factory<>(BurnedTown::new, BurnedTown::load);
    private static final int RISES_AFTER = 5;
    private static final int UNRUNG = -1;

    private final Map<UUID, Long> bells = new HashMap<>();
    private int broken;
    private boolean fallen;
    private Houses houses = Houses.UNASKED;
    private long housesOn;
    private boolean limit;
    private Optional<Frame> place = Optional.empty();
    private boolean sign;
    private int soft;
    private Stands stands = Stands.NOTHING;

    public BurnedTown() {}

    public enum Houses {
        UNASKED,
        TWENTY,
        THREE,
        NONE
    }

    public enum Stands {
        NOTHING,
        CAMP,
        TOWN
    }

    public static BurnedTown of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static BurnedTown load(CompoundTag tag, HolderLookup.Provider registries) {
        BurnedTown town = new BurnedTown();
        town.restore(tag);
        for (Tag entry : tag.getList("bells", Tag.TAG_COMPOUND)) {
            CompoundTag bell = (CompoundTag) entry;
            town.bells.put(bell.getUUID("player"), bell.getLong("rung"));
        }
        town.broken = tag.getInt("broken");
        town.fallen = tag.getBoolean("fallen");
        town.houses = Houses.valueOf(tag.getString("houses"));
        town.housesOn = tag.getLong("houses_on");
        town.limit = tag.getBoolean("limit");
        town.place = NbtUtils.readBlockPos(tag, "middle").map(middle -> new Frame(middle, Direction.from2DDataValue(tag.getInt("front"))));
        town.sign = tag.getBoolean("sign");
        town.soft = tag.getInt("soft");
        town.stands = Stands.valueOf(tag.getString("stands"));
        return town;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        keep(tag);
        ListTag saved = new ListTag();
        bells.forEach((player, rung) -> {
            CompoundTag bell = new CompoundTag();
            bell.putUUID("player", player);
            bell.putLong("rung", rung);
            saved.add(bell);
        });
        tag.put("bells", saved);
        tag.putInt("broken", broken);
        tag.putBoolean("fallen", fallen);
        tag.putString("houses", houses.name());
        tag.putLong("houses_on", housesOn);
        tag.putBoolean("limit", limit);
        place.ifPresent(frame -> {
            tag.put("middle", NbtUtils.writeBlockPos(frame.origin()));
            tag.putInt("front", frame.front().get2DDataValue());
        });
        tag.putBoolean("sign", sign);
        tag.putInt("soft", soft);
        tag.putString("stands", stands.name());
        return tag;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public int colour() {
        return Balance.get().beam().burnedTownColour();
    }

    @Override
    public Optional<BlockPos> beam() {
        return place.map(Belfry::shard);
    }

    @Override
    protected int risesAfter() {
        return RISES_AFTER;
    }

    @Override
    public void show(MinecraftServer server) {}

    public Optional<Frame> place() {
        return place;
    }

    void settle(Frame frame) {
        place = Optional.of(frame);
        setDirty();
    }

    Stands stands() {
        return stands;
    }

    void stand(Stands now) {
        stands = now;
        setDirty();
    }

    Optional<Frame> standing(Stands least) {
        return place.filter(frame -> stands.ordinal() >= least.ordinal());
    }

    public Optional<Frame> built() {
        return standing(Stands.CAMP);
    }

    boolean hangs() {
        return stands == Stands.TOWN && !fallen;
    }

    int soft() {
        return soft;
    }

    void soften() {
        soft++;
        setDirty();
    }

    boolean broken(int arch) {
        return (broken & 1 << arch) != 0;
    }

    void breaks(int arch) {
        broken |= 1 << arch;
        setDirty();
    }

    boolean fallen() {
        return fallen;
    }

    void falls() {
        fallen = true;
        setDirty();
    }

    public Houses houses() {
        return houses;
    }

    public void tell(Houses what, long dayTime) {
        houses = what;
        housesOn = dayTime / Level.TICKS_PER_DAY;
        setDirty();
    }

    public boolean doubts(long dayTime) {
        return (houses == Houses.THREE || houses == Houses.NONE) && dayTime / Level.TICKS_PER_DAY >= housesOn + Balance.get().bell().doubtsDays();
    }

    public boolean limit() {
        return limit;
    }

    public void limits() {
        limit = true;
        setDirty();
    }

    boolean sign() {
        return sign;
    }

    void signs() {
        sign = true;
        setDirty();
    }

    public boolean given(UUID player) {
        return bells.containsKey(player);
    }

    public void gives(UUID player) {
        bells.putIfAbsent(player, (long) UNRUNG);
        setDirty();
    }

    public boolean rung(UUID player, long dayTime) {
        return bells.getOrDefault(player, (long) UNRUNG) >= dayTime / Level.TICKS_PER_DAY;
    }

    public void ring(UUID player, long dayTime) {
        bells.put(player, dayTime / Level.TICKS_PER_DAY);
        setDirty();
    }
}
