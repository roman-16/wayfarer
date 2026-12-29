package io.github.roman16.wayfarer.town;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Flames {
    public static final BooleanProperty SOUL = BooleanProperty.create("soul");
    public static final TagKey<Block> BLOCKS = TagKey.create(Registries.BLOCK, Wayfarer.id("flames"));
    public static final TagKey<Item> ITEMS = TagKey.create(Registries.ITEM, Wayfarer.id("flames"));
    private static final int BURNS_TICKS = 12;
    private static final Map<BlockPos, Integer> dying = new HashMap<>();
    private static final Set<UUID> holding = new HashSet<>();

    private Flames() {}

    public static boolean cold(LivingEntity holder) {
        Level level = holder.level();
        if (level.dimension() != Level.OVERWORLD) {
            return false;
        }
        Forest.Seen seen = level.getServer() == null ? Forest.known() : Forest.of(level.getServer()).seen();
        return seen.dark(BlockPos.containing(holder.getEyePosition()));
    }

    private static boolean dark(ServerLevel level, BlockPos at) {
        return level.dimension() == Level.OVERWORLD && Forest.of(level.getServer()).seen().dark(at);
    }

    private static Optional<BlockState> out(BlockState burning) {
        Block block = burning.getBlock();
        if (block == Blocks.TORCH || block == Blocks.SOUL_TORCH) {
            return Optional.of(Things.COLD_TORCH.get().defaultBlockState().setValue(SOUL, block == Blocks.SOUL_TORCH));
        }
        if (block == Blocks.WALL_TORCH || block == Blocks.SOUL_WALL_TORCH) {
            return Optional.of(Things.COLD_WALL_TORCH.get().defaultBlockState().setValue(SOUL, block == Blocks.SOUL_WALL_TORCH).setValue(WallTorchBlock.FACING, burning.getValue(WallTorchBlock.FACING)));
        }
        if (block == Blocks.LANTERN || block == Blocks.SOUL_LANTERN) {
            return Optional.of(Things.COLD_LANTERN.get().defaultBlockState().setValue(SOUL, block == Blocks.SOUL_LANTERN).setValue(LanternBlock.HANGING, burning.getValue(LanternBlock.HANGING))
                    .setValue(LanternBlock.WATERLOGGED, burning.getValue(LanternBlock.WATERLOGGED)));
        }
        if (block == Blocks.JACK_O_LANTERN) {
            return Optional.of(Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, burning.getValue(CarvedPumpkinBlock.FACING)));
        }
        if (burning.is(BLOCKS) && burning.hasProperty(BlockStateProperties.LIT)) {
            return burning.getValue(BlockStateProperties.LIT) ? Optional.of(burning.setValue(BlockStateProperties.LIT, false)) : Optional.empty();
        }
        return burning.is(BLOCKS) ? Optional.of(Blocks.AIR.defaultBlockState()) : Optional.empty();
    }

    private static void puff(ServerLevel level, BlockPos at) {
        level.playSound(null, at, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5f, 1.4f);
        level.sendParticles(ParticleTypes.SMOKE, at.getX() + 0.5, at.getY() + 0.7, at.getZ() + 0.5, 8, 0.1, 0.1, 0.1, 0.01);
    }

    @SubscribeEvent
    static void place(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getPlacedBlock().is(BLOCKS) && dark(level, event.getPos())) {
            dying.put(event.getPos().immutable(), BURNS_TICKS);
        }
    }

    @SubscribeEvent
    public static void kindle(PlayerInteractEvent.RightClickBlock event) {
        if (event.getItemStack().is(ItemTags.CREEPER_IGNITERS) && event.getLevel() instanceof ServerLevel level && dark(level, event.getPos())) {
            puff(level, event.getPos().relative(event.getFace() == null ? net.minecraft.core.Direction.UP : event.getFace()));
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        dying.replaceAll((at, ticks) -> ticks - 1);
        dying.entrySet().removeIf(flame -> {
            if (flame.getValue() > 0) {
                return false;
            }
            out(level.getBlockState(flame.getKey())).ifPresent(cold -> {
                level.setBlockAndUpdate(flame.getKey(), cold);
                puff(level, flame.getKey());
            });
            return true;
        });
    }

    @SubscribeEvent
    static void hold(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        boolean flame = player.getMainHandItem().is(ITEMS) || player.getOffhandItem().is(ITEMS);
        boolean cold = flame && cold(player);
        if (!cold) {
            holding.remove(player.getUUID());
        } else if (holding.add(player.getUUID())) {
            puff(player.serverLevel(), BlockPos.containing(player.getEyePosition().add(player.getLookAngle())));
            player.displayClientMessage(Component.translatable("town.wayfarer.out"), true);
        }
    }

    @SubscribeEvent
    static void left(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        holding.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        dying.clear();
        holding.clear();
    }
}
