package io.github.roman16.wayfarer.walk;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.EventHooks;

public final class HerBowItem extends BowItem {
    public static final int FULL_TICKS = 50;
    private static final float FASTEST = 5;
    private static final int THROUGH = 4;

    public HerBowItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE).component(DataComponents.UNBREAKABLE, new Unbreakable(false)));
    }

    public static float drawn(int ticks) {
        return Math.min(1, ticks / (float) FULL_TICKS);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity holder, int left) {
        if (!(holder instanceof Player player)) {
            return;
        }
        ItemStack ammunition = player.getProjectile(stack);
        if (ammunition.isEmpty()) {
            return;
        }
        int ticks = EventHooks.onArrowLoose(stack, level, player, getUseDuration(stack, holder) - left, true);
        float drawn = drawn(ticks);
        if (ticks < 0 || drawn < 0.1f) {
            return;
        }
        List<ItemStack> arrows = draw(stack, ammunition, player);
        if (level instanceof ServerLevel server && !arrows.isEmpty()) {
            shoot(server, player, player.getUsedItemHand(), stack, arrows, drawn * FASTEST, 1 - drawn, drawn == 1, null);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1, 1 / (level.getRandom().nextFloat() * 0.4f + 1.2f) + drawn * 0.3f);
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    @Override
    protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float velocity, float inaccuracy, float angle, LivingEntity target) {
        super.shootProjectile(shooter, projectile, index, velocity, inaccuracy, angle, target);
        if (projectile instanceof AbstractArrow arrow) {
            ((Piercing) arrow).wayfarer$pierce((byte) Math.round(velocity / FASTEST * THROUGH));
            arrow.setBaseDamage(arrow.getBaseDamage() * 3 / FASTEST * (1 + velocity / FASTEST / 2));
        }
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        return SpecialWeapon.ENCHANTS_LIKE_IRON;
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return SpecialWeapon.takes(Items.BOW, enchantment);
    }

    @Override
    public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
        return supportsEnchantment(stack, enchantment) && new ItemStack(Items.BOW).isPrimaryItemFor(enchantment);
    }

    public interface Piercing {
        void wayfarer$pierce(byte through);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.her_bow.longer").withStyle(ChatFormatting.GRAY));
    }
}
