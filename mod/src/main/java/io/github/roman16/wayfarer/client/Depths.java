package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.snow.Snow;
import java.util.Optional;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
final class Depths {
    private static final float DEEP_FAR = 20;
    private static final float SHALLOW_FAR = 30;
    private static final Vec3 DEEP = new Vec3(0.012, 0.03, 0.07);
    private static final Vec3 SHALLOW = new Vec3(0.09, 0.2, 0.34);

    private Depths() {}

    private static Optional<Double> sunk(Camera camera) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.level.dimension() != Level.OVERWORLD || camera.getFluidInCamera() != FogType.WATER) {
            return Optional.empty();
        }
        return Snow.known().tarn().filter(tarn -> tarn.holds(camera.getBlockPosition())).map(tarn -> tarn.sunk(camera.getPosition().y));
    }

    @SubscribeEvent
    static void colour(ViewportEvent.ComputeFogColor event) {
        sunk(event.getCamera()).ifPresent(sunk -> {
            float day = Math.max(0.25f, Minecraft.getInstance().level.getSkyDarken((float) event.getPartialTick()));
            Vec3 colour = SHALLOW.lerp(DEEP, sunk).scale(day);
            event.setRed((float) colour.x);
            event.setGreen((float) colour.y);
            event.setBlue((float) colour.z);
        });
    }

    @SubscribeEvent
    static void fog(ViewportEvent.RenderFog event) {
        sunk(event.getCamera()).ifPresent(sunk -> {
            event.setNearPlaneDistance(0);
            event.setFarPlaneDistance((float) Mth.lerp(sunk, SHALLOW_FAR, DEEP_FAR));
            event.setCanceled(true);
        });
    }
}
