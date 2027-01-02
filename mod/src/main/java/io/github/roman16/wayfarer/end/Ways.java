package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.walk.Hook;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;

final class Ways {
    static final String ARROW = "arrow";
    static final String HAMMER = "hammer";
    static final String HARPOON = "harpoon";
    static final String JUMP = "jump";
    static final String THROWN = "thrown";
    static final String WATER = "water";

    private static final Map<Item, String> OWN = Map.of(Things.GIANTS_HAMMER.get(), HAMMER, Things.HARPOON.get(), HARPOON, Things.KNIFE_TIP.get(), "knife", Things.LONGSWORD.get(), "longsword", Things.OLD_LANCE.get(), "lance", Things.SHORT_BLADE.get(), "blades", Things.WOLF_FANG.get(), "fang");

    private Ways() {}

    static List<String> of(DamageSource source, Player player) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof Hook) {
            return List.of(HARPOON);
        }
        if (direct instanceof ThrownTrident) {
            return List.of("trident");
        }
        if (direct instanceof AbstractArrow) {
            return List.of(ARROW);
        }
        if (source.is(DamageTypeTags.IS_EXPLOSION) || direct instanceof FireworkRocketEntity) {
            return List.of("blast");
        }
        if (direct != null && direct != player) {
            return List.of(THROWN);
        }
        List<String> ways = new ArrayList<>();
        ways.add(held(player.getMainHandItem()));
        if (player.isPassenger()) {
            ways.add("mounted");
        } else if (player.fallDistance > 0 && !player.onGround() && !player.isInWater()) {
            ways.add(JUMP);
        } else if (player.isSprinting()) {
            ways.add("run");
        }
        return ways;
    }

    private static String held(ItemStack stack) {
        if (OWN.containsKey(stack.getItem())) {
            return OWN.get(stack.getItem());
        }
        if (stack.isEmpty()) {
            return "fist";
        }
        if (stack.is(ItemTags.SWORDS)) {
            return "sword";
        }
        if (stack.is(ItemTags.AXES)) {
            return "axe";
        }
        if (stack.is(ItemTags.PICKAXES)) {
            return "pickaxe";
        }
        if (stack.is(ItemTags.SHOVELS)) {
            return "shovel";
        }
        if (stack.is(ItemTags.HOES)) {
            return "hoe";
        }
        if (stack.getItem() instanceof MaceItem) {
            return "mace";
        }
        return stack.is(Items.TRIDENT) ? "trident" : "thing";
    }
}
