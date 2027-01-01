package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.region.Region.Shard;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
final class CrownFall {
    private static final String LIES = "wayfarer.crown";
    private static final int REACH_BLOCKS = 40;
    private static final int WAITS_TICKS = 20;

    private CrownFall() {}

    static void drop(ServerLevel level, Vec3 from, Vec3 way) {
        ItemEntity crown = new ItemEntity(level, from.x, from.y, from.z, new ItemStack(Things.CASTLE_SHARD_IN_HAND.get()), way.x, 0.4, way.z);
        crown.addTag(LIES);
        crown.setGlowingTag(true);
        crown.setInvulnerable(true);
        crown.setPickUpDelay(WAITS_TICKS);
        crown.setUnlimitedLifetime();
        level.addFreshEntity(crown);
    }

    static Optional<ItemEntity> lying(ServerLevel level, Frame town) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(town.at(0, Hill.PLAZA, 0)).inflate(REACH_BLOCKS), item -> item.getTags().contains(LIES)).stream().findFirst();
    }

    static void forgotten(ServerLevel level, Castle castle, Frame town, Court.Hour hour) {
        lying(level, town).filter(crown -> castle.shard() == Shard.TAKEN || hour != Court.Hour.COURT).ifPresent(ItemEntity::discard);
    }

    @SubscribeEvent
    static void picked(ItemEntityPickupEvent.Pre event) {
        ItemEntity crown = event.getItemEntity();
        if (!crown.getTags().contains(LIES)) {
            return;
        }
        event.setCanPickup(TriState.FALSE);
        if (event.getPlayer() instanceof ServerPlayer player && !crown.hasPickUpDelay() && !player.isSpectator()) {
            crown.discard();
            Court.hands(player);
        }
    }
}
