package io.github.roman16.wayfarer.gift;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.gift.Motions.Motion;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Sliding {
    private static final AttributeModifier STEPS = new AttributeModifier(Wayfarer.id("slides"), 0.5, AttributeModifier.Operation.ADD_VALUE);

    private Sliding() {}

    public static boolean slippery(BlockState state) {
        return icy(state) || state.is(BlockTags.SNOW) || state.getBlock() instanceof SnowLayerBlock || state.getOptionalValue(BlockStateProperties.SNOWY).orElse(false);
    }

    public static boolean icy(BlockState state) {
        return state.is(BlockTags.ICE);
    }

    public static BlockState under(Player player) {
        BlockState feet = player.level().getBlockState(player.blockPosition());
        return slippery(feet) ? feet : player.level().getBlockState(player.getOnPos());
    }

    public static boolean may(Player player, boolean gift) {
        return gift && !player.isInWater() && !player.isInLava() && !player.isPassenger() && !player.isFallFlying() && !player.getAbilities().flying && !player.isSpectator() && !player.isSleeping();
    }

    public static void sits(Player player, boolean now) {
        AttributeInstance steps = player.getAttribute(Attributes.STEP_HEIGHT);
        if (now) {
            player.setForcedPose(Pose.CROUCHING);
            steps.addOrUpdateTransientModifier(STEPS);
        } else {
            player.setForcedPose(null);
            steps.removeModifier(STEPS.id());
        }
    }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && Motions.does(player, Motion.SLIDES) && !may(player, player.isAlive())) {
            Motions.set(player, Motion.SLIDES, false);
        }
    }

    @SubscribeEvent
    static void lands(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Motions.does(player, Motion.SLIDES) && slippery(under(player))) {
            event.setDamageMultiplier(0);
        }
    }
}
