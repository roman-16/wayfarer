package io.github.roman16.wayfarer;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

public record Balance(Archer archer, Beam beam, Bell bell, Blades blades, Boar boar, Castle castle, Coast coast, Cold cold, Dragon dragon, End end, Fever fever, Flight flight, Giant giant, Glide glide, Graphics graphics, Guards guards, Hammer hammer, Harpoon harpoon, Horse horse, King king, KnifeTip knifeTip, Knight knight, Lance lance, Layout layout, Longsword longsword, Mask mask, Meadow meadow, MusicBox musicBox, Reflection reflection, Riders riders, Rope rope, Sisters sisters, Sky sky, Slide slide, Spawns spawns, StillShield stillShield, Talk talk, Temple temple, Town town, Trip trip, Wind wind, Wolf wolf,
        World world, Worm worm) {
    private static final Balance LOADED = read();

    public record Archer(int drawTicks, float knife, int health, int healthPerPlayer, float shot, int seesBlocks) {}

    public record Beam(int burnedTownColour, int castleColour, int coastColour, int compassDegrees, int compassFarBlocks, int dawnTicks, int desertColour, int duskTicks, int fadeTicks, int forestColour, int hazeBlocks, int hazeBlocksUnshaded, int jungleColour, int mountainsColour, int nearBlocks, int rainBlocks, int snowColour,
            int thin, int top) {}

    public record Bell(int asksSeconds, double callsBlocks, double circleSpeed, double diveSpeed, int doubtsDays, int flash, int standsSeconds) {}

    public record Blades(double answer, int damage, int readyTicks, int restTicks) {}

    public record Boar(double charge, int health, int healthPerPlayer, int homeBlocks, int stuckSeconds, double toss) {}

    public record Castle(int changeSeconds, int changesSeconds, int cut, int napSeconds, int restTicks, double turns, double wanders) {}

    public record Coast(int cliffBlocks, int fallSeconds, int rodTicks) {}

    public record Cold(int hurts, int seconds) {}

    public record Dragon(int afterBlocks, int burnDamage, int burnSeconds, int diveHeight, int flightBlocks, int flightHeight, int fromTick, int passesDays, int scorchRadius, int scorches,
            int seesBlocks, double speed, int untilTick, int warningSeconds) {}

    public record End(int bite, int breath, int burnBlocks, int firstHoleBlocks, int groundSeconds, int health, int healthPerPlayer, int holeDays, int holes, int lateTicks, int seesBlocks, int sightSeconds, int sweep) {}

    public record Fever(int calmBlocks, double calms, int healerBlocks, int heals, double hit, double rests, double runs, double walks) {}

    public record Flight(int blur, int blurs, double dives, double fast, int least, int seconds, double slow, int turns) {}

    public record Giant(int health, int healthPerPlayer, int homeBlocks, int slam, int stomp) {}

    public record Glide(double fast, double sinks) {}

    public record Graphics(List<Integer> farViewChunks, List<String> farViewDetail, List<String> farViewThreads, List<String> heldLight, List<String> profiles,
            List<Integer> renderChunks, List<Integer> simulationChunks) {}

    public record Guards(double hearsRunning, double hearsWalking, double quick, double seesByDay, double seesByNight, double seesSneaking) {}

    public record Hammer(double damage, double throwsBack, double wide) {}

    public record Harpoon(double damage, float hookDamage, double pull, double reachBlocks, int restTicks) {}

    public record Horse(double health, double jump, double speed) {}

    public record King(float damageLand, float damageWater, int health, int healthPerPlayer, int homeBlocks, double hookBlocks, int noticeBlocks, double pullLand, double pullWater, int strandedTicks, float waterShare) {}

    public record KnifeTip(int damage, int dragon) {}

    public record Knight(float damageOverhead, float damageSweep, float damageThrust, int health, int healthPerPlayer, int homeBlocks, int noticeBlocks, int overheadTicks,
            double reach, int recoverTicks, int staggerTicks, int sweepTicks, int thrustTicks) {}

    public record Lance(int damage, double gallop) {}

    public record Layout(int apartBlocks, int castleApartBlocks, int castleFrom, int castleWide, int coastFrom, int coastWide, int innerFrom, int innerWide, int outerFrom, int outerWide, int regionBlocks,
            double tilt, double tiltShare) {}

    public record Longsword(int damage) {}

    public record Mask(int fearTicks, int reachBlocks, int restTicks) {}

    public record Meadow(int radius, int silentBlocks) {}

    public record MusicBox(int calmBlocks, int playTicks, int restTicks) {}

    public record Reflection(double least, double most, double share, double shot, int ways) {}

    public record Riders(int count, float damage, int emeralds, int fromBlocks, int health) {}

    public record Rope(double fastest, double flies, double keeps, double pumps, double reachBlocks, double reels) {}

    public record Sisters(int bash, int bladesHealth, double covered, double faster, int gateSeconds, int healthPerPlayer, int homeBlocks, int restTicks, int shieldHealth, int slash) {}

    public record Sky(int cloudHeight, float moonFull, float moonNew, float moonPartial) {}

    public record Slide(double fastest, double gains, double kicks, double slowsOnIce, double slowsOnSnow, double starts, double steers) {}

    public record Spawns(int creatureCap) {}

    public record StillShield(double share, double throwsBack) {}

    public record Talk(int answerLockTicks, int charactersPerSecond, int fireBlocks, int leastTicks, int reachBlocks, int startBlocks, int walkTicks) {}

    public record Temple(int helpFalls, int nightBlocks) {}

    public record Town(List<Integer> floorSeconds, int giftLight, int herLampTicks, int herMomentTicks, int lampBlocksPerLevel, int lampHung, int lampLeast, int lampMost, int lampsOutTicks, int regionBlocks,
            int shadedLightMore, int shardLight, int silenceTicks, int silentBlocks, double treeLampsFar, double treeLampsNear, int wellTicksPerBlock) {}

    public record Trip(int asideDegrees, int beginTick, int campfireBlocks, int campfireSeconds, int firstBlocks,
            List<String> kit, int outOfSightBlocks, double strongerPerShard) {}

    public record Wind(int calmTicks, int flutterTicks, int gustTicks, double pushesInAir, double pushesOnGround, double sneaking) {}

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
        Config archer = toml.get("archer");
        Config beam = toml.get("beam");
        Config bell = toml.get("bell");
        Config blades = toml.get("blades");
        Config boar = toml.get("boar");
        Config castle = toml.get("castle");
        Config coast = toml.get("coast");
        Config cold = toml.get("cold");
        Config dragon = toml.get("dragon");
        Config end = toml.get("end");
        Config fever = toml.get("fever");
        Config flight = toml.get("flight");
        Config giant = toml.get("giant");
        Config glide = toml.get("glide");
        Config graphics = toml.get("graphics");
        Config guards = toml.get("guards");
        Config hammer = toml.get("hammer");
        Config harpoon = toml.get("harpoon");
        Config horse = toml.get("horse");
        Config king = toml.get("king");
        Config knifeTip = toml.get("knife_tip");
        Config knight = toml.get("knight");
        Config lance = toml.get("lance");
        Config layout = toml.get("layout");
        Config longsword = toml.get("longsword");
        Config mask = toml.get("mask");
        Config meadow = toml.get("meadow");
        Config musicBox = toml.get("music_box");
        Config reflection = toml.get("reflection");
        Config riders = toml.get("riders");
        Config rope = toml.get("rope");
        Config sisters = toml.get("sisters");
        Config sky = toml.get("sky");
        Config slide = toml.get("slide");
        Config stillShield = toml.get("still_shield");
        Config talk = toml.get("talk");
        Config temple = toml.get("temple");
        Config town = toml.get("town");
        Config trip = toml.get("trip");
        Config wind = toml.get("wind");
        Config wolf = toml.get("wolf");
        Config world = toml.get("world");
        Config worm = toml.get("worm");
        return new Balance(
                new Archer(archer.getInt("draw_ticks"), archer.getInt("knife"), archer.getInt("health"), archer.getInt("health_per_player"), archer.getInt("shot"), archer.getInt("sees_blocks")),
                new Beam(beam.getInt("burned_town_colour"), beam.getInt("castle_colour"), beam.getInt("coast_colour"), beam.getInt("compass_degrees"), beam.getInt("compass_far_blocks"), beam.getInt("dawn_ticks"), beam.getInt("desert_colour"), beam.getInt("dusk_ticks"),
                        beam.getInt("fade_ticks"), beam.getInt("forest_colour"), beam.getInt("haze_blocks"), beam.getInt("haze_blocks_unshaded"), beam.getInt("jungle_colour"), beam.getInt("mountains_colour"), beam.getInt("near_blocks"), beam.getInt("rain_blocks"), beam.getInt("snow_colour"), beam.getInt("thin"),
                        beam.getInt("top")),
                new Bell(bell.getInt("asks_seconds"), number(bell, "calls_blocks"), number(bell, "circle_speed"), number(bell, "dive_speed"), bell.getInt("doubts_days"), bell.getInt("flash"), bell.getInt("stands_seconds")),
                new Blades(number(blades, "answer"), blades.getInt("damage"), blades.getInt("ready_ticks"), blades.getInt("rest_ticks")),
                new Boar(number(boar, "charge"), boar.getInt("health"), boar.getInt("health_per_player"), boar.getInt("home_blocks"), boar.getInt("stuck_seconds"), number(boar, "toss")),
                new Castle(castle.getInt("change_seconds"), castle.getInt("changes_seconds"), castle.getInt("cut"), castle.getInt("nap_seconds"), castle.getInt("rest_ticks"), number(castle, "turns"), number(castle, "wanders")),
                new Coast(coast.getInt("cliff_blocks"), coast.getInt("fall_seconds"), coast.getInt("rod_ticks")),
                new Cold(cold.getInt("hurts"), cold.getInt("seconds")),
                new Dragon(dragon.getInt("after_blocks"), dragon.getInt("burn_damage"), dragon.getInt("burn_seconds"), dragon.getInt("dive_height"),
                        dragon.getInt("flight_blocks"), dragon.getInt("flight_height"), dragon.getInt("from_tick"), dragon.getInt("passes_days"), dragon.getInt("scorch_radius"),
                        dragon.getInt("scorches"), dragon.getInt("sees_blocks"), number(dragon, "speed"), dragon.getInt("until_tick"), dragon.getInt("warning_seconds")),
                new End(end.getInt("bite"), end.getInt("breath"), end.getInt("burn_blocks"), end.getInt("first_hole_blocks"), end.getInt("ground_seconds"), end.getInt("health"), end.getInt("health_per_player"), end.getInt("hole_days"), end.getInt("holes"), end.getInt("late_ticks"),
                        end.getInt("sees_blocks"), end.getInt("sight_seconds"), end.getInt("sweep")),
                new Fever(fever.getInt("calm_blocks"), number(fever, "calms"), fever.getInt("healer_blocks"), fever.getInt("heals"), number(fever, "hit"), number(fever, "rests"), number(fever, "runs"), number(fever, "walks")),
                new Flight(flight.getInt("blur"), flight.getInt("blurs"), number(flight, "dives"), number(flight, "fast"), flight.getInt("least"), flight.getInt("seconds"), number(flight, "slow"), flight.getInt("turns")),
                new Giant(giant.getInt("health"), giant.getInt("health_per_player"), giant.getInt("home_blocks"), giant.getInt("slam"), giant.getInt("stomp")),
                new Glide(number(glide, "fast"), number(glide, "sinks")),
                new Graphics(graphics.get("far_view_chunks"), graphics.get("far_view_detail"), graphics.get("far_view_threads"), graphics.get("held_light"),
                        graphics.get("profiles"), graphics.get("render_chunks"), graphics.get("simulation_chunks")),
                new Guards(number(guards, "hears_running"), number(guards, "hears_walking"), number(guards, "quick"), number(guards, "sees_by_day"), number(guards, "sees_by_night"), number(guards, "sees_sneaking")),
                new Hammer(number(hammer, "damage"), number(hammer, "throws_back"), number(hammer, "wide")),
                new Harpoon(number(harpoon, "damage"), harpoon.getInt("hook_damage"), number(harpoon, "pull"), number(harpoon, "reach_blocks"), harpoon.getInt("rest_ticks")),
                new Horse(number(horse, "health"), number(horse, "jump"), number(horse, "speed")),
                new King(king.getInt("damage_land"), king.getInt("damage_water"), king.getInt("health"), king.getInt("health_per_player"), king.getInt("home_blocks"), number(king, "hook_blocks"), king.getInt("notice_blocks"),
                        number(king, "pull_land"), number(king, "pull_water"), king.getInt("stranded_ticks"), (float) number(king, "water_share")),
                new KnifeTip(knifeTip.getInt("damage"), knifeTip.getInt("dragon")),
                new Knight(knight.getInt("damage_overhead"), knight.getInt("damage_sweep"), knight.getInt("damage_thrust"), knight.getInt("health"),
                        knight.getInt("health_per_player"), knight.getInt("home_blocks"), knight.getInt("notice_blocks"), knight.getInt("overhead_ticks"),
                        number(knight, "reach"), knight.getInt("recover_ticks"), knight.getInt("stagger_ticks"), knight.getInt("sweep_ticks"),
                        knight.getInt("thrust_ticks")),
                new Lance(lance.getInt("damage"), number(lance, "gallop")),
                new Layout(layout.getInt("apart_blocks"), layout.getInt("castle_apart_blocks"), layout.getInt("castle_from"), layout.getInt("castle_wide"), layout.getInt("coast_from"), layout.getInt("coast_wide"),
                        layout.getInt("inner_from"), layout.getInt("inner_wide"), layout.getInt("outer_from"), layout.getInt("outer_wide"), layout.getInt("region_blocks"), number(layout, "tilt"), number(layout, "tilt_share")),
                new Longsword(longsword.getInt("damage")),
                new Mask(mask.getInt("fear_ticks"), mask.getInt("reach_blocks"), mask.getInt("rest_ticks")),
                new Meadow(meadow.getInt("radius"), meadow.getInt("silent_blocks")),
                new MusicBox(musicBox.getInt("calm_blocks"), musicBox.getInt("play_ticks"), musicBox.getInt("rest_ticks")),
                new Reflection(number(reflection, "least"), number(reflection, "most"), number(reflection, "share"), number(reflection, "shot"), reflection.getInt("ways")),
                new Riders(riders.getInt("count"), riders.getInt("damage"), riders.getInt("emeralds"), riders.getInt("from_blocks"), riders.getInt("health")),
                new Rope(number(rope, "fastest"), number(rope, "flies"), number(rope, "keeps"), number(rope, "pumps"), number(rope, "reach_blocks"), number(rope, "reels")),
                new Sisters(sisters.getInt("bash"), sisters.getInt("blades_health"), number(sisters, "covered"), number(sisters, "faster"), sisters.getInt("gate_seconds"), sisters.getInt("health_per_player"), sisters.getInt("home_blocks"),
                        sisters.getInt("rest_ticks"), sisters.getInt("shield_health"), sisters.getInt("slash")),
                new Sky(sky.getInt("cloud_height"), (float) number(sky, "moon_full"), (float) number(sky, "moon_new"), (float) number(sky, "moon_partial")),
                new Slide(number(slide, "fastest"), number(slide, "gains"), number(slide, "kicks"), number(slide, "slows_on_ice"), number(slide, "slows_on_snow"), number(slide, "starts"), number(slide, "steers")),
                new Spawns(toml.getInt("spawns.creature_cap")),
                new StillShield(number(stillShield, "share"), number(stillShield, "throws_back")),
                new Talk(talk.getInt("answer_lock_ticks"), talk.getInt("characters_per_second"), talk.getInt("fire_blocks"), talk.getInt("least_ticks"), talk.getInt("reach_blocks"),
                        talk.getInt("start_blocks"), talk.getInt("walk_ticks")),
                new Temple(temple.getInt("help_falls"), temple.getInt("night_blocks")),
                new Town(town.get("floor_seconds"), town.getInt("gift_light"), town.getInt("her_lamp_ticks"), town.getInt("her_moment_ticks"), town.getInt("lamp_blocks_per_level"), town.getInt("lamp_hung"),
                        town.getInt("lamp_least"), town.getInt("lamp_most"), town.getInt("lamps_out_ticks"), town.getInt("region_blocks"), town.getInt("shaded_light_more"), town.getInt("shard_light"), town.getInt("silence_ticks"), town.getInt("silent_blocks"),
                        number(town, "tree_lamps_far"), number(town, "tree_lamps_near"), town.getInt("well_ticks_per_block")),
                new Trip(trip.getInt("aside_degrees"), trip.getInt("begin_tick"),
                        trip.getInt("campfire_blocks"), trip.getInt("campfire_seconds"), trip.getInt("first_blocks"), trip.get("kit"),
                        trip.getInt("out_of_sight_blocks"), number(trip, "stronger_per_shard")),
                new Wind(wind.getInt("calm_ticks"), wind.getInt("flutter_ticks"), wind.getInt("gust_ticks"), number(wind, "pushes_in_air"), number(wind, "pushes_on_ground"), number(wind, "sneaking")),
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
