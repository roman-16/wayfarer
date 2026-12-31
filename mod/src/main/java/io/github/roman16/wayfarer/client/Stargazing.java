package io.github.roman16.wayfarer.client;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.mountain.Library;
import io.github.roman16.wayfarer.mountain.Mountains;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
public final class Stargazing {
    private static final ResourceLocation SCOPE = ResourceLocation.withDefaultNamespace("textures/misc/spyglass_scope.png");
    private static final String FOOD_BAR = "appleskin";
    private static final double LEAVES_BLOCKS = 5;
    private static final double SLOWER = 0.35;
    private static final float NEARER = 0.2f;
    private static final int BLACK = 0xFF000000;
    private static final int HOLDS_TICKS = 8;
    private static int looked;
    private static Marker eye;

    private Stargazing() {}

    @SubscribeEvent
    static void look(PlayerInteractEvent.RightClickBlock event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!event.getLevel().isClientSide() || eye != null || event.getHand() != InteractionHand.MAIN_HAND || !event.getLevel().getBlockState(event.getPos()).is(Things.TELESCOPE.get())) {
            return;
        }
        Mountains.known().peak().filter(peak -> event.getPos().closerThan(peak.base(), LEAVES_BLOCKS * 4)).ifPresent(peak -> {
            Vec3 lens = Library.lens(peak);
            eye = new Marker(EntityType.MARKER, minecraft.level);
            eye.setPos(lens);
            eye.setOldPosAndRot();
            minecraft.player.setYRot(peak.front().toYRot());
            minecraft.player.setXRot(0);
            minecraft.setCameraEntity(eye);
            looked = 0;
        });
    }

    private static void leave() {
        eye = null;
        Minecraft.getInstance().setCameraEntity(Minecraft.getInstance().player);
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (eye == null) {
            return;
        }
        looked++;
        if (minecraft.player == null || minecraft.level != eye.level() || !minecraft.player.isAlive() || minecraft.player.hurtTime > 0 || minecraft.options.keyShift.isDown() || looked > HOLDS_TICKS && minecraft.options.keyUse.isDown()) {
            leave();
        }
    }

    @SubscribeEvent
    static void angles(ViewportEvent.ComputeCameraAngles event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (eye != null && player != null) {
            event.setYaw(player.getYRot());
            event.setPitch(player.getXRot());
        }
    }

    @SubscribeEvent
    static void hand(RenderHandEvent event) {
        if (eye != null) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void zoom(ViewportEvent.ComputeFov event) {
        if (eye != null && event.usedConfiguredFov()) {
            event.setFOV(event.getFOV() * NEARER);
        }
    }

    @SubscribeEvent
    static void slows(CalculatePlayerTurnEvent event) {
        if (eye != null) {
            event.setMouseSensitivity(event.getMouseSensitivity() * SLOWER);
        }
    }

    @SubscribeEvent
    static void bars(RenderGuiLayerEvent.Pre event) {
        if (eye != null && (event.getName().getNamespace().equals(FOOD_BAR) || event.getName().equals(VanillaGuiLayers.EXPERIENCE_BAR) || event.getName().equals(VanillaGuiLayers.EXPERIENCE_LEVEL))) {
            event.setCanceled(true);
        }
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        if (eye == null) {
            return;
        }
        int size = Math.min(graphics.guiWidth(), graphics.guiHeight());
        int left = (graphics.guiWidth() - size) / 2;
        int top = (graphics.guiHeight() - size) / 2;
        RenderSystem.enableBlend();
        graphics.blit(SCOPE, left, top, -90, 0, 0, size, size, size, size);
        RenderSystem.disableBlend();
        graphics.fill(0, 0, left, graphics.guiHeight(), -90, BLACK);
        graphics.fill(left + size, 0, graphics.guiWidth(), graphics.guiHeight(), -90, BLACK);
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        eye = null;
    }
}
