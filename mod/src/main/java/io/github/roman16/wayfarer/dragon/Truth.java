package io.github.roman16.wayfarer.dragon;

import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

public final class Truth extends SavedData {
    public static final String NAME = "wayfarer_truth";
    private static final Factory<Truth> FACTORY = new Factory<>(Truth::new, Truth::load);

    private boolean known;
    private int regard;
    private Optional<Called> called = Optional.empty();

    public Truth() {}

    public enum Called {
        EMBER,
        EVENING,
        GRUMBLE,
        NOTHING;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static Truth of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static Truth load(CompoundTag tag, HolderLookup.Provider registries) {
        Truth truth = new Truth();
        truth.known = tag.getBoolean("known");
        truth.regard = tag.getInt("regard");
        truth.called = tag.contains("called") ? Optional.of(Called.valueOf(tag.getString("called"))) : Optional.empty();
        return truth;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("known", known);
        tag.putInt("regard", regard);
        called.ifPresent(name -> tag.putString("called", name.name()));
        return tag;
    }

    public boolean known() {
        return known;
    }

    public void know() {
        known = true;
        setDirty();
    }

    public boolean listens() {
        return regard >= 0;
    }

    public void feels(int more) {
        regard += more;
        setDirty();
    }

    public int regard() {
        return regard;
    }

    public boolean called() {
        return called.isPresent();
    }

    public void call(Called name) {
        called = Optional.of(name);
        setDirty();
    }

    public Component name() {
        return Component.translatable("voice.wayfarer.dragon" + called.filter(name -> name != Called.NOTHING).map(name -> "." + name.id()).orElse(""));
    }
}
