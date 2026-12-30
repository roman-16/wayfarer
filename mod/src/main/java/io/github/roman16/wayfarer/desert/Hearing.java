package io.github.roman16.wayfarer.desert;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.VanillaGameEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class Hearing {
    public static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, Wayfarer.id("worm_hears"));
    private static final double AIRBORNE = 3;
    private static final float STAMPED = 1.1f;

    private Hearing() {}

    static boolean onSand(Entity entity) {
        if (!entity.onGround()) {
            BlockHitResult below = entity.level().clip(new ClipContext(entity.position(), entity.position().subtract(0, AIRBORNE, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
            return below.getType() == HitResult.Type.BLOCK && entity.level().getBlockState(below.getBlockPos()).is(GROUND);
        }
        return entity.getBlockStateOn().is(GROUND);
    }

    private static Optional<ServerPlayer> walker(Entity source) {
        Entity walks = source == null ? null : source.getControllingPassenger() instanceof ServerPlayer rider ? rider : source;
        return walks instanceof ServerPlayer player && !player.isCreative() && !player.isSpectator() ? Optional.of(player) : Optional.empty();
    }

    @SubscribeEvent
    static void heard(VanillaGameEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        Balance.Worm balance = Balance.get().worm();
        Holder<GameEvent> what = event.getVanillaEvent();
        Entity source = event.getCause();
        Vec3 at = event.getEventPosition();
        if (what.is(GameEvent.EXPLODE.key())) {
            Worm.hear(level, at, balance.drumBlocks(), false);
            return;
        }
        boolean step = what.is(GameEvent.STEP.key());
        boolean landing = what.is(GameEvent.HIT_GROUND.key());
        if (!step && !landing && !what.is(GameEvent.BLOCK_DESTROY.key()) && !what.is(GameEvent.BLOCK_PLACE.key())) {
            return;
        }
        walker(source).ifPresent(player -> {
            BlockState ground = event.getContext().affectedState();
            if (ground == null || !ground.is(GROUND) || player.isSteppingCarefully()) {
                return;
            }
            boolean loud = step && (player.isSprinting() || player != source) || landing && source.fallDistance > STAMPED;
            Worm.hear(level, at, loud ? balance.runBlocks() : balance.walkBlocks(), false);
        });
    }
}
