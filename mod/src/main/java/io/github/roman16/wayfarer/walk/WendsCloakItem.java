package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.trip.Campfires;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class WendsCloakItem extends ArmorItem {
    private static final double DANGER_BLOCKS = 8;
    private static final double LIES = 0.1;
    private static final int BESIDE = 3;

    public WendsCloakItem(Properties properties) {
        super(Things.WENDS_CLOTH, Type.CHESTPLATE, properties.stacksTo(1).rarity(Rarity.RARE).component(DataComponents.UNBREAKABLE, new Unbreakable(false)));
    }

    private static boolean has(Player player) {
        return player.getItemBySlot(EquipmentSlot.CHEST).is(Things.WENDS_CLOAK.get()) || player.getMainHandItem().is(Things.WENDS_CLOAK.get());
    }

    private static Optional<BlockPos> fire(Level level, BlockPos sleeper) {
        return BlockPos.findClosestMatch(sleeper, BESIDE, 2, at -> CampfireBlock.isLitCampfire(level.getBlockState(at)));
    }

    @SubscribeEvent
    static void lies(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        Level level = event.getLevel();
        boolean cooks = level.getBlockEntity(event.getPos()) instanceof CampfireBlockEntity fire && fire.getCookableRecipe(event.getItemStack()).isPresent();
        if (event.getHand() != InteractionHand.MAIN_HAND || !has(player) || cooks || player.isSecondaryUseActive() || !CampfireBlock.isLitCampfire(level.getBlockState(event.getPos()))) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide()));
        if (player instanceof ServerPlayer sleeper) {
            sleep(sleeper, event.getPos()).ifPresent(problem -> sleeper.displayClientMessage(problem, true));
        }
    }

    static Optional<Component> sleep(ServerPlayer player, BlockPos fire) {
        ServerLevel level = player.serverLevel();
        if (player.isSleeping() || !player.isAlive()) {
            return Optional.empty();
        }
        if (!level.dimensionType().natural()) {
            return Optional.ofNullable(Player.BedSleepingProblem.NOT_POSSIBLE_HERE.getMessage());
        }
        if (level.isDay()) {
            return Optional.of(Component.translatable("item.wayfarer.wends_cloak.day"));
        }
        if (!player.isCreative() && !level.getEntitiesOfClass(Monster.class, AABB.ofSize(Vec3.atCenterOf(fire), DANGER_BLOCKS * 2, DANGER_BLOCKS, DANGER_BLOCKS * 2), monster -> monster.isPreventingPlayerRest(player)).isEmpty()) {
            return Optional.of(Component.translatable("item.wayfarer.wends_cloak.unsafe"));
        }
        Optional<Vec3> beside = Campfires.beside(level, fire);
        beside.ifPresent(at -> {
            player.stopRiding();
            player.startSleeping(BlockPos.containing(at));
            player.setPos(at.x, at.y + LIES, at.z);
            level.updateSleepingPlayerList();
        });
        return beside.isEmpty() ? Optional.of(Component.translatable("item.wayfarer.wends_cloak.room")) : Optional.empty();
    }

    @SubscribeEvent
    static void sleeps(CanContinueSleepingEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getProblem() == Player.BedSleepingProblem.NOT_POSSIBLE_HERE && has(player) && player.getSleepingPos().flatMap(at -> fire(player.level(), at)).isPresent()) {
            event.setContinueSleeping(!player.level().isDay());
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.wayfarer.wends_cloak.sleeps").withStyle(ChatFormatting.GRAY));
    }
}
