package io.github.roman16.wayfarer.client;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.walk.DragonMaskItem;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
final class MaskRoar {
    private MaskRoar() {}

    @SubscribeEvent
    static void use(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND || minecraft.player == null || !DragonMaskItem.ready(minecraft.player)) {
            return;
        }
        if (!answers(minecraft)) {
            PacketDistributor.sendToServer(new DragonMaskItem.Roar());
            minecraft.player.swing(InteractionHand.MAIN_HAND);
        }
    }

    private static boolean answers(Minecraft minecraft) {
        if (minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockState state = minecraft.level.getBlockState(hit.getBlockPos());
            return state.getBlock() instanceof EntityBlock || state.getMenuProvider(minecraft.level, hit.getBlockPos()) != null || state.is(BlockTags.DOORS) || state.is(BlockTags.TRAPDOORS) || state.is(BlockTags.FENCE_GATES)
                    || state.is(BlockTags.BUTTONS) || state.is(Blocks.LEVER) || state.is(BlockTags.BEDS);
        }
        return minecraft.hitResult instanceof EntityHitResult hit && !(hit.getEntity() instanceof Enemy);
    }
}
