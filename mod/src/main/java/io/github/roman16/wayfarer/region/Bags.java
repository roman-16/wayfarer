package io.github.roman16.wayfarer.region;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

public final class Bags {
    private Bags() {}

    public static boolean takes(Player player, Item item) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item)) {
                stack.shrink(1);
                return true;
            }
            IItemHandler inside = stack.isEmpty() ? null : stack.getCapability(Capabilities.ItemHandler.ITEM);
            for (int pocket = 0; inside != null && pocket < inside.getSlots(); pocket++) {
                if (inside.getStackInSlot(pocket).is(item)) {
                    inside.extractItem(pocket, 1, false);
                    return true;
                }
            }
        }
        return false;
    }
}
