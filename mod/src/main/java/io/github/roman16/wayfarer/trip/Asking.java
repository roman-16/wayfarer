package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.castle.Castle;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talk.Answer;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Compasses.Bearing;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Asking {
    private static final List<String> DIRECTIONS = List.of("south", "south_west", "west", "north_west", "north", "north_east", "east", "south_east");
    private static final String ASKED = "asked.";
    private static final String BEEN = "been.";
    private static final String LINE = "ask.wayfarer.";
    private static final String TOLD = "asking.told.";
    private static final double BLOCKS_A_MINUTE = 280;
    private static final int ARRIVES_BLOCKS = 64;
    private static final int CHECK_TICKS = 20;
    private static final int COLOUR = 0x9DD06A;
    private static final int KNOWS_BLOCKS = 2048;
    private static final int LEADS_BLOCKS = 7;
    private static final int POINTS_TICKS = 80;
    private static final int TELLS_BLOCKS = 10;
    private static final Map<Villager, Pointing> pointing = new HashMap<>();

    private Asking() {}

    private record Pointing(float yaw, int until) {}

    private record Place(String line, BlockPos at) {}

    private static String been(Trip.Kind kind) {
        return BEEN + kind.name().toLowerCase(Locale.ROOT);
    }

    private static double away(ServerPlayer player, BlockPos at) {
        return Math.hypot(at.getX() + 0.5 - player.getX(), at.getZ() + 0.5 - player.getZ());
    }

    static boolean leads(ServerPlayer player, Bearing bearing) {
        return bearing.beam().startsWith(ASKED) && away(player, BlockPos.of(Long.parseLong(bearing.beam().substring(ASKED.length())))) > ARRIVES_BLOCKS;
    }

    private static Optional<Place> near(ServerPlayer player) {
        Trip trip = Trip.of(player.server);
        return Arrays.stream(Trip.Kind.values()).filter(kind -> !trip.said(been(kind))).flatMap(kind -> trip.station(kind).map(station -> new Place("near." + kind.name().toLowerCase(Locale.ROOT), station.at())).stream())
                .filter(place -> away(player, place.at()) < KNOWS_BLOCKS).min(Comparator.comparingDouble(place -> away(player, place.at())));
    }

    private static Optional<Region> ahead(ServerPlayer player) {
        return Compasses.kept(player).flatMap(beam -> Regions.all(player.server).stream().filter(region -> region.id().equals(beam)).findFirst());
    }

    private static void way(Talk talk, ServerPlayer player, BlockPos to) {
        float yaw = Compasses.yaw(player.position(), Vec3.atCenterOf(to));
        double minutes = away(player, to) / BLOCKS_A_MINUTE;
        String far = minutes < 3.5 ? "few" : minutes < 7.5 ? "five" : minutes < 15 ? "ten" : minutes < 25 ? "twenty" : "half_hour";
        talk.say(Voice.VILLAGER, LINE + "way", Component.translatable(LINE + "way." + DIRECTIONS.get(Math.floorMod(Math.round(yaw / 45), DIRECTIONS.size()))), Component.translatable(LINE + "far." + far));
    }

    private static void asks(ServerPlayer player, Villager villager) {
        Talk talk = Talk.with(villager);
        if (villager.isBaby()) {
            Talks.start(talk.say(Voice.VILLAGER, LINE + "child"));
            return;
        }
        if (villager.getVillagerData().getProfession() == VillagerProfession.NITWIT) {
            Talks.start(talk.say(Voice.VILLAGER, LINE + "green_robe"));
            return;
        }
        List<Answer> answers = new ArrayList<>();
        Optional<BlockPos> town = Castle.of(player.server).beam().filter(at -> away(player, at) > ARRIVES_BLOCKS * 3);
        answers.add(new Answer(LINE + "ask.near", () -> near(player).ifPresentOrElse(place -> points(talk.say(Voice.VILLAGER, LINE + place.line()), player, villager, place.at()), () -> talk.say(Voice.VILLAGER, LINE + (town.isPresent() ? "nothing" : "nothing.here")))));
        ahead(player).ifPresent(region -> answers.add(new Answer(LINE + "ask.ahead", () -> talk.say(Voice.VILLAGER, LINE + "land." + region.id()))));
        town.ifPresent(at -> answers.add(new Answer(LINE + "ask.town", () -> points(talk.say(Voice.VILLAGER, LINE + "town"), player, villager, at))));
        answers.add(new Answer(LINE + "ask.nothing", () -> {}));
        Talks.start(talk.say(Voice.VILLAGER, LINE + "hello").ask(answers.toArray(Answer[]::new)));
    }

    private static void points(Talk talk, ServerPlayer player, Villager villager, BlockPos to) {
        talk.then(() -> {
            pointing.put(villager, new Pointing(Compasses.yaw(villager.position(), Vec3.atCenterOf(to)), player.server.getTickCount() + POINTS_TICKS));
            villager.playSound(SoundEvents.VILLAGER_YES);
        });
        way(talk, player, to);
        if (player.getInventory().contains(stack -> stack.is(Items.COMPASS))) {
            talk.ask(new Answer(LINE + "ask.needle", () -> {
                Compasses.point(player, ASKED + to.asLong(), COLOUR, to);
                player.displayClientMessage(Component.translatable(LINE + "needle"), true);
            }), new Answer(LINE + "ask.thanks", () -> {}));
        }
    }

    @SubscribeEvent
    static void touches(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Villager villager) || !event.getEntity().isSecondaryUseActive() || event.getLevel().dimension() != Level.OVERWORLD || villager.isSleeping() || villager.isTrading()) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        if (event.getHand() == InteractionHand.MAIN_HAND && event.getEntity() instanceof ServerPlayer player && !Talks.about(villager) && !Talks.hears(player)) {
            asks(player, villager);
        }
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        pointing.entrySet().removeIf(entry -> entry.getKey().isRemoved() || entry.getValue().until() < server.getTickCount());
        pointing.forEach((villager, to) -> leads((ServerLevel) villager.level(), villager, to));
        if (server.getTickCount() % CHECK_TICKS != 0) {
            return;
        }
        Trip trip = Trip.of(server);
        for (ServerPlayer player : server.overworld().getPlayers(player -> player.isAlive() && !player.isSpectator())) {
            for (Trip.Kind kind : Trip.Kind.values()) {
                trip.station(kind).filter(station -> away(player, station.at()) < ARRIVES_BLOCKS).ifPresent(station -> trip.say(been(kind)));
            }
            if (!trip.said(TOLD + player.getUUID()) && !Talks.hears(player) && !player.serverLevel().getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(TELLS_BLOCKS), villager -> !villager.isSleeping() && villager.hasLineOfSight(player)).isEmpty()) {
                trip.say(TOLD + player.getUUID());
                Talks.narrate(List.of(player), LINE + "told");
            }
        }
    }

    private static void leads(ServerLevel level, Villager villager, Pointing to) {
        villager.getNavigation().stop();
        villager.setYRot(to.yaw());
        villager.setYBodyRot(to.yaw());
        villager.setYHeadRot(to.yaw());
        villager.setXRot(0);
        int since = POINTS_TICKS - (to.until() - level.getServer().getTickCount());
        Vec3 spark = villager.position().add(Vec3.directionFromRotation(0, to.yaw()).scale(Mth.positiveModulo(since * 0.35, LEADS_BLOCKS) + 0.6)).add(0, 1.3, 0);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, spark.x, spark.y, spark.z, 1, 0.05, 0.05, 0.05, 0);
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        pointing.clear();
    }
}
