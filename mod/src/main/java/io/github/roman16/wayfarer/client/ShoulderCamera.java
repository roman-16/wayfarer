package io.github.roman16.wayfarer.client;

import com.github.exopandora.shouldersurfing.api.client.event.ComputeTargetCameraOffsetEvent;
import com.github.exopandora.shouldersurfing.api.event.IEventBus;
import com.github.exopandora.shouldersurfing.api.plugin.IShoulderSurfingPlugin;
import io.github.roman16.wayfarer.dragon.FlownDragon;
import net.minecraft.world.phys.Vec3;

public final class ShoulderCamera implements IShoulderSurfingPlugin {
    private static final Vec3 BEHIND_THE_DRAGON = new Vec3(0, 4, Flying.BEHIND);

    @Override
    public void register(IEventBus bus) {
        bus.register(ShoulderCamera::steps);
    }

    private static void steps(ComputeTargetCameraOffsetEvent event) {
        if (event.getCameraEntity().getVehicle() instanceof FlownDragon) {
            event.setResult(BEHIND_THE_DRAGON);
        }
    }
}
