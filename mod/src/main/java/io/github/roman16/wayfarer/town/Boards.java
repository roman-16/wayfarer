package io.github.roman16.wayfarer.town;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;

final class Boards {
    private Boards() {}

    static void write(WorldGenLevel level, BlockPos at, String... keys) {
        if (!(level.getBlockEntity(at) instanceof SignBlockEntity sign)) {
            return;
        }
        SignText text = new SignText().setColor(DyeColor.WHITE);
        for (int line = 0; line < keys.length; line++) {
            text = text.setMessage(line, Component.translatable("sign.wayfarer." + keys[line]));
        }
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("is_waxed", true);
        SignText.DIRECT_CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE, level.registryAccess()), text).result().ifPresent(front -> tag.put("front_text", front));
        sign.loadWithComponents(tag, level.registryAccess());
    }
}
