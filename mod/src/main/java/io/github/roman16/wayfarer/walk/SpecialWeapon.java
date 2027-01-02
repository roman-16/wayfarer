package io.github.roman16.wayfarer.walk;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

public abstract class SpecialWeapon extends Item {
    static final int ENCHANTS_LIKE_IRON = 14;

    protected SpecialWeapon(Properties properties, double damage, double speed) {
        this(properties, strikes(damage, speed).build());
    }

    SpecialWeapon(Properties properties, ItemAttributeModifiers strikes) {
        super(properties.stacksTo(1).rarity(Rarity.RARE).component(DataComponents.UNBREAKABLE, new Unbreakable(false)).attributes(strikes));
    }

    static ItemAttributeModifiers.Builder strikes(double damage, double speed) {
        return ItemAttributeModifiers.builder().add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, damage - 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, speed, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
    }

    public static boolean drawnBy(Player player) {
        Item held = player.getMainHandItem().getItem();
        return held instanceof SpecialWeapon || held instanceof SwordItem || held instanceof AxeItem || held instanceof MaceItem || held instanceof TridentItem;
    }

    static boolean takes(Item model, Holder<Enchantment> enchantment) {
        return !enchantment.is(Enchantments.MENDING) && !enchantment.is(Enchantments.UNBREAKING) && new ItemStack(model).supportsEnchantment(enchantment);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return true;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        return ENCHANTS_LIKE_IRON;
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return !enchantment.is(Enchantments.SWEEPING_EDGE) && takes(Items.IRON_SWORD, enchantment);
    }

    @Override
    public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
        return supportsEnchantment(stack, enchantment) && new ItemStack(Items.IRON_SWORD).isPrimaryItemFor(enchantment);
    }
}
