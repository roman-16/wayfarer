package io.github.roman16.wayfarer.client;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.rendering.EDhApiBlockMaterial;
import com.seibel.distanthorizons.api.interfaces.render.IDhApiCustomRenderRegister;
import com.seibel.distanthorizons.api.interfaces.render.IDhApiRenderableBoxGroup;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.objects.math.DhApiVec3d;
import com.seibel.distanthorizons.api.objects.render.DhApiRenderableBox;
import com.seibel.distanthorizons.api.objects.render.DhApiRenderableBoxGroupShading;
import io.github.roman16.wayfarer.Wayfarer;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.AABB;

final class FarBeams {
    private static final int BRIGHT = 15;
    private static final List<Hung> groups = new ArrayList<>();
    private static ClientLevel known;

    private FarBeams() {}

    private record Hung(IDhApiCustomRenderRegister register, IDhApiRenderableBoxGroup group) {}

    record Box(AABB bounds, int colour) {}

    static void draw(ClientLevel level, List<Box> boxes) {
        if (known != level) {
            forget();
        }
        if (known == null && !find(level)) {
            return;
        }
        List<DhApiRenderableBox> drawn = boxes.stream().map(FarBeams::box).toList();
        groups.forEach(hung -> fill(hung.group(), drawn));
    }

    static void forget() {
        groups.forEach(hung -> {
            fill(hung.group(), List.of());
            hung.register().remove(hung.group().getId());
        });
        groups.clear();
        known = null;
    }

    private static void fill(IDhApiRenderableBoxGroup group, List<DhApiRenderableBox> boxes) {
        if (group.isEmpty() && boxes.isEmpty()) {
            return;
        }
        group.clear();
        group.addAll(boxes);
        group.triggerBoxChange();
    }

    private static DhApiRenderableBox box(Box box) {
        AABB bounds = box.bounds();
        return new DhApiRenderableBox(new DhApiVec3d(bounds.minX, bounds.minY, bounds.minZ), new DhApiVec3d(bounds.maxX, bounds.maxY, bounds.maxZ), new Color(box.colour()),
                EDhApiBlockMaterial.ILLUMINATED);
    }

    private static boolean find(ClientLevel level) {
        if (DhApi.Delayed.worldProxy == null || !DhApi.Delayed.worldProxy.worldLoaded()) {
            return false;
        }
        for (IDhApiLevelWrapper wrapper : DhApi.Delayed.worldProxy.getAllLoadedLevelWrappers()) {
            if (wrapper.getRenderRegister() == null || !wrapper.getDimensionName().equals(level.dimension().location().toString())) {
                continue;
            }
            IDhApiRenderableBoxGroup group = DhApi.Delayed.customRenderObjectFactory.createAbsolutePositionedGroup(Wayfarer.MODID + ":beams", new ArrayList<>());
            group.setBlockLight(BRIGHT);
            group.setSkyLight(BRIGHT);
            group.setSsaoEnabled(false);
            group.setShading(DhApiRenderableBoxGroupShading.getUnshaded());
            wrapper.getRenderRegister().add(group);
            groups.add(new Hung(wrapper.getRenderRegister(), group));
        }
        if (!groups.isEmpty()) {
            known = level;
        }
        return !groups.isEmpty();
    }
}
