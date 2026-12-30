package io.github.roman16.wayfarer;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

public record Balance(Beam beam, Desert desert, Dragon dragon, Graphics graphics, Knight knight, Mask mask, Riders riders, Sky sky, Spawns spawns, Talk talk, Town town, Trip trip, Wolf wolf,
        World world, Worm worm) {
    private static final Balance LOADED = read();

    public record Beam(int compassDegrees, int compassFarBlocks, int dawnTicks, int desertColour, int duskTicks, int fadeTicks, int forestColour, int hazeBlocks, int hazeBlocksUnshaded, int nearBlocks,
            int thin, int top) {}

    public record Desert(int farthestBlocks, int nearestBlocks, int regionBlocks) {}

    public record Dragon(int afterBlocks, int burnDamage, int burnSeconds, int diveHeight, int flightBlocks, int flightHeight, int fromTick, int scorchRadius, int scorches,
            int seesBlocks, double speed, int untilTick, int warningSeconds) {}

    public record Graphics(List<Integer> farViewChunks, List<String> farViewDetail, List<String> farViewThreads, List<String> heldLight, List<String> profiles,
            List<Integer> renderChunks, List<Integer> simulationChunks) {}

    public record Knight(float damageOverhead, float damageSweep, float damageThrust, int health, int healthPerPlayer, int homeBlocks, int noticeBlocks, int overheadTicks,
            double reach, int recoverTicks, int staggerTicks, int sweepTicks, int thrustTicks) {}

    public record Mask(int fearTicks, int reachBlocks, int restTicks) {}

    public record Riders(int count, float damage, int emeralds, int fromBlocks, int health) {}

    public record Sky(int cloudHeight, float moonFull, float moonNew, float moonPartial) {}

    public record Spawns(int creatureCap) {}

    public record Talk(int answerLockTicks, int charactersPerSecond, int fireBlocks, int leastTicks, int reachBlocks, int startBlocks, int walkTicks) {}

    public record Town(List<Integer> floorSeconds, int giftLight, int herLampTicks, int herMomentTicks, int lampBlocksPerLevel, int lampHung, int lampLeast, int lampMost, int lampsOutTicks, int regionBlocks,
            int shadedLightMore, int shardLight, int silenceTicks, int silentBlocks, double treeLampsFar, double treeLampsNear, int wellTicksPerBlock) {}

    public record Trip(int asideDegrees, int beamFromBlocks, int beamToBlocks, int beginTick, int campfireBlocks, int campfireSeconds, int firstBlocks,
            List<String> kit, int outOfSightBlocks, double strongerPerShard) {}

    public record Wolf(int bite, int fangDamage, int health, int healthPerPlayer) {}

    public record World(int acrossBlocks, double detailShare, int detailWavelengthBlocks, double dryShare, int edgeBlocks, double highest, double innerShare,
            double landContinentalness, double lift, double outerShare, int rimBlocks, double seaFloor, double sink, double warpShare, int warpWavelengthBlocks) {}

    public record Worm(int beneathTicks, double breathLeast, double breathMost, double comeSpeed, int drumBlocks, int leapSeconds, int lureBlocks, int mouthBlocks, int runBlocks, double throwShare,
            double throwSpeed, int walkBlocks, double wanderSpeed) {}

    public static Balance get() {
        return LOADED;
    }

    private static Balance read() {
        try (InputStream stream = Balance.class.getResourceAsStream("/wayfarer/balance.toml")) {
            if (stream == null) {
                throw new IllegalStateException("wayfarer/balance.toml is missing from the mod jar");
            }
            return load(new TomlParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8)));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static Balance load(Config toml) {
        Config beam = toml.get("beam");
        Config desert = toml.get("desert");
        Config dragon = toml.get("dragon");
        Config graphics = toml.get("graphics");
        Config knight = toml.get("knight");
        Config mask = toml.get("mask");
        Config riders = toml.get("riders");
        Config sky = toml.get("sky");
        Config talk = toml.get("talk");
        Config town = toml.get("town");
        Config trip = toml.get("trip");
        Config wolf = toml.get("wolf");
        Config world = toml.get("world");
        Config worm = toml.get("worm");
        return new Balance(
                new Beam(beam.getInt("compass_degrees"), beam.getInt("compass_far_blocks"), beam.getInt("dawn_ticks"), beam.getInt("desert_colour"), beam.getInt("dusk_ticks"),
                        beam.getInt("fade_ticks"), beam.getInt("forest_colour"), beam.getInt("haze_blocks"), beam.getInt("haze_blocks_unshaded"), beam.getInt("near_blocks"), beam.getInt("thin"),
                        beam.getInt("top")),
                new Desert(desert.getInt("farthest_blocks"), desert.getInt("nearest_blocks"), desert.getInt("region_blocks")),
                new Dragon(dragon.getInt("after_blocks"), dragon.getInt("burn_damage"), dragon.getInt("burn_seconds"), dragon.getInt("dive_height"),
                        dragon.getInt("flight_blocks"), dragon.getInt("flight_height"), dragon.getInt("from_tick"), dragon.getInt("scorch_radius"),
                        dragon.getInt("scorches"), dragon.getInt("sees_blocks"), number(dragon, "speed"), dragon.getInt("until_tick"), dragon.getInt("warning_seconds")),
                new Graphics(graphics.get("far_view_chunks"), graphics.get("far_view_detail"), graphics.get("far_view_threads"), graphics.get("held_light"),
                        graphics.get("profiles"), graphics.get("render_chunks"), graphics.get("simulation_chunks")),
                new Knight(knight.getInt("damage_overhead"), knight.getInt("damage_sweep"), knight.getInt("damage_thrust"), knight.getInt("health"),
                        knight.getInt("health_per_player"), knight.getInt("home_blocks"), knight.getInt("notice_blocks"), knight.getInt("overhead_ticks"),
                        number(knight, "reach"), knight.getInt("recover_ticks"), knight.getInt("stagger_ticks"), knight.getInt("sweep_ticks"),
                        knight.getInt("thrust_ticks")),
                new Mask(mask.getInt("fear_ticks"), mask.getInt("reach_blocks"), mask.getInt("rest_ticks")),
                new Riders(riders.getInt("count"), riders.getInt("damage"), riders.getInt("emeralds"), riders.getInt("from_blocks"), riders.getInt("health")),
                new Sky(sky.getInt("cloud_height"), (float) number(sky, "moon_full"), (float) number(sky, "moon_new"), (float) number(sky, "moon_partial")),
                new Spawns(toml.getInt("spawns.creature_cap")),
                new Talk(talk.getInt("answer_lock_ticks"), talk.getInt("characters_per_second"), talk.getInt("fire_blocks"), talk.getInt("least_ticks"), talk.getInt("reach_blocks"),
                        talk.getInt("start_blocks"), talk.getInt("walk_ticks")),
                new Town(town.get("floor_seconds"), town.getInt("gift_light"), town.getInt("her_lamp_ticks"), town.getInt("her_moment_ticks"), town.getInt("lamp_blocks_per_level"), town.getInt("lamp_hung"),
                        town.getInt("lamp_least"), town.getInt("lamp_most"), town.getInt("lamps_out_ticks"), town.getInt("region_blocks"), town.getInt("shaded_light_more"), town.getInt("shard_light"), town.getInt("silence_ticks"), town.getInt("silent_blocks"),
                        number(town, "tree_lamps_far"), number(town, "tree_lamps_near"), town.getInt("well_ticks_per_block")),
                new Trip(trip.getInt("aside_degrees"), trip.getInt("beam_from_blocks"), trip.getInt("beam_to_blocks"), trip.getInt("begin_tick"),
                        trip.getInt("campfire_blocks"), trip.getInt("campfire_seconds"), trip.getInt("first_blocks"), trip.get("kit"),
                        trip.getInt("out_of_sight_blocks"), number(trip, "stronger_per_shard")),
                new Wolf(wolf.getInt("bite"), wolf.getInt("fang_damage"), wolf.getInt("health"), wolf.getInt("health_per_player")),
                new World(world.getInt("across_blocks"), number(world, "detail_share"), world.getInt("detail_wavelength_blocks"), number(world, "dry_share"),
                        world.getInt("edge_blocks"), number(world, "highest"), number(world, "inner_share"), number(world, "land_continentalness"),
                        number(world, "lift"), number(world, "outer_share"), world.getInt("rim_blocks"), number(world, "sea_floor"), number(world, "sink"),
                        number(world, "warp_share"), world.getInt("warp_wavelength_blocks")),
                new Worm(worm.getInt("beneath_ticks"), number(worm, "breath_least"), number(worm, "breath_most"), number(worm, "come_speed"), worm.getInt("drum_blocks"), worm.getInt("leap_seconds"),
                        worm.getInt("lure_blocks"), worm.getInt("mouth_blocks"), worm.getInt("run_blocks"), number(worm, "throw_share"), number(worm, "throw_speed"), worm.getInt("walk_blocks"),
                        number(worm, "wander_speed")));
    }

    private static double number(Config table, String key) {
        return table.<Number>get(key).doubleValue();
    }
}
