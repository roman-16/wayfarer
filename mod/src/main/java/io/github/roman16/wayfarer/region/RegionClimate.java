package io.github.roman16.wayfarer.region;

import com.mojang.serialization.MapCodec;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.IslandShape;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.BlockPos;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;

public final class RegionClimate implements DensityFunction {
    private static final double FADE = 0.25;
    private static final double REACH = 1.2;
    private static final double WOODS_MIX = 0.75;

    private static volatile Layout laid;

    private final DensityFunction input;
    private final Layout layout;
    private final Kind kind;

    private RegionClimate(DensityFunction input, Kind kind, Layout layout) {
        this.input = input;
        this.kind = kind;
        this.layout = layout;
    }

    private enum Kind {
        EROSION(Map.of(Layout.Place.DESERT, 0.2, Layout.Place.FOREST, -0.3, Layout.Place.JUNGLE, 0.2)),
        TEMPERATURE(Map.of(Layout.Place.BURNED_TOWN, 0.05, Layout.Place.CASTLE, 0.05, Layout.Place.COAST, 0.05, Layout.Place.DESERT, 0.85, Layout.Place.FOREST, 0.0, Layout.Place.JUNGLE, 0.4, Layout.Place.SNOW, -0.75)),
        VEGETATION(Map.of(Layout.Place.BURNED_TOWN, -0.2, Layout.Place.CASTLE, -0.2, Layout.Place.COAST, -0.05, Layout.Place.DESERT, -0.5, Layout.Place.FOREST, 0.4, Layout.Place.JUNGLE, 0.6, Layout.Place.SNOW, -0.2));

        private final Map<Layout.Place, Double> wanted;

        Kind(Map<Layout.Place, Double> wanted) {
            this.wanted = new EnumMap<>(wanted);
        }
    }

    public static NoiseRouter lay(NoiseRouter router, Laid state) {
        if (!island(router.continents())) {
            return router;
        }
        Layout layout = new Layout(router, BARE);
        laid = layout;
        state.wayfarer$lay(layout);
        return new NoiseRouter(router.barrierNoise(), router.fluidLevelFloodednessNoise(), router.fluidLevelSpreadNoise(), router.lavaNoise(),
                new RegionClimate(router.temperature(), Kind.TEMPERATURE, layout), new RegionClimate(router.vegetation(), Kind.VEGETATION, layout), router.continents(),
                new RegionClimate(router.erosion(), Kind.EROSION, layout), router.depth(), router.ridges(), router.initialDensityWithoutJaggedness(), router.finalDensity(),
                router.veinToggle(), router.veinRidged(), router.veinGap());
    }

    public interface Laid {
        void wayfarer$lay(Layout layout);

        Optional<Layout> wayfarer$layout();
    }

    public static Optional<Layout> of(RandomState state) {
        return ((Laid) (Object) state).wayfarer$layout();
    }

    public static Optional<Layout> laid() {
        return Optional.ofNullable(laid);
    }

    private static final Visitor BARE = function -> switch (function) {
        case DensityFunctions.HolderHolder holder -> holder.function().value();
        case DensityFunctions.MarkerOrMarked marker -> marker.wrapped();
        default -> function;
    };

    private static boolean island(DensityFunction continents) {
        AtomicBoolean found = new AtomicBoolean();
        continents.mapAll(function -> {
            boolean shaped = function instanceof IslandShape || function instanceof DensityFunctions.HolderHolder holder && holder.function().value() instanceof IslandShape
                    || function instanceof DensityFunctions.MarkerOrMarked marker && marker.wrapped() instanceof IslandShape;
            found.compareAndSet(false, shaped);
            return function;
        });
        return found.get();
    }

    static double share(double dx, double dz) {
        double radius = Balance.get().layout().regionBlocks();
        double away = Math.hypot(dx, dz);
        if (away > radius * REACH * 1.2) {
            return 0;
        }
        double angle = Math.atan2(dz, dx);
        double bent = away * (1 + 0.08 * Math.sin(3 * angle + 1) + 0.05 * Math.sin(7 * angle) + 0.03 * Math.sin(13 * angle + 2));
        return Mth.clamp((radius * REACH - bent) / (radius * FADE), 0, 1);
    }

    private double usual(FunctionContext context) {
        double usual = input.compute(context);
        if (kind != Kind.TEMPERATURE) {
            return usual;
        }
        Balance.Layout balance = Balance.get().layout();
        return usual * (1 - balance.tiltShare()) + balance.tilt() * Mth.clamp(context.blockZ() * 2.0 / Balance.get().world().acrossBlocks(), -1, 1);
    }

    @Override
    public double compute(FunctionContext context) {
        double value = usual(context);
        for (Map.Entry<Layout.Place, Double> wanted : kind.wanted.entrySet()) {
            BlockPos middle = layout.at(wanted.getKey());
            double share = share(context.blockX() - middle.getX(), context.blockZ() - middle.getZ()) * (kind == Kind.VEGETATION && wanted.getKey() == Layout.Place.FOREST ? WOODS_MIX : 1);
            value = share == 0 ? value : Mth.lerp(share, value, wanted.getValue());
        }
        return value;
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        provider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new RegionClimate(input.mapAll(visitor), kind, layout));
    }

    @Override
    public double minValue() {
        return Math.min(input.minValue(), -1) - 1;
    }

    @Override
    public double maxValue() {
        return Math.max(input.maxValue(), 1) + 1;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return KeyDispatchDataCodec.of(MapCodec.unit(this));
    }
}
