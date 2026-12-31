package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidType;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class DrownedKing extends PathfinderMob {
    private static final EntityDataAccessor<Integer> HELD = SynchedEntityData.defineId(DrownedKing.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STANCE = SynchedEntityData.defineId(DrownedKing.class, EntityDataSerializers.INT);
    private static final double CRAWL_PACE = 0.45;
    private static final double DRAG_MOST = 0.3;
    private static final double LINE_HALF = 1.3;
    private static final double NEAR = 3.2;
    private static final double WADE = 0.06;
    private static final double WADES_BLOCKS = 5;
    private static final int AIMS_TICKS = 6;
    private static final int CHECK_TICKS = 20;
    private static final int COMES = 13200;
    private static final int COMES_BLOCKS = 56;
    private static final int GOES = 22800;
    private static final int HEAL_TICKS = 10;
    private static final int PULLS_TICKS = 4;
    private static final int TUG_TICKS = 240;

    private boolean fighting;
    private BlockPos home = BlockPos.ZERO;
    private double rope;
    private int stanceSince;
    private UUID target;
    private int until;

    public enum Stance {
        WAITS(20),
        THROWS(22),
        MISSED(34),
        TUGS(TUG_TICKS),
        STRIKES(16),
        STRUCK(20),
        STRANDED(0);

        private final int ticks;

        Stance(int ticks) {
            this.ticks = ticks;
        }

        public int ticks() {
            return this == STRANDED ? Balance.get().king().strandedTicks() : ticks;
        }
    }

    public DrownedKing(EntityType<? extends DrownedKing> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setPathfindingMalus(PathType.WATER, 0);
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HELD, 0);
        builder.define(STANCE, 0);
    }

    @Override
    protected void registerGoals() {}

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STANCE.equals(key)) {
            stanceSince = tickCount;
        }
    }

    public Stance stance() {
        return Stance.values()[entityData.get(STANCE)];
    }

    public float stanceTicks(float partial) {
        return tickCount - stanceSince + partial;
    }

    public Optional<Entity> held() {
        return Optional.ofNullable(level().getEntity(entityData.get(HELD)));
    }

    public void rule(BlockPos river, int players) {
        home = river;
        Balance.King balance = Balance.get().king();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(balance.health() + balance.healthPerPlayer() * (players - 1));
        setHealth(getMaxHealth());
        setDropChance(EquipmentSlot.MAINHAND, 0);
        take(Stance.WAITS);
    }

    private void take(Stance stance) {
        setItemSlot(EquipmentSlot.MAINHAND, stance == Stance.TUGS ? ItemStack.EMPTY : new ItemStack(Things.HARPOON.get()));
        if (stance != Stance.TUGS) {
            entityData.set(HELD, 0);
        }
        entityData.set(STANCE, stance.ordinal());
        until = tickCount + stance.ticks();
    }

    private List<ServerPlayer> players(double reach) {
        return ((ServerLevel) level()).getPlayers(player -> player.isAlive() && !player.isSpectator() && !player.isCreative() && home.closerToCenterThan(player.position(), reach));
    }

    @Override
    public boolean isPushedByFluid(FluidType type) {
        return false;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        Balance.King balance = Balance.get().king();
        List<ServerPlayer> near = players(fighting ? balance.homeBlocks() : balance.noticeBlocks());
        if (near.isEmpty()) {
            if (fighting) {
                fighting = false;
                take(Stance.WAITS);
            }
            back();
            if (tickCount % HEAL_TICKS == 0 && getHealth() < getMaxHealth()) {
                heal(1);
            }
            return;
        }
        ServerPlayer opponent = near.stream().filter(player -> player.getUUID().equals(target) && stance() != Stance.WAITS).findFirst().orElseGet(() -> near.stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElseThrow());
        target = opponent.getUUID();
        if (!fighting) {
            fighting = true;
            playSound(Things.KING_RISES.get(), 2.5f, 1);
            take(Stance.WAITS);
        }
        fight(opponent, balance);
    }

    private void back() {
        if (home.closerToCenterThan(position(), 1.5)) {
            getNavigation().stop();
        } else if (tickCount % HEAL_TICKS == 0) {
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, CRAWL_PACE);
        }
    }

    private void face(Entity opponent) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(opponent.getX() - getX()), opponent.getZ() - getZ()));
        setYRot(yaw);
        setYBodyRot(yaw);
        getLookControl().setLookAt(opponent, 60, 60);
    }

    private void fight(ServerPlayer opponent, Balance.King balance) {
        Stance stance = stance();
        int left = until - tickCount;
        boolean aims = stance == Stance.WAITS || stance == Stance.TUGS || (stance == Stance.THROWS || stance == Stance.STRIKES) && left > AIMS_TICKS;
        if (aims) {
            face(opponent);
        }
        switch (stance) {
            case WAITS -> waits(opponent, balance, left);
            case THROWS -> {
                if (left <= 0) {
                    cast(opponent, balance);
                }
            }
            case TUGS -> tug(opponent, balance, left);
            case STRIKES -> {
                if (left <= 0) {
                    strike(balance);
                }
            }
            case MISSED, STRANDED, STRUCK -> {
                if (left <= 0) {
                    take(Stance.WAITS);
                }
            }
        }
    }

    private void waits(ServerPlayer opponent, Balance.King balance, int left) {
        double apart = distanceTo(opponent);
        if (!isInWater()) {
            back();
        } else {
            wade(opponent);
        }
        if (left > 0) {
            return;
        }
        if (apart < NEAR) {
            take(Stance.STRIKES);
            playSound(SoundEvents.CHAIN_STEP, 1.5f, 0.5f);
        } else if (isInWater() && apart < balance.hookBlocks() && hasLineOfSight(opponent)) {
            getNavigation().stop();
            take(Stance.THROWS);
            playSound(SoundEvents.CHAIN_PLACE, 2, 0.5f);
        }
    }

    private void wade(ServerPlayer opponent) {
        Vec3 way = opponent.position().subtract(position()).multiply(1, 0, 1).normalize();
        Vec3 next = position().add(way);
        boolean wet = !level().getFluidState(BlockPos.containing(next.x, getY() + 0.5, next.z)).isEmpty();
        if (wet && home.closerToCenterThan(next, WADES_BLOCKS) && distanceTo(opponent) > NEAR - 1) {
            setDeltaMovement(getDeltaMovement().add(way.scale(WADE)));
        }
    }

    private boolean line(Entity opponent, double reach) {
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        Vec3 off = opponent.position().subtract(position());
        double along = off.dot(ahead);
        return along > 0 && along <= reach && off.subtract(ahead.scale(along)).horizontalDistance() <= LINE_HALF;
    }

    private void cast(ServerPlayer opponent, Balance.King balance) {
        swing(InteractionHand.MAIN_HAND);
        playSound(SoundEvents.TRIDENT_THROW.value(), 1.5f, 0.7f);
        if (!line(opponent, balance.hookBlocks()) || !hasLineOfSight(opponent)) {
            take(Stance.MISSED);
            return;
        }
        if (opponent.isBlocking() && opponent.getLookAngle().dot(position().subtract(opponent.position()).normalize()) > 0) {
            playSound(SoundEvents.SHIELD_BLOCK, 1.5f, 0.7f);
            take(Stance.MISSED);
            return;
        }
        opponent.hurt(damageSources().mobAttack(this), 1);
        level().playSound(null, opponent.blockPosition(), SoundEvents.CHAIN_HIT, getSoundSource(), 2, 0.6f);
        rope = distanceTo(opponent);
        take(Stance.TUGS);
        entityData.set(HELD, opponent.getId());
    }

    private void tug(ServerPlayer opponent, Balance.King balance, int left) {
        double apart = distanceTo(opponent);
        if (left <= 0 || apart > balance.homeBlocks()) {
            take(Stance.MISSED);
            return;
        }
        if (!isInWater() && onGround()) {
            strand();
            return;
        }
        if (apart < NEAR - 0.8) {
            take(Stance.STRIKES);
            return;
        }
        Vec3 towards = opponent.position().subtract(position()).multiply(1, 0, 1).normalize();
        if (apart > rope) {
            Vec3 drag = towards.scale(Math.min(DRAG_MOST, apart - rope));
            move(MoverType.SELF, drag);
            if (horizontalCollision) {
                move(MoverType.SELF, new Vec3(0, 1.1, 0));
                move(MoverType.SELF, drag);
            }
        }
        rope = Math.min(rope, distanceTo(opponent));
        if (tickCount % PULLS_TICKS == 0) {
            double strength = opponent.isInWater() ? balance.pullWater() : balance.pullLand();
            opponent.setDeltaMovement(towards.scale(-strength).add(0, opponent.isInWater() ? 0 : -0.05, 0));
            opponent.hurtMarked = true;
        }
        if (tickCount % CHECK_TICKS == 0) {
            playSound(SoundEvents.CHAIN_STEP, 1.5f, 0.6f);
        }
    }

    private void strand() {
        take(Stance.STRANDED);
        playSound(Things.KING_FALLS.get(), 2, 1);
        ((ServerLevel) level()).sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.5, getZ(), 48, 0.6, 0.5, 0.6, 0.2);
    }

    private void strike(Balance.King balance) {
        swing(InteractionHand.MAIN_HAND);
        playSound(SoundEvents.TRIDENT_HIT, 1.5f, 0.6f);
        float damage = isInWater() ? balance.damageWater() : balance.damageLand();
        for (ServerPlayer player : players(balance.homeBlocks())) {
            if (line(player, NEAR + 0.6)) {
                player.hurt(damageSources().mobAttack(this), damage * (1 + (float) Burden.more(getServer())));
                player.knockback(0.4, getX() - player.getX(), getZ() - player.getZ());
            }
        }
        take(Stance.STRUCK);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && isInWater()) {
            playSound(SoundEvents.TRIDENT_HIT_GROUND, 1, 0.6f);
            return super.hurt(source, amount * Balance.get().king().waterShare());
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level && !Trip.of(level.getServer()).said("king.dead")) {
            Trip.of(level.getServer()).say("king.dead");
            ItemEntity harpoon = spawnAtLocation(new ItemStack(Things.HARPOON.get()));
            if (harpoon != null) {
                harpoon.setUnlimitedLifetime();
            }
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.DROWNED_AMBIENT_WATER;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return isInWater() ? SoundEvents.DROWNED_HURT_WATER : SoundEvents.DROWNED_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Things.KING_FALLS.get();
    }

    @Override
    public float getVoicePitch() {
        return 0.55f + random.nextFloat() * 0.1f;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("home", NbtUtils.writeBlockPos(home));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        home = NbtUtils.readBlockPos(tag, "home").orElse(blockPosition());
    }

    @SubscribeEvent
    static void comes(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || trip.said("king.dead")) {
            return;
        }
        trip.ford().ifPresent(river -> {
            ServerLevel level = server.overworld();
            if (!level.isPositionEntityTicking(river)) {
                return;
            }
            long time = Math.floorMod(level.getDayTime(), (long) Level.TICKS_PER_DAY);
            boolean night = time > COMES && time < GOES;
            List<DrownedKing> kings = level.getEntitiesOfClass(DrownedKing.class, new AABB(river).inflate(COMES_BLOCKS));
            if (!night) {
                kings.stream().filter(king -> !king.fighting).forEach(DrownedKing::sink);
            } else if (kings.isEmpty() && !level.getPlayers(player -> !player.isSpectator() && player.blockPosition().closerThan(river, COMES_BLOCKS)).isEmpty()) {
                rise(level, river);
            }
        });
    }

    public static void rise(ServerLevel level, BlockPos river) {
        Works.spawn(level, Things.DROWNED_KING.get(), Vec3.atBottomCenterOf(river), 0, king -> king.rule(river, Math.max(1, level.getServer().getPlayerCount())));
        level.sendParticles(ParticleTypes.SPLASH, river.getX() + 0.5, river.getY() + 2.2, river.getZ() + 0.5, 64, 0.8, 0.3, 0.8, 0.3);
    }

    private void sink() {
        ((ServerLevel) level()).sendParticles(ParticleTypes.SPLASH, getX(), getY() + 1.5, getZ(), 48, 0.6, 0.5, 0.6, 0.2);
        playSound(SoundEvents.PLAYER_SPLASH, 1, 0.7f);
        discard();
    }
}
