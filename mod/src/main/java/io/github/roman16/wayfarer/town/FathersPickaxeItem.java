package io.github.roman16.wayfarer.town;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class FathersPickaxeItem extends PickaxeItem {
    private static final float DAMAGE = 1;
    private static final float SPEED = -2.8f;
    private static boolean digging;

    public FathersPickaxeItem(Item.Properties properties) {
        super(Tiers.DIAMOND, properties.rarity(Rarity.RARE).attributes(PickaxeItem.createAttributes(Tiers.DIAMOND, DAMAGE, SPEED)));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.fathers_pickaxe.digs").withStyle(ChatFormatting.GRAY));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void dig(BlockEvent.BreakEvent event) {
        if (digging || !(event.getPlayer() instanceof ServerPlayer player) || player.isShiftKeyDown() || !player.getMainHandItem().is(Things.FATHERS_PICKAXE.get())) {
            return;
        }
        BlockPos first = event.getPos();
        BlockPos second = first.getY() == player.getBlockY() ? first.above() : first.below();
        BlockState state = player.level().getBlockState(second);
        float hardness = state.getDestroySpeed(player.level(), second);
        boolean diggable = player.getMainHandItem().isCorrectToolForDrops(state) && hardness >= 0 && hardness <= event.getState().getDestroySpeed(player.level(), first) * 2 && !state.hasBlockEntity();
        if (diggable && player.getMainHandItem().isCorrectToolForDrops(event.getState())) {
            digging = true;
            try {
                player.gameMode.destroyBlock(second);
            } finally {
                digging = false;
            }
        }
    }
}
