package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Things;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.trading.MerchantOffers;

public final class SealItem extends Item {
    private static final double CHEAPER = 0.25;

    public SealItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE));
    }

    public static void lower(Player player, MerchantOffers offers) {
        if (player.getInventory().contains(stack -> stack.is(Things.SEAL.get()))) {
            offers.forEach(offer -> offer.addToSpecialPriceDiff(-Math.max(1, Mth.floor(offer.getBaseCostA().getCount() * CHEAPER))));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.seal.trusted").withStyle(ChatFormatting.GRAY));
    }
}
