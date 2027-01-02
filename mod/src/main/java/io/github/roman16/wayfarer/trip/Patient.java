package io.github.roman16.wayfarer.trip;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

public final class Patient extends SavedData {
    public static final String NAME = "wayfarer_patient";
    private static final Factory<Patient> FACTORY = new Factory<>(Patient::new, Patient::load);

    private BlockPos at = BlockPos.ZERO;
    private int drops;
    private double hot;
    private boolean learned;
    private long since;
    private Stage stage = Stage.HOME;

    public Patient() {}

    public enum Stage {
        HOME,
        CARRIED,
        LIES,
        HEALED,
        REFUSED
    }

    public static Patient of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static Patient load(CompoundTag tag, HolderLookup.Provider registries) {
        Patient patient = new Patient();
        patient.at = NbtUtils.readBlockPos(tag, "at").orElse(BlockPos.ZERO);
        patient.drops = tag.getInt("drops");
        patient.hot = tag.getDouble("hot");
        patient.learned = tag.getBoolean("learned");
        patient.since = tag.getLong("since");
        patient.stage = Stage.valueOf(tag.getString("stage"));
        return patient;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("at", NbtUtils.writeBlockPos(at));
        tag.putInt("drops", drops);
        tag.putDouble("hot", hot);
        tag.putBoolean("learned", learned);
        tag.putLong("since", since);
        tag.putString("stage", stage.name());
        return tag;
    }

    public Stage stage() {
        return stage;
    }

    void become(Stage next, long dayTime) {
        stage = next;
        since = dayTime / Level.TICKS_PER_DAY;
        setDirty();
    }

    long days(long dayTime) {
        return dayTime / Level.TICKS_PER_DAY - since;
    }

    BlockPos at() {
        return at;
    }

    void at(BlockPos now) {
        at = now.immutable();
        setDirty();
    }

    double hot() {
        return hot;
    }

    void warm(double more) {
        hot = Mth.clamp(hot + more, 0, 1);
        setDirty();
    }

    int drops() {
        return drops;
    }

    void drop() {
        drops++;
        setDirty();
    }

    public boolean learned() {
        return learned;
    }

    void learn() {
        learned = true;
        setDirty();
    }
}
