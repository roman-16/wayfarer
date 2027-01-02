package io.github.roman16.wayfarer.gift;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.castle.Castle;
import io.github.roman16.wayfarer.dragon.FlownDragon;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Campfires;
import io.github.roman16.wayfarer.trip.Dark;
import io.github.roman16.wayfarer.trip.Trip;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Flight {
    public static final String REFUSED = "flight.refused";
    private static final String DONE = "flight.done.";
    private static final String LINE = "flight.wayfarer.";
    private static final String SIGHT = "sight.wayfarer.";
    private static final String UP = "flight.up.";
    private static final int APART_SECONDS = 14;
    private static final int DARK_TICKS = 24;
    private static final int DAWN = 23200;
    private static final int DUSK = 13000;
    private static final int EARLIEST_SECONDS = 20;
    private static final int LATEST = 20000;
    private static final int MOST_ASKED = 5;
    private static final int SEES_BLOCKS = 360;
    private static final int STARTS_UP = 72;
    private static final int TICKS_A_SECOND = 20;

    private static final Map<UUID, Night> nights = new HashMap<>();

    private Flight() {}

    private enum Kind {
        DREAM,
        SIGHT
    }

    private static final class Night {
        private final Set<String> asked = new HashSet<>();
        private final long began;
        private final Kind kind;
        private final boolean runs;
        private int spoke;
        private int ticks;
        private boolean ends;

        Night(Kind kind, long began, boolean runs) {
            this.began = began;
            this.kind = kind;
            this.runs = runs;
        }

        int lasts() {
            return (kind == Kind.DREAM ? Balance.get().flight().seconds() : Balance.get().end().sightSeconds()) * TICKS_A_SECOND;
        }
    }

    public record Lights(List<BlockPos> places) implements CustomPacketPayload {
        public static final Type<Lights> TYPE = new Type<>(Wayfarer.id("flight_lights"));
        public static final StreamCodec<ByteBuf, Lights> STREAM_CODEC = BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list()).map(Lights::new, Lights::places);

        @Override
        public Type<Lights> type() {
            return TYPE;
        }
    }

    public record Roars() implements CustomPacketPayload {
        public static final Type<Roars> TYPE = new Type<>(Wayfarer.id("flight_roars"));
        public static final StreamCodec<ByteBuf, Roars> STREAM_CODEC = StreamCodec.unit(new Roars());

        @Override
        public Type<Roars> type() {
            return TYPE;
        }
    }

    public static boolean flies(Player player) {
        return player.getVehicle() instanceof FlownDragon;
    }

    public static boolean within(Player player) {
        return player.getVehicle() instanceof FlownDragon dragon && dragon.seat() != FlownDragon.Seat.BACK;
    }

    public static boolean waits(ServerPlayer player) {
        long time = Math.floorMod(player.server.overworld().getDayTime(), (long) Level.TICKS_PER_DAY);
        return Castle.of(player.server).gift() && Truth.of(player.server).known() && !Trip.of(player.server).said(DONE + player.getUUID()) && time >= DUSK && time < LATEST;
    }

    public static void offers(Talk talk, ServerLevel level, BlockPos fire, Runnable no) {
        talk.say(Voice.DRAGON, LINE + "offer").say(Voice.DRAGON, LINE + "offer.lie").ask(new Answer(LINE + "ask.yes", () -> talk.say(Voice.DRAGON, LINE + "sleep").then(() -> sleeps(level, fire))),
                new Answer(LINE + "ask.what", () -> talk.say(Voice.DRAGON, LINE + "what").ask(new Answer(LINE + "ask.yes", () -> talk.say(Voice.DRAGON, LINE + "sleep").then(() -> sleeps(level, fire))), new Answer(LINE + "ask.no", () -> no(talk, level, no)))), new Answer(LINE + "ask.no", () -> no(talk, level, no)));
    }

    private static void no(Talk talk, ServerLevel level, Runnable then) {
        Trip.of(level.getServer()).say(REFUSED);
        talk.say(Voice.DRAGON, LINE + "no");
        then.run();
    }

    private static void sleeps(ServerLevel level, BlockPos fire) {
        double reach = Balance.get().talk().fireBlocks();
        level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.position().closerThan(Vec3.atCenterOf(fire), reach) && waits(player)).forEach(Flight::begins);
    }

    public static void begins(ServerPlayer player) {
        begins(player, Kind.DREAM);
    }

    public static void sees(ServerPlayer player) {
        begins(player, Kind.SIGHT);
    }

    public static boolean sights() {
        return nights.values().stream().anyMatch(night -> night.kind == Kind.SIGHT);
    }

    private static void begins(ServerPlayer player, Kind kind) {
        PacketDistributor.sendToPlayer(player, new Dark(DARK_TICKS, false));
        nights.put(player.getUUID(), new Night(kind, player.serverLevel().getDayTime(), false));
    }

    private static void rises(ServerPlayer player, Kind kind) {
        ServerLevel level = player.serverLevel();
        player.stopRiding();
        player.ejectPassengers();
        FlownDragon dragon = new FlownDragon(Things.FLOWN_DRAGON.get(), level);
        dragon.seat(kind == Kind.SIGHT ? FlownDragon.Seat.CLEAR : FlownDragon.Seat.BLURRED);
        dragon.moveTo(player.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, player.getBlockX(), player.getBlockZ()) + STARTS_UP, player.getZ(), player.getYRot(), 0);
        level.addFreshEntity(dragon);
        Trip.of(player.server).say(UP + player.getUUID());
        player.startRiding(dragon, true);
        player.resetFallDistance();
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0, true, false, false));
        PacketDistributor.sendToPlayer(player, new Lights(kind == Kind.SIGHT ? List.of() : places(player.server).stream().map(Place::at).toList()));
        boolean everybody = player.server.getPlayerList().getPlayers().stream().allMatch(other -> other.isSpectator() || other.isSleeping() || nights.containsKey(other.getUUID()));
        nights.put(player.getUUID(), new Night(kind, level.getDayTime(), everybody));
    }

    private record Place(String key, BlockPos at) {}

    private static List<Place> places(MinecraftServer server) {
        List<Place> places = new ArrayList<>();
        for (Region region : Regions.all(server)) {
            if (region.beam().isEmpty() || !region.done()) {
                continue;
            }
            Castle castle = Castle.of(server);
            String how = region == castle ? castle.fate() == Castle.Fate.LEAVING || castle.fate() == Castle.Fate.BURNED ? "empty" : "stands" : region.shard() == Region.Shard.TAKEN ? "taken" : "left";
            places.add(new Place(region.id() + "." + how, region.beam().get()));
        }
        Trip.of(server).ford().ifPresent(ford -> places.add(new Place("ford", ford)));
        return places;
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        for (UUID id : List.copyOf(nights.keySet())) {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(id);
            Night night = nights.get(id);
            if (player == null || !player.isAlive()) {
                nights.remove(id);
                continue;
            }
            night.ticks++;
            if (!flies(player)) {
                if (night.ends || night.ticks > DARK_TICKS * 2) {
                    nights.remove(id);
                } else if (night.ticks == DARK_TICKS) {
                    rises(player, night.kind);
                }
                continue;
            }
            goes(player, night);
        }
    }

    private static void goes(ServerPlayer player, Night night) {
        ServerLevel level = player.serverLevel();
        int all = night.lasts();
        if (night.runs) {
            long day = night.began / Level.TICKS_PER_DAY * Level.TICKS_PER_DAY;
            long until = day + DAWN;
            level.setDayTime(Math.max(level.getDayTime(), night.began + (until - night.began) * night.ticks / all));
        }
        player.resetFallDistance();
        if (night.ticks >= all && !night.ends) {
            night.ends = true;
            night.ticks = all;
            PacketDistributor.sendToPlayer(player, new Dark(DARK_TICKS, false));
        }
        if (night.ends) {
            if (night.ticks >= all + DARK_TICKS) {
                wakes(player, night);
            }
            return;
        }
        if (night.ticks % TICKS_A_SECOND != 0 || Talks.hears(player)) {
            return;
        }
        int second = night.ticks / TICKS_A_SECOND;
        if (night.kind == Kind.SIGHT) {
            sights(player, night, second);
            return;
        }
        int left = Balance.get().flight().seconds() - second;
        if (once(night, "up")) {
            speaks(player, "up", "up.you");
        } else if (second > EARLIEST_SECONDS / 2 && once(night, "how")) {
            speaks(player, "how", "how.roar");
        } else if (left < EARLIEST_SECONDS && once(night, "light")) {
            speaks(player, "light");
        } else if (second > EARLIEST_SECONDS && player.getVehicle() instanceof FlownDragon dragon && dragon.above() < Balance.get().flight().blurs() && once(night, "close")) {
            speaks(player, "close");
        } else if (second > EARLIEST_SECONDS && second - night.spoke > APART_SECONDS && left > EARLIEST_SECONDS + APART_SECONDS && night.asked.stream().filter(key -> key.startsWith("place.")).count() < MOST_ASKED) {
            places(player.server).stream().filter(place -> !night.asked.contains("place." + place.key()) && Math.hypot(place.at().getX() - player.getX(), place.at().getZ() - player.getZ()) < SEES_BLOCKS)
                    .min(Comparator.comparingDouble(place -> place.at().distToCenterSqr(player.position()))).ifPresent(place -> {
                        night.asked.add("place." + place.key());
                        night.spoke = second;
                        asks(player, "place." + place.key());
                    });
        }
    }

    private static void sights(ServerPlayer player, Night night, int second) {
        boolean left = Regions.all(player.server).stream().anyMatch(region -> region.shard() == Region.Shard.LEFT);
        List<String> lines = left ? List.of("first", "windows", "left", "you", "bye") : List.of("first", "windows", "all", "you", "bye");
        int apart = Balance.get().end().sightSeconds() / (lines.size() + 1);
        int line = second / apart - 1;
        if (line >= 0 && line < lines.size() && once(night, lines.get(line))) {
            Talks.start(talk(player).say(Voice.DRAGON, SIGHT + lines.get(line)));
        }
    }

    private static boolean once(Night night, String key) {
        return night.asked.add(key);
    }

    private static Talk talk(ServerPlayer player) {
        return Talk.only(player, new Heard(player.getUUID()), () -> false);
    }

    private record Heard(UUID player) {}

    private static void speaks(ServerPlayer player, String... lines) {
        Talk talk = talk(player);
        for (String line : lines) {
            talk.say(Voice.DRAGON, LINE + line);
        }
        Talks.start(talk);
    }

    private static void asks(ServerPlayer player, String key) {
        Talk talk = talk(player).say(Voice.DRAGON, LINE + key);
        Talks.start(talk.ask(new Answer(LINE + "ask." + key + ".one", () -> talk.say(Voice.DRAGON, LINE + key + ".one")), new Answer(LINE + "ask." + key + ".two", () -> talk.say(Voice.DRAGON, LINE + key + ".two"))));
    }

    private static void wakes(ServerPlayer player, Night night) {
        ServerLevel level = player.serverLevel();
        Trip trip = Trip.of(player.server);
        lands(player);
        nights.remove(player.getUUID());
        if (night.kind == Kind.SIGHT) {
            return;
        }
        trip.say(DONE + player.getUUID());
        Talk talk = talk(player).say(Voice.DRAGON, LINE + "woke");
        Talks.start(talk.ask(new Answer(LINE + "ask.much", () -> talk.say(Voice.DRAGON, LINE + "much")), new Answer(LINE + "ask.enough", () -> talk.say(Voice.DRAGON, LINE + "enough"))));
        level.playSound(null, player.blockPosition(), SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 1, 1);
    }

    private static void lands(ServerPlayer player) {
        ServerLevel level = player.server.overworld();
        Trip.of(player.server).unsay(UP + player.getUUID());
        Entity dragon = player.getVehicle();
        player.stopRiding();
        player.removeEffect(MobEffects.NIGHT_VISION);
        if (dragon instanceof FlownDragon flown && flown.seat() != FlownDragon.Seat.BACK) {
            dragon.discard();
        }
        Campfires.last(player).ifPresent(level::getChunkAt);
        Vec3 at = Campfires.last(player).flatMap(fire -> Campfires.beside(level, fire)).orElseGet(() -> Vec3.atBottomCenterOf(Rounds.ground(level, player.blockPosition())));
        player.teleportTo(level, at.x, at.y, at.z, player.getYRot(), 0);
        player.resetFallDistance();
        PacketDistributor.sendToPlayer(player, new Lights(List.of()));
    }

    public static void roars(Roars roars, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.getVehicle() instanceof FlownDragon dragon) {
            player.serverLevel().playSound(null, dragon.getX(), dragon.getY(), dragon.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 8, 0.8f);
        }
    }

    @SubscribeEvent
    static void stays(EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityBeingMounted() instanceof FlownDragon && event.getEntityMounting() instanceof ServerPlayer player && player.isShiftKeyDown() && nights.containsKey(player.getUUID()) && !nights.get(player.getUUID()).ends) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void unhurt(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && flies(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void digs(PlayerInteractEvent.LeftClickBlock event) {
        event.setCanceled(event.isCanceled() || flies(event.getEntity()));
    }

    @SubscribeEvent
    static void uses(PlayerInteractEvent.RightClickItem event) {
        event.setCanceled(event.isCanceled() || flies(event.getEntity()));
    }

    @SubscribeEvent
    static void places(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(event.isCanceled() || flies(event.getEntity()));
    }

    @SubscribeEvent
    static void greets(PlayerInteractEvent.EntityInteract event) {
        event.setCanceled(event.isCanceled() || flies(event.getEntity()));
    }

    @SubscribeEvent
    static void strikes(AttackEntityEvent event) {
        if (flies(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && flies(player)) {
            lands(player);
        }
        nights.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Trip.of(player.server).said(UP + player.getUUID())) {
            lands(player);
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        nights.clear();
    }
}
