package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Mound;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class OldThings {
    private static final int AWAY_BLOCKS = 5;
    private static final int REACH_BLOCKS = 4;

    private OldThings() {}

    static BlockPos buries(ServerLevel level, BlockPos fire, List<ServerPlayer> players) {
        Direction side = Direction.Plane.HORIZONTAL.stream().min((one, other) -> Integer.compare(rough(level, fire, one), rough(level, fire, other))).orElseThrow();
        BlockPos column = fire.relative(side, AWAY_BLOCKS);
        BlockPos grave = Land.ground(level, column.getX(), column.getZ());
        Mound.raise(level, grave, side);
        Mound.ring(level, grave.relative(side), 3, side);
        Map<UUID, ListTag> things = new HashMap<>();
        for (ServerPlayer player : players) {
            things.put(player.getUUID(), player.getInventory().save(new ListTag()));
            player.getInventory().clearContent();
            player.inventoryMenu.broadcastChanges();
        }
        Ending.of(level.getServer()).buries(grave, things);
        return grave;
    }

    private static int rough(ServerLevel level, BlockPos fire, Direction side) {
        int rough = 0;
        for (int along = AWAY_BLOCKS - 1; along <= AWAY_BLOCKS + 3; along++) {
            for (int aside = -2; aside <= 2; aside++) {
                BlockPos at = fire.relative(side, along).relative(side.getClockWise(), aside);
                rough += Math.abs(Land.ground(level, at.getX(), at.getZ()).getY() + 1 - fire.getY()) + (level.getBlockState(at).canBeReplaced() ? 0 : 2);
            }
        }
        return rough;
    }

    private static boolean takes(Player by, BlockPos at) {
        if (!(by instanceof ServerPlayer player) || player.level().dimension() != Level.OVERWORLD) {
            return false;
        }
        Ending ending = Ending.of(player.server);
        Optional<ListTag> things = ending.grave().filter(grave -> grave.closerThan(at, REACH_BLOCKS)).flatMap(grave -> ending.takes(player.getUUID()));
        things.ifPresent(list -> hands(player, list));
        return things.isPresent();
    }

    private static void hands(ServerPlayer player, ListTag things) {
        Inventory old = new Inventory(player);
        old.load(things);
        Inventory now = player.getInventory();
        for (int slot = 0; slot < old.getContainerSize(); slot++) {
            ItemStack stack = old.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (now.getItem(slot).isEmpty()) {
                now.setItem(slot, stack);
            } else if (!now.add(stack)) {
                ItemEntity dropped = player.drop(stack, false);
                if (dropped != null) {
                    dropped.setUnlimitedLifetime();
                }
            }
        }
        player.displayClientMessage(Component.translatable("end.wayfarer.things"), true);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1, 0.8f);
    }

    @SubscribeEvent
    static void opens(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() == InteractionHand.MAIN_HAND && !event.getLevel().isClientSide() && takes(event.getEntity(), event.getPos())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent
    static void digs(BlockEvent.BreakEvent event) {
        takes(event.getPlayer(), event.getPos());
    }
}
