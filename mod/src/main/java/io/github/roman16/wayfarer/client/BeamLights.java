package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.castle.Castle;
import io.github.roman16.wayfarer.trip.Beams;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
public final class BeamLights {
    private static final String FAR_VIEW = "distanthorizons";
    private static final float GLOW = 0.75f;
    private static final float HEART = 0.45f;
    private static final double FOLLOWS = 0.15;
    private static final int JUMPS_BLOCKS = 16;
    private static final int NEAR_TOP = 1024;
    private static final int WALLS_BLOCKS = 48;
    private static final Map<String, Vec3> feet = new HashMap<>();
    private static List<Beams.Beam> beams = List.of();

    private BeamLights() {}

    public static void show(List<Beams.Beam> shown) {
        beams = shown;
        feet.keySet().retainAll(shown.stream().map(Beams.Beam::id).toList());
    }

    private static Vec3 foot(Beams.Beam beam) {
        return feet.getOrDefault(beam.id(), Vec3.atLowerCornerOf(beam.at()));
    }

    private static void follow(Beams.Beam beam) {
        Vec3 to = Vec3.atLowerCornerOf(beam.at());
        Vec3 from = foot(beam);
        feet.put(beam.id(), from.closerThan(to, JUMPS_BLOCKS) ? from.lerp(to, FOLLOWS) : to);
    }

    private static boolean throughWalls(Minecraft minecraft, Vec3 eye, Beams.Beam beam) {
        return beam.id().equals(Castle.ID) && away(eye, beam) < WALLS_BLOCKS && !minecraft.level.canSeeSky(BlockPos.containing(eye));
    }

    private static double away(Vec3 eye, Beams.Beam beam) {
        return Math.hypot(beam.at().getX() + 0.5 - eye.x, beam.at().getZ() + 0.5 - eye.z);
    }

    private static boolean stands(Minecraft minecraft) {
        return minecraft.level != null && minecraft.level.dimension() == Level.OVERWORLD;
    }

    private static FarBeams.Box far(Minecraft minecraft, Vec3 eye, Beams.Beam beam, float strength) {
        Balance.Beam balance = Balance.get().beam();
        double away = away(eye, beam);
        double haze = Mth.lerp(minecraft.level.getRainLevel(1), Graphics.shaded() ? balance.hazeBlocks() : balance.hazeBlocksUnshaded(), balance.rainBlocks());
        double scale = Math.min(1, haze / away);
        double x = eye.x + (beam.at().getX() + 0.5 - eye.x) * scale;
        double z = eye.z + (beam.at().getZ() + 0.5 - eye.z) * scale;
        double foot = eye.y + (beam.at().getY() - eye.y) * scale;
        double half = Math.max(HEART, away * scale / balance.thin());
        return new FarBeams.Box(new AABB(x - half, foot, z - half, x + half, foot + balance.top() * strength * strength, z + half), beam.colour());
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        beams.forEach(BeamLights::follow);
        if (!ModList.get().isLoaded(FAR_VIEW)) {
            return;
        }
        if (!stands(minecraft)) {
            FarBeams.forget();
            return;
        }
        float strength = Beams.strength(minecraft.level, FestivalNight.outside(minecraft.level), minecraft.player != null && Beams.glass(minecraft.player));
        Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition();
        List<FarBeams.Box> boxes = new ArrayList<>();
        for (Beams.Beam beam : beams) {
            if (strength > 0 && away(eye, beam) > Balance.get().beam().nearBlocks()) {
                boxes.add(far(minecraft, eye, beam, strength));
            }
        }
        FarBeams.draw(minecraft.level, boxes);
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || !stands(minecraft)) {
            return;
        }
        float strength = Beams.strength(minecraft.level, FestivalNight.outside(minecraft.level), minecraft.player != null && Beams.glass(minecraft.player));
        Vec3 eye = event.getCamera().getPosition();
        for (Beams.Beam beam : beams) {
            if (strength <= 0 || away(eye, beam) > Balance.get().beam().nearBlocks()) {
                continue;
            }
            PoseStack pose = event.getPoseStack();
            pose.pushPose();
            Vec3 foot = foot(beam).subtract(eye);
            pose.translate(foot.x, foot.y, foot.z);
            MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
            shine(minecraft, event, pose, buffers, beam, strength);
            buffers.endBatch();
            if (throughWalls(minecraft, eye, beam)) {
                shine(minecraft, event, pose, type -> buffers.getBuffer(ThroughWalls.BEAM), beam, strength);
                buffers.endBatch();
            }
            pose.popPose();
        }
    }

    private static void shine(Minecraft minecraft, RenderLevelStageEvent event, PoseStack pose, MultiBufferSource buffers, Beams.Beam beam, float strength) {
        BeaconRenderer.renderBeaconBeam(pose, buffers, BeaconRenderer.BEAM_LOCATION, event.getPartialTick().getGameTimeDeltaPartialTick(true), 1, minecraft.level.getGameTime(), 1, Math.max(1, (int) (NEAR_TOP * strength * strength)), 0xFF000000 | beam.colour(), HEART, GLOW);
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        beams = List.of();
        feet.clear();
    }
}
