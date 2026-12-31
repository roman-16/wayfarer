package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

final class MaskLayer extends RenderLayer<Person, PlayerModel<Person>> {
    private static final float RAISED = -1.15f;
    private static final int CLOTHES = 8;
    private static final int SHEET = 32;
    private static final int SHIFT = 8;
    private static final int SNOUT = 12;
    private static final Map<Animal, ModelPart> MASKS = new EnumMap<>(Animal.class);

    enum Animal {
        FROG,
        JAGUAR,
        MONKEY,
        PARROT,
        SLOTH,
        TOUCAN;

        private ResourceLocation texture() {
            return Wayfarer.id("textures/entity/mask_" + name().toLowerCase(Locale.ROOT) + ".png");
        }
    }

    MaskLayer(RenderLayerParent<Person, PlayerModel<Person>> parent) {
        super(parent);
        for (Animal animal : Animal.values()) {
            MASKS.put(animal, mask(animal));
        }
    }

    private static CubeListBuilder box(int u, int v, float x, float y, float z, int wide, int high, int deep) {
        return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, wide, high, deep);
    }

    private static ModelPart mask(Animal animal) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartPose flat = PartPose.ZERO;
        root.addOrReplaceChild("plate", box(0, 0, -4.5f, -8.6f, -5.4f, 9, 9, 1), flat);
        switch (animal) {
            case FROG -> {
                root.addOrReplaceChild("left_eye", box(0, SNOUT, 1.5f, -10.6f, -6, 3, 3, 3), flat);
                root.addOrReplaceChild("right_eye", box(0, SNOUT, -4.5f, -10.6f, -6, 3, 3, 3), flat);
            }
            case JAGUAR -> {
                root.addOrReplaceChild("snout", box(0, SNOUT, -2, -3.8f, -7.4f, 4, 3, 2), flat);
                root.addOrReplaceChild("left_ear", box(14, SNOUT, 1.5f, -10.6f, -5.4f, 3, 2, 1), flat);
                root.addOrReplaceChild("right_ear", box(14, SNOUT, -4.5f, -10.6f, -5.4f, 3, 2, 1), flat);
            }
            case MONKEY -> {
                root.addOrReplaceChild("snout", box(0, SNOUT, -2.5f, -3.6f, -7.4f, 5, 3, 2), flat);
                root.addOrReplaceChild("left_ear", box(16, SNOUT, 4.5f, -6.6f, -5.4f, 2, 4, 1), flat);
                root.addOrReplaceChild("right_ear", box(16, SNOUT, -6.5f, -6.6f, -5.4f, 2, 4, 1), flat);
            }
            case PARROT -> {
                root.addOrReplaceChild("beak", box(0, SNOUT, -1.5f, -5.2f, -9.4f, 3, 4, 4), flat);
                root.addOrReplaceChild("tip", box(15, SNOUT, -1.5f, -1.2f, -9.4f, 3, 2, 1), flat);
            }
            case SLOTH -> root.addOrReplaceChild("nose", box(0, SNOUT, -1.5f, -4.6f, -6.4f, 3, 2, 1), flat);
            case TOUCAN -> root.addOrReplaceChild("beak", box(0, SNOUT, -1.5f, -4.8f, -13.4f, 3, 3, 8), flat);
        }
        return LayerDefinition.create(mesh, SHEET, SHEET).bakeRoot();
    }

    private static Animal animal(Person person) {
        return switch (person.who()) {
            case FROG -> Animal.FROG;
            case OLD_SLOTH -> Animal.SLOTH;
            case ROPE_CHILD -> Animal.MONKEY;
            default -> Animal.values()[Math.floorMod(person.getUUID().hashCode() >> SHIFT, Animal.values().length)];
        };
    }

    static String skin(Person person) {
        return person.who() == Person.Who.WATCHER ? "watcher_" + (1 + Math.floorMod(person.getUUID().hashCode(), CLOTHES)) : person.who().id();
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, Person person, float swing, float swung, float partial, float age, float yaw, float pitch) {
        if (!person.who().masked()) {
            return;
        }
        Animal animal = animal(person);
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        if (person.who() != Person.Who.WATCHER) {
            pose.translate(0, -0.25f, 0);
            pose.mulPose(Axis.XP.rotation(RAISED));
            pose.translate(0, 0.25f, 0);
        }
        MASKS.get(animal).render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(animal.texture())), light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
