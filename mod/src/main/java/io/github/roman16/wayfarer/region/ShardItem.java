package io.github.roman16.wayfarer.region;

import java.util.stream.IntStream;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.property.Properties;
import net.neoforged.neoforge.items.IItemHandler;

public final class ShardItem extends Item {
    public ShardItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canFitInsideContainerItems(ItemStack stack) {
        return false;
    }

    public boolean in(ItemStack stack) {
        if (stack.is(this)) {
            return true;
        }
        IItemHandler inside = stack.isEmpty() ? null : stack.getCapability(Capabilities.ItemHandler.ITEM);
        return inside != null && IntStream.range(0, inside.getSlots()).anyMatch(slot -> inside.getStackInSlot(slot).is(this));
    }
}
