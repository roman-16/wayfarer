package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Unbreakable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class KnifeTipItem extends Item {
    private static final TagKey<EntityType<?>> DRAGONS = TagKey.create(Registries.ENTITY_TYPE, Wayfarer.id("dragons"));
    private static final double SPEED = -1.6;

    public KnifeTipItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.RARE).fireResistant().component(DataComponents.UNBREAKABLE, new Unbreakable(false)).attributes(strikes()));
    }

    private static ItemAttributeModifiers strikes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, Balance.get().knifeTip().damage() - 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, SPEED, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build();
    }

    @SubscribeEvent
    static void strikes(LivingIncomingDamageEvent event) {
        if (event.getEntity().getType().is(DRAGONS) && event.getSource().getDirectEntity() instanceof Player player && player.getMainHandItem().is(Things.KNIFE_TIP.get())) {
            event.setAmount(event.getAmount() * Balance.get().knifeTip().dragon());
        }
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.knife_tip.dragon").withStyle(ChatFormatting.GRAY));
    }
}
