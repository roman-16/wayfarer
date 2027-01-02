package io.github.roman16.wayfarer.trip;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.castle.Vigil;
import io.github.roman16.wayfarer.coast.Coast;
import io.github.roman16.wayfarer.coast.Hollow;
import io.github.roman16.wayfarer.desert.Desert;
import io.github.roman16.wayfarer.end.Ending;
import io.github.roman16.wayfarer.end.LastEvening;
import io.github.roman16.wayfarer.end.Wild;
import io.github.roman16.wayfarer.gift.Motions;
import io.github.roman16.wayfarer.gift.Motions.Motion;
import io.github.roman16.wayfarer.jungle.Jungle;
import io.github.roman16.wayfarer.mountain.Gusts;
import io.github.roman16.wayfarer.mountain.Mountains;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.walk.BoarKing;
import io.github.roman16.wayfarer.walk.LostHorse;
import io.github.roman16.wayfarer.walk.MusicBoxItem;
import io.github.roman16.wayfarer.walk.OldWolf;
import io.github.roman16.wayfarer.walk.StoneGiant;
import io.github.roman16.wayfarer.walk.TreeArcher;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class Walks {
    private static final double LONG_FALL = 8;
    private static final int CHECK_TICKS = 20;
    private static final int FOUGHT_TICKS = 100;
    private static final int BUILT_BIG = 1024;
    private static final int HOME_BLOCKS = 16;
    private static final int LISTENS_BLOCKS = 32;
    private static final int STILL_SECONDS = 45;
    private static final Map<UUID, Integer> fought = new HashMap<>();
    private static final Map<UUID, Integer> still = new HashMap<>();
    private static final Map<UUID, Vec3> stood = new HashMap<>();

    private Walks() {}

    private enum Remark {
        GIANT("giant"),
        BOAR("boar"),
        GLIDE("glide"),
        SLIDE("slide"),
        WIND("wind"),
        ARROW("arrow"),
        BOX("box"),
        DRUMS("drums"),
        HOOVES("hooves"),
        WOLF("wolf"),
        HOME("home"),
        HOUSES("houses"),
        SEA("sea"),
        FELL("fell"),
        FIGHT("fight"),
        DUNES("dunes"),
        PEOPLE("people"),
        HORSE("horse"),
        RAIN("rain"),
        SNOW("snow"),
        WATER("water"),
        NIGHT("night"),
        STILL("still"),
        FOREST("forest"),
        HIGH("high"),
        FIGHT_AGAIN("fight_again");

        private final String key;

        Remark(String key) {
            this.key = key;
        }
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS != 0) {
            return;
        }
        Trip trip = Trip.of(server);
        ServerLevel level = server.overworld();
        fought.values().removeIf(until -> until < server.getTickCount());
        if (!trip.said(Company.FIRST) || Vigil.silent(server) || Ending.of(server).mute() || LastEvening.busy()) {
            return;
        }
        for (ServerPlayer player : level.getPlayers(player -> player.isAlive() && !player.isSpectator())) {
            boolean moved = !player.position().closerThan(stood.getOrDefault(player.getUUID(), Vec3.ZERO), 1);
            stood.put(player.getUUID(), moved ? player.position() : stood.get(player.getUUID()));
            still.merge(player.getUUID(), 1, (before, one) -> moved ? 0 : before + one);
            if (level.getGameTime() - trip.spokeAt() < Balance.get().talk().walkTicks()) {
                continue;
            }
            Optional<Remark> remark = EnumSet.allOf(Remark.class).stream().filter(each -> !trip.said("walk." + each.key) && fits(level, trip, player, each)).findFirst();
            if (remark.isPresent() && !Talks.hears(player) && !Talks.about(Voice.WAYFARER)) {
                trip.say("walk." + remark.get().key);
                trip.speaks(level.getGameTime());
                Talks.start(Talk.everywhere(Voice.WAYFARER, server).say(Voice.WAYFARER, "walk.wayfarer." + remark.get().key));
                return;
            }
        }
    }

    private static boolean fits(ServerLevel level, Trip trip, ServerPlayer player, Remark remark) {
        BlockPos at = player.blockPosition();
        long time = Math.floorMod(level.getDayTime(), (long) Level.TICKS_PER_DAY);
        boolean calm = level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(LISTENS_BLOCKS / 2.0), mob -> mob instanceof Enemy).isEmpty();
        boolean under = !level.canSeeSky(at);
        return switch (remark) {
            case ARROW -> !level.getEntitiesOfClass(TreeArcher.class, player.getBoundingBox().inflate(Balance.get().archer().seesBlocks()), archer -> archer.stance() == TreeArcher.Stance.DRAWS).isEmpty();
            case BOAR -> !level.getEntitiesOfClass(BoarKing.class, player.getBoundingBox().inflate(LISTENS_BLOCKS)).isEmpty();
            case BOX -> MusicBoxItem.plays(player);
            case DRUMS -> Jungle.of(level.getServer()).hears(player.position()) && !Jungle.of(level.getServer()).done();
            case DUNES -> Desert.of(level.getServer()).holds(player.getX(), player.getZ(), 1) && !Desert.of(level.getServer()).done();
            case FELL -> trip.said("fell");
            case FIGHT, FIGHT_AGAIN -> fought.containsKey(player.getUUID()) && calm && (remark == Remark.FIGHT || trip.said("walk.fight"));
            case FOREST -> level.getBiome(at).is(BiomeTags.IS_FOREST) && !under && time < 11000;
            case GIANT -> !level.getEntitiesOfClass(StoneGiant.class, player.getBoundingBox().inflate(LISTENS_BLOCKS), giant -> giant.stance() != StoneGiant.Stance.SLEEPS).isEmpty();
            case GLIDE -> Motions.does(player, Motion.GLIDES);
            case HIGH -> at.getY() > 150 && level.canSeeSky(at);
            case HOME -> home(level, player, at);
            case HOUSES -> Coast.of(level.getServer()).builds();
            case HOOVES -> !level.getEntitiesOfClass(LostHorse.class, player.getBoundingBox().inflate(LISTENS_BLOCKS), horse -> horse.mood() == LostHorse.Mood.SEEKS).isEmpty();
            case HORSE -> player.getVehicle() instanceof AbstractHorse;
            case NIGHT -> time > 13600 && time < 20000 && !under;
            case PEOPLE -> !level.getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(LISTENS_BLOCKS)).isEmpty();
            case RAIN -> level.isRainingAt(at.above());
            case SEA -> !Coast.of(level.getServer()).done() && Coast.of(level.getServer()).hollow().filter(hollow -> hollow.path(player.getX(), player.getZ()) && player.getY() < Hollow.SEA - 4).isPresent();
            case SLIDE -> Motions.does(player, Motion.SLIDES);
            case SNOW -> !under && (level.getBlockState(at).is(BlockTags.SNOW) || level.getBlockState(at.below()).is(BlockTags.SNOW));
            case STILL -> still.getOrDefault(player.getUUID(), 0) == STILL_SECONDS;
            case WATER -> player.isInWater();
            case WIND -> Mountains.of(level.getServer()).peak().filter(peak -> peak.windy(player.position()) > 0.5).isPresent() && level.canSeeSky(at.above()) && Gusts.blows(level.getGameTime()) > 0;
            case WOLF -> level.getEntitiesOfClass(OldWolf.class, player.getBoundingBox().inflate(LISTENS_BLOCKS)).stream().anyMatch(wolf -> !wolf.hasLineOfSight(player) || wolf.distanceTo(player) < 26);
        };
    }

    private static boolean home(ServerLevel level, ServerPlayer player, BlockPos at) {
        BlockPos bed = player.getRespawnDimension() == Level.OVERWORLD ? player.getRespawnPosition() : null;
        boolean theirs = bed != null && bed.closerThan(at, HOME_BLOCKS) && level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(LISTENS_BLOCKS * 1.5), mob -> mob instanceof Villager || mob instanceof Person).isEmpty();
        return theirs && Wild.made(level, bed, HOME_BLOCKS, HOME_BLOCKS / 4, HOME_BLOCKS).size() >= BUILT_BIG;
    }

    @SubscribeEvent
    static void kills(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player && event.getEntity() instanceof Enemy) {
            fought.put(player.getUUID(), player.server.getTickCount() + FOUGHT_TICKS);
        }
    }

    @SubscribeEvent
    static void falls(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getDistance() > LONG_FALL && !player.isCreative() && Trip.of(player.server).said(Company.FIRST)) {
            Trip.of(player.server).say("fell");
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        fought.clear();
        still.clear();
        stood.clear();
    }
}
