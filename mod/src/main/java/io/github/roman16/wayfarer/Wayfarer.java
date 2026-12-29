package io.github.roman16.wayfarer;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(Wayfarer.MODID)
public final class Wayfarer {
    public static final String MODID = "wayfarer";
    private static final DeferredRegister<MapCodec<? extends DensityFunction>> DENSITY_FUNCTIONS = DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, MODID);

    static {
        DENSITY_FUNCTIONS.register("island", () -> IslandShape.CODEC);
    }

    public Wayfarer(IEventBus bus) {
        DENSITY_FUNCTIONS.register(bus);
        Things.register(bus);
        bus.addListener(Wires::register);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
