package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import org.lwjgl.opengl.GL11;

final class ThroughWalls extends RenderType {
    private static final int BUFFER = 1536;
    static final RenderType BEAM = create("wayfarer_beam_through_walls", DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, BUFFER, false, true, CompositeState.builder().setShaderState(RENDERTYPE_BEACON_BEAM_SHADER)
            .setTextureState(new TextureStateShard(BeaconRenderer.BEAM_LOCATION, false, false)).setTransparencyState(TRANSLUCENT_TRANSPARENCY).setDepthTestState(new DepthTestStateShard("behind", GL11.GL_GREATER)).setWriteMaskState(COLOR_WRITE).createCompositeState(false));

    private ThroughWalls(String name, VertexFormat format, VertexFormat.Mode mode, int buffer, boolean crumbles, boolean sorts, Runnable before, Runnable after) {
        super(name, format, mode, buffer, crumbles, sorts, before, after);
    }
}
