package io.github.roman16.wayfarer.region;

import com.mojang.serialization.MapCodec;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.IslandShape;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.BlockPos;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;

public final class DesertClimate implements DensityFunction {
    private static final double DRY = -0.5;
    private static final double FADE = 0.25;
    private static final double HOT = 0.85;
    private static final double LEVEL = 0.2;
    private static final double REACH = 1.2;

    private static volatile DesertPlace laid;

    private final DensityFunction input;
    private final DesertPlace place;
    private final double wanted;

    private DesertClimate(DensityFunction input, double wanted, DesertPlace place) {
        this.input = input;
        this.place = place;
        this.wanted = wanted;
    }

    public static NoiseRouter lay(NoiseRouter router, Laid state) {
        if (!island(router.continents())) {
            return router;
        }
        DesertPlace place = new DesertPlace(router.continents().mapAll(BARE), router.erosion().mapAll(BARE), router.ridges().mapAll(BARE));
        laid = place;
        state.wayfarer$lay(place);
        return new NoiseRouter(router.barrierNoise(), router.fluidLevelFloodednessNoise(), router.fluidLevelSpreadNoise(), router.lavaNoise(),
                new DesertClimate(router.temperature(), HOT, place), new DesertClimate(router.vegetation(), DRY, place), router.continents(),
                new DesertClimate(router.erosion(), LEVEL, place), router.depth(), router.ridges(), router.initialDensityWithoutJaggedness(), router.finalDensity(),
                router.veinToggle(), router.veinRidged(), router.veinGap());
    }

    public interface Laid {
        void wayfarer$lay(DesertPlace place);

        Optional<DesertPlace> wayfarer$desert();
    }

    public static Optional<BlockPos> place(RandomState state) {
        return ((Laid) (Object) state).wayfarer$desert().map(DesertPlace::middle);
    }

    public static Optional<BlockPos> laid() {
        return Optional.ofNullable(laid).map(DesertPlace::middle);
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
        double radius = Balance.get().desert().regionBlocks();
        double away = Math.hypot(dx, dz);
        if (away > radius * REACH * 1.2) {
            return 0;
        }
        double angle = Math.atan2(dz, dx);
        double bent = away * (1 + 0.08 * Math.sin(3 * angle + 1) + 0.05 * Math.sin(7 * angle) + 0.03 * Math.sin(13 * angle + 2));
        return Mth.clamp((radius * REACH - bent) / (radius * FADE), 0, 1);
    }

    @Override
    public double compute(FunctionContext context) {
        BlockPos middle = place.middle();
        double usual = input.compute(context);
        double share = share(context.blockX() - middle.getX(), context.blockZ() - middle.getZ());
        return share == 0 ? usual : Mth.lerp(share, usual, wanted);
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        provider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new DesertClimate(input.mapAll(visitor), wanted, place));
    }

    @Override
    public double minValue() {
        return Math.min(input.minValue(), wanted);
    }

    @Override
    public double maxValue() {
        return Math.max(input.maxValue(), wanted);
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return KeyDispatchDataCodec.of(MapCodec.unit(this));
    }
}
