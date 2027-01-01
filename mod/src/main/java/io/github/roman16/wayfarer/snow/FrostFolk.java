package io.github.roman16.wayfarer.snow;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Person.Who;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.people.Rounds.Rest;
import io.github.roman16.wayfarer.people.Rounds.Spot;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.town.TableSettingBlock;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class FrostFolk {
    static final List<Who> ALL = List.of(Who.SEEKER, Who.EMBROIDERER, Who.GARDENER, Who.SNOW_BOY, Who.SNOW_GIRL, Who.SOUP_WOMAN, Who.WOODCUTTER);
    private static final double FIRE_RING = 3.6;
    private static final double GARDEN_RING = 9.2;
    private static final double PACE = 0.95;
    private static final int CALM_BLOCKS = 56;
    private static final int EVENING = 11600;
    private static final int GREETS_BLOCKS = 7;
    private static final int HOMES_CHUNKS = 2;
    private static final int MORNING = 23600;
    private static final int NEAR_BLOCKS = 128;
    private static final int NIGHT = 13800;
    private static final int STAYS_TICKS = 1500;

    private FrostFolk() {}

    static List<Person> all(ServerLevel level, Tarn tarn) {
        return level.getEntitiesOfClass(Person.class, new AABB(tarn.glen()).inflate(Glen.REACH, level.getHeight(), Glen.REACH), person -> person.isAlive() && person.who().embroiders());
    }

    static Optional<Person> find(ServerLevel level, Tarn tarn, Who who) {
        return all(level, tarn).stream().filter(person -> person.who() == who).findFirst();
    }

    static boolean evening(ServerLevel level) {
        long time = Rounds.time(level);
        return time >= EVENING && time < NIGHT;
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Snow snow = Snow.of(server);
        if (server.getTickCount() % Rounds.CHECK_TICKS != 0 || snow.glen().isEmpty()) {
            return;
        }
        ServerLevel level = server.overworld();
        Tarn tarn = snow.glen().get();
        BlockPos glen = tarn.glen();
        boolean visited = level.getNearestPlayer(glen.getX(), glen.getY(), glen.getZ(), NEAR_BLOCKS, false) != null;
        if (!visited || !Rounds.awake(level, glen, HOMES_CHUNKS)) {
            return;
        }
        Map<Who, List<Person>> here = new EnumMap<>(Who.class);
        all(level, tarn).forEach(person -> here.computeIfAbsent(person.who(), who -> new ArrayList<>()).add(person));
        for (Who who : ALL) {
            Spot spot = spot(level, tarn, who);
            Rounds.walk(level, Rounds.only(level, here.getOrDefault(who, List.of()), spot, who), spot, from -> spot.at(), PACE);
        }
        hearth(level, snow, tarn);
        Trip trip = Trip.of(server);
        find(level, tarn, Who.SEEKER).filter(woman -> Tales.news(snow, trip, level, woman, GREETS_BLOCKS)).ifPresent(woman -> {
            if (level.getNearestPlayer(woman, GREETS_BLOCKS) instanceof ServerPlayer player && !player.isSpectator() && !Talks.hears(player)) {
                Tales.greet(woman, player);
            }
        });
    }

    static void hearth(ServerLevel level, Snow snow, Tarn tarn) {
        BlockPos bowl = Glen.bowl(tarn);
        boolean waits = snow.told() == Snow.Told.NOTHING && evening(level);
        BlockState there = level.getBlockState(bowl);
        if (waits && there.isAir()) {
            level.setBlockAndUpdate(bowl, Things.TABLE_SETTING.get().defaultBlockState().setValue(TableSettingBlock.FOOD, TableSettingBlock.Food.STEW));
        } else if (!waits && there.is(Things.TABLE_SETTING.get())) {
            level.removeBlock(bowl, false);
        }
        BlockPos ninth = Lake.ninth(Glen.hearth(tarn), Glen.hearthPoints(tarn));
        boolean away = snow.told() != Snow.Told.NOTHING && snow.toldOn() == level.getDayTime() / Level.TICKS_PER_DAY;
        if (away && level.getBlockState(ninth).is(Things.SMALL_STONE.get())) {
            level.removeBlock(ninth, false);
            level.playSound(null, ninth, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 1, 0.8f);
        } else if (!away && level.getBlockState(ninth).isAir()) {
            level.setBlockAndUpdate(ninth, Things.SMALL_STONE.get().defaultBlockState());
        }
    }

    private static Spot byTheFire(ServerLevel level, Tarn tarn, Who who) {
        BlockPos fire = Glen.hearth(tarn);
        Vec3 way = Glen.hearthPoints(tarn);
        double angle = Math.atan2(way.z, way.x) + Math.toRadians(35 + ALL.indexOf(who) * 48.0);
        BlockPos at = BlockPos.containing(Vec3.atCenterOf(fire).add(Math.cos(angle) * FIRE_RING, 0, Math.sin(angle) * FIRE_RING));
        return Spot.around(Rounds.ground(level, at), fire, Rest.SITS);
    }

    private static Optional<Spot> asleep(ServerLevel level, Tarn tarn, Who who) {
        return switch (who) {
            case EMBROIDERER -> Rounds.inBed(level, Glen.House.EMBROIDERERS.bed(tarn, 0));
            case GARDENER -> Rounds.inBed(level, Glen.House.GARDENERS.bed(tarn, 0));
            case SEEKER -> Rounds.inBed(level, Glen.House.SEEKERS.bed(tarn, 0));
            case SNOW_BOY -> Rounds.inBed(level, Glen.House.EMBROIDERERS.bed(tarn, 1));
            case SNOW_GIRL -> Rounds.inBed(level, Glen.House.EMBROIDERERS.bed(tarn, 2));
            case SOUP_WOMAN -> Rounds.inBed(level, Glen.House.SOUPS.bed(tarn, 0));
            default -> Rounds.inBed(level, Glen.House.WOODCUTTERS.bed(tarn, 0));
        };
    }

    private static Spot before(ServerLevel level, Tarn tarn, Glen.House house, int aside) {
        Frame frame = house.frame(tarn);
        return Spot.standing(Rounds.ground(level, house.step(tarn).relative(frame.right(), aside)), frame.front());
    }

    static Spot spot(ServerLevel level, Tarn tarn, Who who) {
        long time = Rounds.time(level);
        if (evening(level)) {
            return byTheFire(level, tarn, who);
        }
        if (time >= NIGHT && time < MORNING) {
            return asleep(level, tarn, who).orElseGet(() -> byTheFire(level, tarn, who));
        }
        return switch (who) {
            case EMBROIDERER -> before(level, tarn, Glen.House.EMBROIDERERS, 1);
            case GARDENER -> {
                double angle = Math.toRadians(time / STAYS_TICKS * 80.0 + 20);
                BlockPos at = tarn.glen().offset((int) Math.round(Math.cos(angle) * GARDEN_RING), 0, (int) Math.round(Math.sin(angle) * GARDEN_RING));
                yield Spot.around(Rounds.ground(level, at), tarn.glen(), Rest.STANDS);
            }
            case SEEKER -> {
                BlockPos fire = Glen.hearth(tarn);
                BlockPos at = BlockPos.containing(Vec3.atCenterOf(fire).subtract(Glen.hearthPoints(tarn).yRot(0.7f).scale(2.8)));
                yield Spot.around(Rounds.ground(level, at), fire, Rest.STANDS);
            }
            case SNOW_BOY, SNOW_GIRL -> {
                double angle = Math.toRadians(time / STAYS_TICKS * 110.0 + (who == Who.SNOW_BOY ? 200 : 218));
                BlockPos at = tarn.glen().offset((int) Math.round(Math.cos(angle) * GARDEN_RING), 0, (int) Math.round(Math.sin(angle) * GARDEN_RING));
                yield Spot.around(Rounds.ground(level, at), tarn.glen(), Rest.STANDS);
            }
            case SOUP_WOMAN -> before(level, tarn, Glen.House.SOUPS, 1);
            default -> before(level, tarn, Glen.House.WOODCUTTERS, -1);
        };
    }

    @SubscribeEvent
    static void spawns(FinalizeSpawnEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && event.getEntity() instanceof Enemy && event.getSpawnType() == MobSpawnType.NATURAL
                && Snow.of(level.getServer()).glen().filter(tarn -> event.getEntity().blockPosition().closerThan(tarn.glen(), CALM_BLOCKS)).isPresent()) {
            event.setSpawnCancelled(true);
        }
    }
}
