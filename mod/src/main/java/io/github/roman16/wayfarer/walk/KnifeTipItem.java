package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class KnifeTipItem extends SpecialWeapon {
    private static final TagKey<EntityType<?>> DRAGONS = TagKey.create(Registries.ENTITY_TYPE, Wayfarer.id("dragons"));
    private static final double SPEED = -1.6;

    public KnifeTipItem(Properties properties) {
        super(properties.fireResistant(), Balance.get().knifeTip().damage(), SPEED);
    }

    @SubscribeEvent
    static void strikes(LivingIncomingDamageEvent event) {
        if (event.getEntity().getType().is(DRAGONS) && event.getSource().getDirectEntity() instanceof Player player && player.getMainHandItem().is(Things.KNIFE_TIP.get())) {
            event.setAmount(event.getAmount() * Balance.get().knifeTip().dragon());
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.knife_tip.dragon").withStyle(ChatFormatting.GRAY));
    }
}
