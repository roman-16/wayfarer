package io.github.roman16.wayfarer.town;

import com.mojang.logging.LogUtils;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.slf4j.Logger;

final class Tents {
    private static final String DOOR = "nomadictents.tileentity.TentDoorBlockEntity";
    private static final Logger LOGGER = LogUtils.getLogger();

    private Tents() {}

    static Optional<ItemStack> packed(BlockEntity door) {
        if (!door.getClass().getName().equals(DOOR)) {
            return Optional.empty();
        }
        try {
            Object tent = door.getClass().getMethod("getTent").invoke(door);
            return Optional.of((ItemStack) tent.getClass().getMethod("asItem").invoke(tent));
        } catch (ReflectiveOperationException | RuntimeException exception) {
            LOGGER.error("packing a tent failed: Nomadic Tents did not hand it over", exception);
            return Optional.empty();
        }
    }
}
