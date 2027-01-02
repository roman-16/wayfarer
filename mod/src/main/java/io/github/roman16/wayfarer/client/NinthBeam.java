package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.roman16.wayfarer.Balance;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

final class NinthBeam {
    static final int PART = 2;
    private static final double RISES = 0.04;
    private static final double SPREAD = 0.11;
    private static final float GLOW = 0.2f;
    private static final float HEART = 0.14f;

    private NinthBeam() {}

    private static List<Integer> colours() {
        Balance.Beam beam = Balance.get().beam();
        return List.of(beam.forestColour(), beam.castleColour(), beam.desertColour(), beam.coastColour(), beam.burnedTownColour(), beam.mountainsColour(), beam.jungleColour(), beam.snowColour());
    }

    static int colour(double up, double time) {
        List<Integer> colours = colours();
        double along = Mth.positiveModulo(up * SPREAD - time * RISES, colours.size());
        int from = (int) along;
        return 0xFF000000 | FastColor.ARGB32.lerp((float) Mth.smoothstep(along - from), colours.get(from), colours.get((from + 1) % colours.size()));
    }

    static void shine(PoseStack pose, MultiBufferSource buffers, float partial, long time, int top) {
        for (int up = 0; up < top; up += PART) {
            BeaconRenderer.renderBeaconBeam(pose, buffers, BeaconRenderer.BEAM_LOCATION, partial, 1, time, up, Math.min(PART, top - up), colour(up, time + partial), HEART, GLOW);
        }
    }
}
