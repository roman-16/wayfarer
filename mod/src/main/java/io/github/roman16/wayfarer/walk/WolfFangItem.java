package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class WolfFangItem extends SpecialWeapon {
    private static final int OPEN_AGAIN = 10;
    private static final int OPENS = 4;

    public WolfFangItem(Properties properties) {
        super(properties, Balance.get().wolf().fangDamage(), 0);
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        target.invulnerableTime = Math.min(target.invulnerableTime, OPEN_AGAIN + OPENS);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.wolf_fang.fast").withStyle(ChatFormatting.GRAY));
    }
}
