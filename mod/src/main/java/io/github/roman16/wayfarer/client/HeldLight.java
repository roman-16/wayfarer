package io.github.roman16.wayfarer.client;

import com.mojang.logging.LogUtils;
import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Region;
import io.github.roman16.wayfarer.region.ShardItem;
import io.github.roman16.wayfarer.town.Flames;
import io.github.roman16.wayfarer.town.Forest;
import io.github.roman16.wayfarer.town.Town;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
public final class HeldLight {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String MOD = "lambdynlights";
    private static String mode = "";
    private static boolean shaded;

    private HeldLight() {}

    public static int of(LivingEntity holder, ItemStack stack, int usual) {
        if (stack.is(Things.DIGGERS_LAMP_ITEM.get())) {
            return lamp(holder);
        }
        if (stack.getItem() instanceof ShardItem) {
            return Balance.get().town().shardLight();
        }
        return stack.is(Flames.ITEMS) && Flames.cold(holder) ? 0 : usual;
    }

    public static int shaded(LivingEntity holder, ItemStack stack, int usual) {
        int light = of(holder, stack, usual);
        boolean ours = stack.is(Things.DIGGERS_LAMP_ITEM.get()) || stack.getItem() instanceof ShardItem;
        return ours && light > 0 ? light + Balance.get().town().shadedLightMore() : light;
    }

    static int lamp(Entity holder) {
        Forest.Seen seen = Forest.known();
        boolean burns = holder.level().dimension() == Level.OVERWORLD && seen.shard() != Region.Shard.TAKEN;
        return burns ? seen.site().map(site -> Town.glow(site, holder.blockPosition())).orElse(0) : 0;
    }

    public static int gift(Entity entity, int usual) {
        return entity == Minecraft.getInstance().player && Forest.known().gift() ? Math.max(usual, Balance.get().town().giftLight()) : usual;
    }

    public static int shadedGift(int usual) {
        return Forest.known().gift() ? Math.max(usual, Balance.get().town().giftLight() + Balance.get().town().shadedLightMore()) : usual;
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (mode.isEmpty() || Graphics.shaded() != shaded) {
            follow();
        }
    }

    @SubscribeEvent
    static void closing(ScreenEvent.Closing event) {
        follow();
    }

    private static void follow() {
        if (!ModList.get().isLoaded(MOD)) {
            return;
        }
        shaded = Graphics.shaded();
        String wanted = Graphics.heldLight();
        if (!wanted.equals(mode)) {
            set(wanted);
            mode = wanted;
        }
    }

    private static void set(String wanted) {
        try {
            Class<?> lights = Class.forName("dev.lambdaurora.lambdynlights.LambDynLights");
            Class<?> modes = Class.forName("dev.lambdaurora.lambdynlights.DynamicLightsMode");
            Object config = lights.getField("config").get(lights.getMethod("get").invoke(null));
            Object value = ((Optional<?>) modes.getMethod("byId", String.class).invoke(null, wanted)).orElseThrow();
            config.getClass().getMethod("setDynamicLightsMode", modes).invoke(config, value);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            LOGGER.error("held light failed: LambDynamicLights refused the mode {}", wanted, exception);
        }
    }
}
