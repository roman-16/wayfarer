package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.dragon.FlownDragon;
import io.github.roman16.wayfarer.gift.Flight;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
public final class Flying {
    private static final ResourceLocation BLUR = ResourceLocation.withDefaultNamespace("shaders/post/blur.json");
    private static final int COLOUR = 0xFFFFD79A;
    static final float BEHIND = 20;
    private static final int FARTHEST = 320;
    private static final int TALL = 128;
    private static final float GLOW = 2.2f;
    private static final float HEART = 1.2f;
    private static PostChain blur;
    private static float blurred;
    private static int high;
    private static List<BlockPos> lights = List.of();
    private static int wide;

    private Flying() {}

    public static void show(List<BlockPos> places) {
        lights = places;
    }

    private static Optional<FlownDragon> flown() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.getVehicle() instanceof FlownDragon dragon ? Optional.of(dragon) : Optional.empty();
    }

    @SubscribeEvent
    static void steers(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        flown().ifPresent(dragon -> dragon.steers(0.5 + player.input.forwardImpulse * 0.5, player.input.jumping, player.input.shiftKeyDown));
    }

    @SubscribeEvent
    static void nears(ClientTickEvent.Post event) {
        Balance.Flight balance = Balance.get().flight();
        float wanted = flown().filter(dragon -> dragon.seat() == FlownDragon.Seat.BLURRED).map(dragon -> (float) Mth.clamp(1 - (dragon.above() - balance.least()) / (balance.blurs() - balance.least()), 0, 1) * balance.blur()).orElse(0f);
        blurred += (wanted - blurred) * 0.15f;
    }

    @SubscribeEvent
    static void clicks(InputEvent.InteractionKeyMappingTriggered event) {
        if (flown().isEmpty()) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.isAttack()) {
            PacketDistributor.sendToServer(new Flight.Roars());
        }
    }

    @SubscribeEvent
    static void steps(CalculateDetachedCameraDistanceEvent event) {
        if (event.getCamera().getEntity().getVehicle() instanceof FlownDragon) {
            event.setDistance(BEHIND);
        }
    }

    @SubscribeEvent
    static void hides(RenderPlayerEvent.Pre event) {
        if (Flight.within(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void hands(RenderHandEvent event) {
        if (flown().isPresent()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void smears(RenderGuiEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (blurred < 1 || flown().isEmpty()) {
            return;
        }
        int nowWide = minecraft.getWindow().getWidth();
        int nowHigh = minecraft.getWindow().getHeight();
        try {
            if (blur == null) {
                blur = new PostChain(minecraft.getTextureManager(), minecraft.getResourceManager(), minecraft.getMainRenderTarget(), BLUR);
                wide = 0;
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        if (wide != nowWide || high != nowHigh) {
            wide = nowWide;
            high = nowHigh;
            blur.resize(wide, high);
        }
        event.getGuiGraphics().flush();
        blur.setUniform("Radius", blurred);
        blur.process(event.getPartialTick().getGameTimeDeltaTicks());
        minecraft.getMainRenderTarget().bindWrite(false);
    }

    @SubscribeEvent
    static void shines(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || flown().isEmpty()) {
            return;
        }
        Vec3 eye = event.getCamera().getPosition();
        for (BlockPos light : lights) {
            Vec3 off = Vec3.atLowerCornerOf(light).subtract(eye);
            double scale = Math.min(1, FARTHEST / off.horizontalDistance());
            float wider = (float) Math.max(1, off.horizontalDistance() * scale / FARTHEST * 3);
            PoseStack pose = event.getPoseStack();
            pose.pushPose();
            pose.translate(off.x * scale, off.y * scale, off.z * scale);
            MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
            BeaconRenderer.renderBeaconBeam(pose, buffers, BeaconRenderer.BEAM_LOCATION, event.getPartialTick().getGameTimeDeltaPartialTick(true), 1, minecraft.level.getGameTime(), 0, TALL, COLOUR, HEART * wider, GLOW * wider);
            buffers.endBatch();
            pose.popPose();
        }
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        blurred = 0;
        lights = List.of();
    }
}
