package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.castle.Castle;
import io.github.roman16.wayfarer.coast.Coast;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.mountain.Mountains;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.region.Region.Shard;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.snow.Snow;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.village.Village;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Recaps extends SavedData {
    public static final String NAME = "wayfarer_recaps";
    private static final Factory<Recaps> FACTORY = new Factory<>(Recaps::new, Recaps::load);
    private static final String LINE = "recap.wayfarer.";
    private static final int CALM_BLOCKS = 24;
    private static final int CHECK_TICKS = 20;
    private static final int JOINED_TICKS = 60;
    private static final long WEEK = TimeUnit.DAYS.toMillis(7);
    private static final Map<UUID, Arrival> joined = new HashMap<>();

    private final Map<UUID, Seen> seen = new HashMap<>();

    private record Arrival(List<String> facts, int tick) {}

    private record Seen(Set<String> facts, long at) {}

    public record Missed(List<Component> pages) implements CustomPacketPayload {
        public static final Type<Missed> TYPE = new Type<>(Wayfarer.id("missed"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Missed> STREAM_CODEC = ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list()).map(Missed::new, Missed::pages);

        @Override
        public Type<Missed> type() {
            return TYPE;
        }
    }

    public static Recaps of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static Recaps load(CompoundTag tag, HolderLookup.Provider registries) {
        Recaps recaps = new Recaps();
        for (String id : tag.getAllKeys()) {
            CompoundTag player = tag.getCompound(id);
            Set<String> facts = new HashSet<>();
            player.getList("facts", Tag.TAG_STRING).forEach(fact -> facts.add(fact.getAsString()));
            recaps.seen.put(UUID.fromString(id), new Seen(facts, player.getLong("at")));
        }
        return recaps;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        seen.forEach((id, last) -> {
            CompoundTag player = new CompoundTag();
            ListTag facts = new ListTag();
            last.facts().stream().sorted().forEach(fact -> facts.add(StringTag.valueOf(fact)));
            player.put("facts", facts);
            player.putLong("at", last.at());
            tag.put(id.toString(), player);
        });
        return tag;
    }

    static List<String> facts(MinecraftServer server) {
        List<String> facts = new ArrayList<>();
        Castle castle = Castle.of(server);
        Coast coast = Coast.of(server);
        Snow snow = Snow.of(server);
        Village village = Village.of(server);
        for (Region region : Regions.all(server)) {
            if (region.done() && region != castle) {
                boolean moved = region == coast && coast.everyoneMoved() && region.shard() == Shard.TAKEN;
                boolean green = region == snow && snow.green();
                facts.add(region.id() + (moved ? ".moved" : green ? ".green" : region.shard() == Shard.TAKEN ? ".taken" : ".left"));
            }
        }
        tells(facts, Mountains.of(server).guest().isPresent(), "mountains.guest");
        tells(facts, village.content(), "village");
        tells(facts, village.burned(), "village.burned");
        tells(facts, Truth.of(server).known(), "truth");
        tells(facts, Truth.of(server).called(), "named");
        tells(facts, castle.shard() == Shard.LEFT, "castle.left");
        tells(facts, castle.shard() == Shard.TAKEN && castle.fate() != Castle.Fate.ASKED, "castle." + castle.fate().name().toLowerCase(Locale.ROOT));
        return facts;
    }

    private static void tells(List<String> facts, boolean so, String fact) {
        if (so) {
            facts.add(fact);
        }
    }

    private void sees(ServerPlayer player, long at) {
        seen.put(player.getUUID(), new Seen(Set.copyOf(facts(player.server)), at));
        setDirty();
    }

    private static List<Component> pages(MinecraftServer server, String title, List<String> facts) {
        Component dragon = Truth.of(server).name();
        long burning = Regions.all(server).stream().filter(region -> region.lit(server.overworld().getDayTime())).count();
        Stream<Component> told = facts.stream().map(fact -> Component.translatable(LINE + fact, dragon));
        Component lights = burning == 0 ? Component.translatable(LINE + (Ending.of(server).over() ? "over" : "lights.none")) : Component.translatable(LINE + (burning == 1 ? "lights.one" : "lights"), burning);
        return Stream.concat(Stream.of(Component.translatable(LINE + title)), Stream.concat(told, Stream.of(lights))).toList();
    }

    void tells(ServerPlayer player, List<String> facts, long now) {
        Seen last = seen.get(player.getUUID());
        List<String> missed = facts.stream().filter(fact -> last == null || !last.facts().contains(fact)).toList();
        boolean longAgo = last != null && now - last.at() > WEEK;
        if (!facts.isEmpty() && (!missed.isEmpty() || longAgo)) {
            PacketDistributor.sendToPlayer(player, new Missed(pages(player.server, last == null ? "so_far" : missed.isEmpty() ? "week" : "gone", missed.isEmpty() ? facts : missed)));
        }
        sees(player, now);
    }

    private static boolean calm(ServerPlayer player) {
        return player.isAlive() && !Talks.hears(player) && player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(CALM_BLOCKS), mob -> mob instanceof Enemy).isEmpty();
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS != 0 || joined.isEmpty()) {
            return;
        }
        for (UUID id : List.copyOf(joined.keySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) {
                joined.remove(id);
            } else if (server.getTickCount() - joined.get(id).tick() > JOINED_TICKS && calm(player)) {
                List<String> facts = joined.remove(id).facts();
                if (Ending.of(server).unread(id)) {
                    of(server).sees(player, System.currentTimeMillis());
                } else {
                    of(server).tells(player, facts, System.currentTimeMillis());
                }
            }
        }
    }

    @SubscribeEvent
    static void joins(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            joined.put(player.getUUID(), new Arrival(facts(player.server), player.server.getTickCount()));
        }
    }

    private static void goes(ServerPlayer player) {
        if (joined.remove(player.getUUID()) == null) {
            of(player.server).sees(player, System.currentTimeMillis());
        }
    }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            goes(player);
        }
    }

    @SubscribeEvent
    static void stopping(ServerStoppingEvent event) {
        event.getServer().getPlayerList().getPlayers().forEach(Recaps::goes);
    }

    static void forget() {
        joined.clear();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        forget();
    }
}
