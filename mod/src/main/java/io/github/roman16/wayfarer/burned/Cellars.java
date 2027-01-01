package io.github.roman16.wayfarer.burned;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.storage.loot.LootTable;

final class Cellars {
    private static final ResourceKey<LootTable> SAVED = ResourceKey.create(Registries.LOOT_TABLE, Wayfarer.id("burned/saved"));
    private static final int EVERY = 9;

    private Cellars() {}

    static void stock(ServerLevel level, Frame town) {
        for (Lot lot : Lot.city()) {
            if (lot.kind() % EVERY != 2) {
                continue;
            }
            BlockPos corner = new Frame(town.at(lot.right(), 0, lot.out()), lot.side().of(town)).at(1 - lot.wide(), 0, 1 - lot.deep());
            BlockPos at = Land.ground(level, corner.getX(), corner.getZ()).above();
            level.setBlockAndUpdate(at, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            if (level.getBlockEntity(at) instanceof BarrelBlockEntity barrel) {
                barrel.setLootTable(SAVED, at.asLong());
            }
        }
    }
}
