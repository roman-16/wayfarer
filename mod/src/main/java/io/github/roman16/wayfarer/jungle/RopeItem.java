package io.github.roman16.wayfarer.jungle;

import io.github.roman16.wayfarer.Things;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

public final class RopeItem extends Item {
    private static final int HELD_TICKS = 72000;

    public RopeItem(Properties properties) {
        super(properties.stacksTo(1).rarity(Rarity.UNCOMMON));
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity holder) {
        return HELD_TICKS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        Optional<BlockHitResult> caught = Rope.aim(level, player);
        if (caught.isEmpty()) {
            return InteractionResultHolder.pass(held);
        }
        if (level instanceof ServerLevel server) {
            server.addFreshEntity(Things.ROPE.get().create(server).tie(player, caught.get()));
            level.playSound(null, player.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.PLAYERS, 1, 0.8f);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(held);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity holder, int left) {
        level.playSound(null, holder.blockPosition(), SoundEvents.LEASH_KNOT_BREAK, SoundSource.PLAYERS, 0.6f, 1.2f);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack after, boolean moved) {
        return moved;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.rope.swings").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.wayfarer.rope.length").withStyle(ChatFormatting.GRAY));
    }
}
