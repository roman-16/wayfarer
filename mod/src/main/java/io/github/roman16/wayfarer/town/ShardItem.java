package io.github.roman16.wayfarer.town;

import io.github.roman16.wayfarer.Things;
import java.util.stream.IntStream;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

public final class ShardItem extends Item {
    public ShardItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canFitInsideContainerItems(ItemStack stack) {
        return false;
    }

    public static boolean in(ItemStack stack) {
        if (stack.is(Things.SHARD_IN_HAND.get())) {
            return true;
        }
        IItemHandler inside = stack.isEmpty() ? null : stack.getCapability(Capabilities.ItemHandler.ITEM);
        return inside != null && IntStream.range(0, inside.getSlots()).anyMatch(slot -> inside.getStackInSlot(slot).is(Things.SHARD_IN_HAND.get()));
    }
}
