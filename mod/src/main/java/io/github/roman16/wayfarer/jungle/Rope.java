package io.github.roman16.wayfarer.jungle;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Wayfarer;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class Rope extends Entity {
    public static final TagKey<Block> HOLDS = TagKey.create(Registries.BLOCK, Wayfarer.id("holds_rope"));
    private static final int[] NEAR_DEGREES = {0, 3, 6};
    private static final int[] RING_DEGREES = {0, 3, 6, 10, 14};
    private static final int LEDGE_BLOCKS = 3;
    private static final int SPOKES = 8;
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(Rope.class, EntityDataSerializers.INT);

    private BlockPos knot = BlockPos.ZERO;

    public Rope(EntityType<? extends Rope> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    private static boolean holdsAnywhere(Level level) {
        return level instanceof ServerLevel server ? Jungle.of(server.getServer()).gift() : Jungle.known().gift();
    }

    public static Optional<BlockHitResult> aim(Level level, Player player) {
        Optional<BlockHitResult> ring = aim(level, player, RING_DEGREES, ClipContext.Block.OUTLINE, state -> state.is(HOLDS));
        return ring.isPresent() || !holdsAnywhere(level) ? ring : aim(level, player, NEAR_DEGREES, ClipContext.Block.COLLIDER, state -> true);
    }

    private static Optional<BlockHitResult> aim(Level level, Player player, int[] rings, ClipContext.Block shape, Predicate<BlockState> holds) {
        Vec3 eye = player.getEyePosition();
        double reach = Balance.get().rope().reachBlocks();
        for (int off : rings) {
            for (int spoke = 0; spoke < (off == 0 ? 1 : SPOKES); spoke++) {
                double angle = Math.PI * 2 * spoke / SPOKES;
                Vec3 way = Vec3.directionFromRotation((float) Mth.clamp(player.getXRot() + Math.sin(angle) * off, -90, 90), (float) (player.getYRot() + Math.cos(angle) * off));
                BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(way.scale(reach)), shape, ClipContext.Fluid.NONE, player));
                if (hit.getType() == HitResult.Type.BLOCK && holds.test(level.getBlockState(hit.getBlockPos())) && firm(level, hit.getBlockPos())) {
                    return Optional.of(hit);
                }
            }
        }
        return Optional.empty();
    }

    public static boolean firm(Level level, BlockPos at) {
        BlockState state = level.getBlockState(at);
        return state.is(HOLDS) || !state.getCollisionShape(level, at).isEmpty();
    }

    public static OptionalInt ledge(Level level, BlockHitResult knot) {
        BlockPos at = knot.getBlockPos();
        if (knot.getDirection().getAxis().isVertical() || level.getBlockState(at).is(HOLDS)) {
            return OptionalInt.empty();
        }
        BlockPos before = at.relative(knot.getDirection());
        return IntStream.rangeClosed(1, LEDGE_BLOCKS).filter(up -> !firm(level, at.above(up)) && !firm(level, at.above(up + 1))).limit(1)
                .filter(up -> IntStream.rangeClosed(0, up + 1).noneMatch(each -> firm(level, before.above(each)))).map(up -> at.getY() + up).findFirst();
    }

    public static boolean held(Player player) {
        return player.isUsingItem() && player.getUseItem().getItem() instanceof RopeItem;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER, 0);
    }

    Rope tie(Player player, BlockHitResult caught) {
        entityData.set(OWNER, player.getId());
        knot = caught.getBlockPos();
        moveTo(caught.getLocation());
        return this;
    }

    public Optional<Player> owner() {
        return level().getEntity(entityData.get(OWNER)) instanceof Player player ? Optional.of(player) : Optional.empty();
    }

    @Override
    public void tick() {
        super.tick();
        owner().ifPresent(Player::resetFallDistance);
        if (level().isClientSide()) {
            return;
        }
        Optional<Player> swings = owner().filter(player -> player.isAlive() && held(player));
        if (swings.isEmpty()) {
            discard();
        } else if (!firm(level(), knot)) {
            swings.get().stopUsingItem();
            discard();
        } else if (swings.get() instanceof ServerPlayer player) {
            ((Floating) player.connection).wayfarer$held();
        }
    }

    public interface Floating {
        void wayfarer$held();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return owner().map(player -> new AABB(position(), player.position()).inflate(2)).orElseGet(super::getBoundingBoxForCulling);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
