package io.github.roman16.wayfarer.people;

import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.walk.Sister;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

public final class Acquaintances extends SavedData {
    public static final String NAME = "wayfarer_acquaintances";
    static final int LOOKS_TICKS = 100;
    private static final Factory<Acquaintances> FACTORY = new Factory<>(Acquaintances::new, Acquaintances::load);
    private static final int MOVED_BLOCKS = 24;

    private final Map<String, Optional<BlockPos>> met = new LinkedHashMap<>();

    public Acquaintances() {}

    public static Acquaintances of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static Acquaintances load(CompoundTag tag, HolderLookup.Provider registries) {
        Acquaintances all = new Acquaintances();
        for (Tag entry : tag.getList("met", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) entry;
            all.met.put(one.getString("who"), NbtUtils.readBlockPos(one, "at"));
        }
        return all;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag saved = new ListTag();
        met.forEach((who, at) -> {
            CompoundTag one = new CompoundTag();
            one.putString("who", who);
            at.ifPresent(place -> one.put("at", NbtUtils.writeBlockPos(place)));
            saved.add(one);
        });
        tag.put("met", saved);
        return tag;
    }

    private static Optional<String> id(Entity entity) {
        if (entity instanceof Person person && (person.who() == Who.NEW_BAKER || person.who() == Who.NEW_LORD)) {
            return Optional.of((person.who() == Who.NEW_BAKER ? Who.LORD : Who.BAKER).id());
        }
        if (entity instanceof Person person) {
            return person.who() == Who.WATCHER || person.who() == Who.WAYFARER || person.who().guest() ? Optional.empty() : Optional.of(person.who().id());
        }
        return entity instanceof Sister sister ? Optional.of(sister.role() == Sister.Role.SHIELD ? "elder_sister" : "younger_sister") : Optional.empty();
    }

    public static void speaks(MinecraftServer server, Talk talk) {
        if (talk.about() instanceof Entity entity && entity.level().dimension() == Level.OVERWORLD) {
            id(entity).ifPresent(who -> of(server).sees(who, Optional.of(entity.blockPosition())));
        }
    }

    static void moves(MinecraftServer server, Entity entity) {
        Acquaintances all = of(server);
        id(entity).filter(all.met::containsKey).ifPresent(who -> all.sees(who, Optional.of(entity.blockPosition())));
    }

    static void goes(MinecraftServer server, Entity entity) {
        Acquaintances all = of(server);
        id(entity).filter(all.met::containsKey).ifPresent(who -> all.sees(who, Optional.empty()));
    }

    private void sees(String who, Optional<BlockPos> at) {
        Optional<BlockPos> last = met.get(who);
        if (last == null || last.isPresent() != at.isPresent() || at.isPresent() && !at.get().closerThan(last.get(), MOVED_BLOCKS)) {
            met.put(who, at);
            setDirty();
        }
    }

    public Map<String, Optional<BlockPos>> met() {
        return Map.copyOf(met);
    }
}
