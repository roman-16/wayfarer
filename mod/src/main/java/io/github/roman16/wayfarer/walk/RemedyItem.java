package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

public final class RemedyItem extends Item {
    private static final int DRINKS_TICKS = 32;
    private static final int MOST = 16;

    public RemedyItem(Properties properties) {
        super(properties.stacksTo(MOST).rarity(Rarity.UNCOMMON));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity drinks) {
        if (!level.isClientSide()) {
            drinks.heal(Balance.get().fever().heals());
            drinks.getActiveEffects().stream().map(MobEffectInstance::getEffect).filter(effect -> effect.value().getCategory() == MobEffectCategory.HARMFUL).toList().forEach(drinks::removeEffect);
            drinks.clearFire();
        }
        stack.consume(1, drinks);
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity drinks) {
        return DRINKS_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.remedy.made").withStyle(ChatFormatting.GRAY));
    }
}
