package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Things;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Unbreakable;

public final class RidersCoatItem extends ArmorItem {
    public RidersCoatItem(Properties properties) {
        super(Things.RIDERS_CLOTH, Type.CHESTPLATE, properties.stacksTo(1).rarity(Rarity.RARE).component(DataComponents.UNBREAKABLE, new Unbreakable(false)));
    }

    public static boolean worn(LivingEntity by) {
        return by.getItemBySlot(EquipmentSlot.CHEST).is(Things.RIDERS_COAT.get());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.riders_coat.past").withStyle(ChatFormatting.GRAY));
    }
}
