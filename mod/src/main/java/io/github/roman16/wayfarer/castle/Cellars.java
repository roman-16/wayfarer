package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.trip.Sketch.Frame;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class Cellars {
    private static final Item[] HELMETS = {Items.IRON_HELMET, Items.CHAINMAIL_HELMET, Items.LEATHER_HELMET, Items.GOLDEN_HELMET};

    private Cellars() {}

    static void stock(ServerLevel level, Frame town) {
        put(level, Keep.helmets(town), HELMETS);
        put(level, House.of(House.Use.INN).frame(town).at(4, 5, -3), Items.BREAD, Items.APPLE, Items.CANDLE);
    }

    private static void put(ServerLevel level, BlockPos at, Item... things) {
        if (level.getBlockEntity(at) instanceof Container chest) {
            for (int each = 0; each < things.length; each++) {
                chest.setItem(each * 2 + 10, new ItemStack(things[each], things[each].getDefaultMaxStackSize() > 1 ? 4 : 1));
            }
        }
    }
}
