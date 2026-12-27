package io.github.roman16.wayfarer;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

public record Balance(Graphics graphics, Sky sky, Spawns spawns, World world) {
    private static final Balance LOADED = read();

    public record Graphics(List<Integer> farViewChunks, List<String> farViewDetail, List<String> farViewThreads, List<String> heldLight, List<String> profiles,
            List<Integer> renderChunks, List<Integer> simulationChunks) {}

    public record Sky(int cloudHeight, float moonFull, float moonNew, float moonPartial) {}

    public record Spawns(int creatureCap) {}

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
        Config graphics = toml.get("graphics");
        Config sky = toml.get("sky");
        Config world = toml.get("world");
        return new Balance(
                new Graphics(graphics.get("far_view_chunks"), graphics.get("far_view_detail"), graphics.get("far_view_threads"), graphics.get("held_light"),
                        graphics.get("profiles"), graphics.get("render_chunks"), graphics.get("simulation_chunks")),
                new Sky(sky.getInt("cloud_height"), (float) number(sky, "moon_full"), (float) number(sky, "moon_new"), (float) number(sky, "moon_partial")),
                new Spawns(toml.getInt("spawns.creature_cap")),
                new World(world.getInt("across_blocks"), number(world, "detail_share"), world.getInt("detail_wavelength_blocks"), number(world, "dry_share"),
                        world.getInt("edge_blocks"), number(world, "highest"), number(world, "inner_share"), number(world, "land_continentalness"),
                        number(world, "lift"), number(world, "outer_share"), world.getInt("rim_blocks"), number(world, "sea_floor"), number(world, "sink"),
                        number(world, "warp_share"), world.getInt("warp_wavelength_blocks")));
    }

    private static double number(Config table, String key) {
        return table.<Number>get(key).doubleValue();
    }
}
