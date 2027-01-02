package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.region.LateRegion;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

public final class Castle extends LateRegion {
    public static final String ID = "castle";
    public static final String NAME = "wayfarer_castle";
    private static final Factory<Castle> FACTORY = new Factory<>(Castle::new, Castle::load);
    private static final int RISES_AFTER = 7;
    private static final long NEVER = -1;
    private static final int WAKES = 23000;

    private long caughtOn = NEVER;
    private boolean charred;
    private BlockPos crown;
    private Fate fate = Fate.ASKED;
    private long fateOn = NEVER;
    private Optional<Frame> place = Optional.empty();
    private Stands stands = Stands.NOTHING;
    private long supperOn = NEVER;
    private long swappedOn = NEVER;

    public Castle() {}

    public enum Fate {
        ASKED,
        SPARED,
        LEAVING,
        BURNED
    }

    public enum Stands {
        NOTHING,
        HILL,
        TOWN
    }

    public static Castle of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static Castle load(CompoundTag tag, HolderLookup.Provider registries) {
        Castle castle = new Castle();
        castle.restore(tag);
        castle.caughtOn = tag.getLong("caught_on");
        castle.charred = tag.getBoolean("charred");
        castle.fate = Fate.valueOf(tag.getString("fate"));
        castle.fateOn = tag.getLong("fate_on");
        castle.place = NbtUtils.readBlockPos(tag, "middle").map(middle -> new Frame(middle, Direction.from2DDataValue(tag.getInt("front"))));
        castle.stands = Stands.valueOf(tag.getString("stands"));
        castle.supperOn = tag.getLong("supper_on");
        castle.swappedOn = tag.getLong("swapped_on");
        return castle;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        keep(tag);
        tag.putLong("caught_on", caughtOn);
        tag.putBoolean("charred", charred);
        tag.putString("fate", fate.name());
        tag.putLong("fate_on", fateOn);
        place.ifPresent(frame -> {
            tag.put("middle", NbtUtils.writeBlockPos(frame.origin()));
            tag.putInt("front", frame.front().get2DDataValue());
        });
        tag.putString("stands", stands.name());
        tag.putLong("supper_on", supperOn);
        tag.putLong("swapped_on", swappedOn);
        return tag;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public int colour() {
        return Balance.get().beam().castleColour();
    }

    @Override
    public Optional<BlockPos> beam() {
        return place.map(frame -> crown == null ? Keep.seat(frame) : crown).map(at -> at.above(2));
    }

    @Override
    protected int risesAfter() {
        return RISES_AFTER;
    }

    @Override
    public void show(MinecraftServer server) {}

    void crown(BlockPos at) {
        crown = at;
    }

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

    public Optional<Frame> standing() {
        return place.filter(frame -> stands == Stands.TOWN);
    }

    public boolean indoors(BlockPos at) {
        return place.filter(frame -> Keep.inside(frame, at)).isPresent();
    }

    public Optional<Frame> lived() {
        return standing().filter(frame -> fate == Fate.ASKED || fate == Fate.SPARED);
    }

    public Fate fate() {
        return fate;
    }

    void fate(Fate next, long dayTime) {
        fate = next;
        fateOn = dayTime / Level.TICKS_PER_DAY;
        setDirty();
    }

    public void stays(long dayTime) {
        if (fate == Fate.LEAVING) {
            fate(Fate.SPARED, dayTime);
        }
    }

    long fateOn() {
        return fateOn;
    }

    boolean charred() {
        return charred;
    }

    void chars() {
        charred = true;
        setDirty();
    }

    private static boolean tonight(long day, long dayTime) {
        return day >= 0 && dayTime / Level.TICKS_PER_DAY == day && dayTime % Level.TICKS_PER_DAY < WAKES;
    }

    boolean supped(long dayTime) {
        return tonight(supperOn, dayTime);
    }

    boolean caught(long dayTime) {
        return tonight(caughtOn, dayTime);
    }

    boolean caughtEver() {
        return caughtOn >= 0;
    }

    void catches(long dayTime) {
        caughtOn = dayTime / Level.TICKS_PER_DAY;
        setDirty();
    }

    boolean morning(long dayTime) {
        return supperOn >= 0 && !tonight(supperOn, dayTime);
    }

    void sups(long dayTime) {
        supperOn = dayTime / Level.TICKS_PER_DAY;
        setDirty();
    }

    boolean unnoticed(long dayTime) {
        return tonight(swappedOn, dayTime);
    }

    boolean swapped() {
        return swappedOn >= 0;
    }

    void swaps(long dayTime) {
        swappedOn = dayTime / Level.TICKS_PER_DAY;
        setDirty();
    }
}
