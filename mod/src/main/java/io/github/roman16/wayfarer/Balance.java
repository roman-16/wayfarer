package io.github.roman16.wayfarer;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

public record Balance(Beam beam, Dragon dragon, Graphics graphics, Knight knight, Riders riders, Sky sky, Spawns spawns, Talk talk, Trip trip, World world) {
    private static final Balance LOADED = read();

    public record Beam(int colour, int compassDegrees, int compassFarBlocks, int dawnTicks, int duskTicks, int fadeTicks, int hazeBlocks, int hazeBlocksUnshaded, int nearBlocks,
            int thin, int top) {}

    public record Dragon(int afterBlocks, int burnDamage, int burnSeconds, int diveHeight, int flightBlocks, int flightHeight, int fromTick, int scorchRadius, int scorches,
            int seesBlocks, double speed, int untilTick, int warningSeconds) {}

    public record Graphics(List<Integer> farViewChunks, List<String> farViewDetail, List<String> farViewThreads, List<String> heldLight, List<String> profiles,
            List<Integer> renderChunks, List<Integer> simulationChunks) {}

    public record Knight(float damageOverhead, float damageSweep, float damageThrust, int health, int healthPerPlayer, int homeBlocks, int noticeBlocks, int overheadTicks,
            double reach, int recoverTicks, int staggerTicks, int sweepTicks, int thrustTicks) {}

    public record Riders(int count, float damage, int emeralds, int fromBlocks, int health) {}

    public record Sky(int cloudHeight, float moonFull, float moonNew, float moonPartial) {}

    public record Spawns(int creatureCap) {}

    public record Talk(int answerLockTicks, int charactersPerSecond, int leastTicks, int reachBlocks, int startBlocks) {}

    public record Trip(int asideDegrees, int beamFromBlocks, int beamToBlocks, int beginTick, int campfireBlocks, int campfireSeconds, int firstBlocks,
            List<String> kit, int outOfSightBlocks, int strangerBlocks) {}

    public record World(int acrossBlocks, double detailShare, int detailWavelengthBlocks, double dryShare, int edgeBlocks, double highest, double innerShare,
            double landContinentalness, double lift, double outerShare, int rimBlocks, double seaFloor, double sink, double warpShare, int warpWavelengthBlocks) {}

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
        Config dragon = toml.get("dragon");
        Config graphics = toml.get("graphics");
        Config knight = toml.get("knight");
        Config riders = toml.get("riders");
        Config sky = toml.get("sky");
        Config talk = toml.get("talk");
        Config trip = toml.get("trip");
        Config world = toml.get("world");
        return new Balance(
                new Beam(beam.getInt("colour"), beam.getInt("compass_degrees"), beam.getInt("compass_far_blocks"), beam.getInt("dawn_ticks"), beam.getInt("dusk_ticks"),
                        beam.getInt("fade_ticks"), beam.getInt("haze_blocks"), beam.getInt("haze_blocks_unshaded"), beam.getInt("near_blocks"), beam.getInt("thin"),
                        beam.getInt("top")),
                new Dragon(dragon.getInt("after_blocks"), dragon.getInt("burn_damage"), dragon.getInt("burn_seconds"), dragon.getInt("dive_height"),
                        dragon.getInt("flight_blocks"), dragon.getInt("flight_height"), dragon.getInt("from_tick"), dragon.getInt("scorch_radius"),
                        dragon.getInt("scorches"), dragon.getInt("sees_blocks"), number(dragon, "speed"), dragon.getInt("until_tick"), dragon.getInt("warning_seconds")),
                new Graphics(graphics.get("far_view_chunks"), graphics.get("far_view_detail"), graphics.get("far_view_threads"), graphics.get("held_light"),
                        graphics.get("profiles"), graphics.get("render_chunks"), graphics.get("simulation_chunks")),
                new Knight(knight.getInt("damage_overhead"), knight.getInt("damage_sweep"), knight.getInt("damage_thrust"), knight.getInt("health"),
                        knight.getInt("health_per_player"), knight.getInt("home_blocks"), knight.getInt("notice_blocks"), knight.getInt("overhead_ticks"),
                        number(knight, "reach"), knight.getInt("recover_ticks"), knight.getInt("stagger_ticks"), knight.getInt("sweep_ticks"),
                        knight.getInt("thrust_ticks")),
                new Riders(riders.getInt("count"), riders.getInt("damage"), riders.getInt("emeralds"), riders.getInt("from_blocks"), riders.getInt("health")),
                new Sky(sky.getInt("cloud_height"), (float) number(sky, "moon_full"), (float) number(sky, "moon_new"), (float) number(sky, "moon_partial")),
                new Spawns(toml.getInt("spawns.creature_cap")),
                new Talk(talk.getInt("answer_lock_ticks"), talk.getInt("characters_per_second"), talk.getInt("least_ticks"), talk.getInt("reach_blocks"),
                        talk.getInt("start_blocks")),
                new Trip(trip.getInt("aside_degrees"), trip.getInt("beam_from_blocks"), trip.getInt("beam_to_blocks"), trip.getInt("begin_tick"),
                        trip.getInt("campfire_blocks"), trip.getInt("campfire_seconds"), trip.getInt("first_blocks"), trip.get("kit"),
                        trip.getInt("out_of_sight_blocks"), trip.getInt("stranger_blocks")),
                new World(world.getInt("across_blocks"), number(world, "detail_share"), world.getInt("detail_wavelength_blocks"), number(world, "dry_share"),
                        world.getInt("edge_blocks"), number(world, "highest"), number(world, "inner_share"), number(world, "land_continentalness"),
                        number(world, "lift"), number(world, "outer_share"), world.getInt("rim_blocks"), number(world, "sea_floor"), number(world, "sink"),
                        number(world, "warp_share"), world.getInt("warp_wavelength_blocks")));
    }

    private static double number(Config table, String key) {
        return table.<Number>get(key).doubleValue();
    }
}
