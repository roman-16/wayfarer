package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.walk.LostHorse;
import net.minecraft.client.model.HorseModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.AbstractHorseRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.HorseArmorLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.horse.Horse;

final class LostHorseRenderer extends AbstractHorseRenderer<Horse, HorseModel<Horse>> {
    private static final ResourceLocation SKIN = Wayfarer.id("textures/entity/lost_horse.png");
    private static final float SCALE = 1.15f;
    private static final int PALE_LIGHT = 12;

    LostHorseRenderer(EntityRendererProvider.Context context) {
        super(context, new Shape(LayerDefinition.create(HorseModel.createBodyMesh(CubeDeformation.NONE), 64, 64).bakeRoot()), SCALE);
        addLayer(new HorseArmorLayer(this, context.getModelSet()));
    }

    @Override
    public ResourceLocation getTextureLocation(Horse horse) {
        return SKIN;
    }

    @Override
    protected int getBlockLightLevel(Horse horse, BlockPos at) {
        int light = super.getBlockLightLevel(horse, at);
        return horse instanceof LostHorse lost && lost.mood() != LostHorse.Mood.TAME ? Math.max(light, PALE_LIGHT) : light;
    }

    static final class Shape extends HorseModel<Horse> {
        private static final float LIES = 10;

        private final ModelPart[] front;
        private final ModelPart[] hind;

        Shape(ModelPart root) {
            super(root);
            this.front = new ModelPart[] {root.getChild("left_front_leg"), root.getChild("right_front_leg")};
            this.hind = new ModelPart[] {root.getChild("left_hind_leg"), root.getChild("right_hind_leg")};
        }

        @Override
        public void setupAnim(Horse horse, float swing, float swung, float age, float yaw, float pitch) {
            super.setupAnim(horse, swing, swung, age, yaw, pitch);
            if (!(horse instanceof LostHorse lost) || lost.mood() != LostHorse.Mood.RESTS) {
                return;
            }
            float breath = Mth.sin(age * 0.06f) * 0.3f;
            body.y += LIES + breath * 0.5f;
            headParts.y += LIES + 1 + breath;
            headParts.xRot = 1.05f + breath * 0.03f;
            for (int each = 0; each < 2; each++) {
                float side = each == 0 ? 1 : -1;
                front[each].y = 21.5f;
                front[each].z -= 1;
                front[each].xRot = -1.5f;
                front[each].yRot = -0.25f * side;
                hind[each].y = 21.5f;
                hind[each].z -= 3;
                hind[each].xRot = -1.45f;
                hind[each].yRot = -0.45f * side;
            }
        }

        @Override
        public void prepareMobModel(Horse horse, float swing, float swung, float partial) {
            for (int each = 0; each < 2; each++) {
                front[each].yRot = 0;
                hind[each].yRot = 0;
                hind[each].y = 14;
                hind[each].z = 7;
            }
            super.prepareMobModel(horse, swing, swung, partial);
        }
    }
}
