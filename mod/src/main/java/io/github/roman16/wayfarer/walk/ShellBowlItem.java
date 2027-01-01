package io.github.roman16.wayfarer.walk;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.property.Properties;

public final class ShellBowlItem extends Item {
    private static final float FILLS = 0.6f;
    private static final int FEEDS = 6;

    public ShellBowlItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE).food(new FoodProperties.Builder().nutrition(FEEDS).saturationModifier(FILLS).build()));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eats) {
        eats.eat(level, stack.copy());
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.shell_bowl.warm").withStyle(ChatFormatting.GRAY));
    }
}
