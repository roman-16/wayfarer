package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.desert.Wound;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.village.Village;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class BoarKing extends PathfinderMob implements Enemy {
    public static final TagKey<Block> BREAKS = TagKey.create(Registries.BLOCK, Wayfarer.id("boar_breaks"));
    public static final TagKey<Block> HOLDS = TagKey.create(Registries.BLOCK, Wayfarer.id("boar_sticks_in"));
    private static final EntityDataAccessor<Integer> STANCE = SynchedEntityData.defineId(BoarKing.class, EntityDataSerializers.INT);
    private static final double BEYOND = 10;
    private static final double CHARGES = 0.8;
    private static final double CLOSE = 3.4;
    private static final double REACHES = 1.9;
    private static final double TROTS = 0.16;
    private static final double TURNS_DEGREES = 9;
    private static final float HIDE_SHARE = 0.25f;
    private static final int AIMS_TICKS = 24;
    private static final int HIDE_TICKS = 40;
    private static final int STEP_TICKS = 5;
    private static final int WANDERS = 11;

    private BlockPos home = BlockPos.ZERO;
    private Vec3 from = Vec3.ZERO;
    private double far;
    private int stanceSince;
    private Vec3 way = new Vec3(0, 0, 1);
    private Vec3 to = Vec3.ZERO;

    public enum Stance {
        DIGS(0),
        PAWS(32),
        CHARGES(48),
        SKIDS(16),
        STUCK(0),
        TOSSES(16);

        private final int ticks;

        Stance(int ticks) {
            this.ticks = ticks;
        }

        public int ticks() {
            return this == STUCK ? Balance.get().boar().stuckSeconds() * 20 : ticks;
        }
    }

    public BoarKing(EntityType<? extends BoarKing> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MOVEMENT_SPEED, TROTS).add(Attributes.STEP_HEIGHT, 1.2).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.ATTACK_DAMAGE, 1).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STANCE, Stance.DIGS.ordinal());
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

    private void take(Stance stance) {
        entityData.set(STANCE, stance.ordinal());
        stanceSince = tickCount;
    }

    public void digs(BlockPos field, int players) {
        home = field;
        Balance.Boar balance = Balance.get().boar();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(balance.health() + balance.healthPerPlayer() * (players - 1));
        setHealth(getMaxHealth());
    }

    private List<ServerPlayer> hunters() {
        return ((ServerLevel) level()).getPlayers(player -> player.isAlive() && !player.isSpectator() && !player.isCreative() && home.closerToCenterThan(player.position(), Balance.get().boar().homeBlocks()));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        int since = tickCount - stanceSince;
        Optional<ServerPlayer> prey = hunters().stream().min(Comparator.comparingDouble(this::distanceToSqr));
        switch (stance()) {
            case DIGS -> {
                if (prey.filter(this::hasLineOfSight).isPresent()) {
                    paws();
                } else {
                    digs(level);
                }
            }
            case PAWS -> {
                halts();
                if (since < AIMS_TICKS) {
                    prey.ifPresent(player -> turn(player.position(), TURNS_DEGREES));
                }
                if (since % 8 == 4) {
                    scrapes(level, 6);
                }
                if (since >= Stance.PAWS.ticks()) {
                    prey.ifPresentOrElse(this::charges, () -> take(Stance.DIGS));
                }
            }
            case CHARGES -> charge(level, since);
            case SKIDS -> {
                setDeltaMovement(way.x * CHARGES * 0.4 * Math.max(0, 1 - since / 10.0), getDeltaMovement().y, way.z * CHARGES * 0.4 * Math.max(0, 1 - since / 10.0));
                if (since % 3 == 0 && since < 10) {
                    scrapes(level, 8);
                }
                if (since >= Stance.SKIDS.ticks()) {
                    rests(prey);
                }
            }
            case STUCK -> {
                halts();
                if (since % 20 == 10) {
                    playSound(Things.BOAR_TUGS.get(), 1.5f, 0.9f + random.nextFloat() * 0.2f);
                }
                if (since >= Stance.STUCK.ticks()) {
                    setDeltaMovement(way.scale(-0.7).add(0, 0.25, 0));
                    take(Stance.SKIDS);
                    way = way.scale(-1);
                }
            }
            case TOSSES -> {
                halts();
                if (since == Stance.TOSSES.ticks() / 2) {
                    toss(level, 2.6, Balance.get().boar().toss(), 0.7);
                }
                if (since >= Stance.TOSSES.ticks()) {
                    rests(prey);
                }
            }
        }
    }

    private void rests(Optional<ServerPlayer> prey) {
        if (prey.isEmpty()) {
            take(Stance.DIGS);
        } else if (distanceTo(prey.get()) < CLOSE && facing(prey.get())) {
            take(Stance.TOSSES);
            playSound(Things.BOAR_GRUNTS.get(), 1.5f, 1.2f);
        } else {
            paws();
        }
    }

    private boolean facing(Entity other) {
        return other.position().subtract(position()).multiply(1, 0, 1).normalize().dot(Vec3.directionFromRotation(0, getYRot())) > 0.3;
    }

    private void halts() {
        setDeltaMovement(0, getDeltaMovement().y, 0);
    }

    private void paws() {
        take(Stance.PAWS);
        playSound(Things.BOAR_SNORTS.get(), 2, 1);
    }

    private void charges(ServerPlayer prey) {
        way = Vec3.directionFromRotation(0, getYRot());
        from = position();
        far = prey.position().subtract(position()).horizontalDistance() + BEYOND;
        take(Stance.CHARGES);
        playSound(Things.BOAR_CHARGES.get(), 2, 1);
    }

    private void charge(ServerLevel level, int since) {
        setDeltaMovement(way.x * CHARGES, getDeltaMovement().y, way.z * CHARGES);
        if (tickCount % STEP_TICKS == 0) {
            playSound(Things.BOAR_GALLOPS.get(), 1.5f, 0.9f + random.nextFloat() * 0.2f);
            scrapes(level, 4);
        }
        boolean hit = toss(level, REACHES, Balance.get().boar().charge(), 1.3);
        if (horizontalCollision && since > 1) {
            if (sticks(level)) {
                sticks();
                return;
            }
            if (!breaks(level)) {
                take(Stance.SKIDS);
                return;
            }
        }
        if (hit || since >= Stance.CHARGES.ticks() || position().subtract(from).horizontalDistance() > far || !home.closerToCenterThan(position(), Balance.get().boar().homeBlocks() * 1.5)) {
            take(Stance.SKIDS);
        }
    }

    private List<BlockPos> ahead() {
        Vec3 nose = position().add(way.scale(getBbWidth() / 2 + 0.7));
        Vec3 side = new Vec3(-way.z, 0, way.x);
        return List.of(-0.9, 0.0, 0.9).stream().flatMap(aside -> List.of(0.6, 1.5, 2.3).stream().map(up -> BlockPos.containing(nose.add(side.scale(aside)).add(0, up, 0)))).distinct().toList();
    }

    private boolean sticks(ServerLevel level) {
        return ahead().stream().anyMatch(at -> level.getBlockState(at).is(HOLDS));
    }

    private void sticks() {
        take(Stance.STUCK);
        halts();
        playSound(Things.BOAR_HITS.get(), 3, 0.8f);
        ServerLevel level = (ServerLevel) level();
        Trip.of(level.getServer()).say("boar.stuck");
        level.getPlayers(player -> player.distanceTo(this) < 24).forEach(player -> PacketDistributor.sendToPlayer(player, new Wound.Shake(0.5f, 10)));
        ahead().stream().filter(at -> level.getBlockState(at).is(HOLDS)).findFirst().ifPresent(at -> level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(at)), at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 50, 0.6, 0.6, 0.6, 0.15));
    }

    private boolean breaks(ServerLevel level) {
        List<BlockPos> weak = ahead().stream().filter(at -> level.getBlockState(at).is(BREAKS)).toList();
        weak.forEach(at -> level.destroyBlock(at, false, this));
        return !weak.isEmpty();
    }

    private boolean toss(ServerLevel level, double reach, double damage, double throwsBack) {
        Vec3 nose = position().add(Vec3.directionFromRotation(0, getYRot()).scale(getBbWidth() / 2 + 0.4));
        boolean hit = false;
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach), other -> other != this && !other.isInvulnerable() && other.position().subtract(nose).horizontalDistance() < reach && Math.abs(other.getY() - getY()) < 2.5 && facing(other))) {
            if (other.hurt(damageSources().mobAttack(this), (float) (damage * getAttributeValue(Attributes.ATTACK_DAMAGE)))) {
                Vec3 away = other.position().subtract(position()).multiply(1, 0, 1).normalize();
                other.setDeltaMovement(away.x * throwsBack, 0.6, away.z * throwsBack);
                other.hurtMarked = true;
                hit = true;
            }
        }
        if (hit) {
            playSound(Things.BOAR_HITS.get(), 2, 1.2f);
        }
        return hit;
    }

    private void turn(Vec3 towards, double most) {
        float yaw = Mth.approachDegrees(getYRot(), Compasses.yaw(position(), towards), (float) most);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private void scrapes(ServerLevel level, int count) {
        BlockState ground = level.getBlockState(getOnPos());
        if (!ground.isAir()) {
            Vec3 at = position().add(Vec3.directionFromRotation(0, getYRot()).scale(0.9));
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.1, at.z, count, 0.4, 0.1, 0.4, 0.1);
        }
    }

    private void digs(ServerLevel level) {
        if (tickCount % 20 == 0) {
            heal(1);
        }
        boolean away = !home.closerToCenterThan(position(), WANDERS * 1.6);
        if (to.equals(Vec3.ZERO) || position().subtract(to).horizontalDistance() < 1.2 || horizontalCollision && tickCount % 10 == 0) {
            if (random.nextInt(80) == 0 || away) {
                to = Vec3.atBottomCenterOf(away ? home : home.offset(random.nextInt(WANDERS * 2) - WANDERS, 0, random.nextInt(WANDERS * 2) - WANDERS));
            } else {
                halts();
                if (tickCount % 12 == 0) {
                    scrapes(level, 5);
                    playSound(SoundEvents.ROOTED_DIRT_BREAK, 0.8f, 0.7f);
                }
                return;
            }
        }
        turn(to, TURNS_DEGREES / 2);
        Vec3 step = Vec3.directionFromRotation(0, getYRot()).scale(away ? TROTS * 2 : TROTS / 2);
        setDeltaMovement(step.x, getDeltaMovement().y, step.z);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {}

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (!(source.getEntity() instanceof LivingEntity by) || by instanceof BoarKing) {
            return false;
        }
        if (stance() == Stance.STUCK) {
            return super.hurt(source, amount);
        }
        if (invulnerableTime <= HIDE_TICKS / 4) {
            playSound(Things.BOAR_SHRUGS.get(), 1, 1);
            if (by instanceof ServerPlayer player && !Trip.of(player.server).said("boar.hide")) {
                Trip.of(player.server).say("boar.hide");
                Talks.narrate(player.server, "boar.wayfarer.hide");
            }
        }
        return super.hurt(source, amount * HIDE_SHARE);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level && !Trip.of(level.getServer()).said("boar.dead")) {
            Trip.of(level.getServer()).say("boar.dead");
            Village.of(level.getServer()).boarDies(level.getDayTime());
            ItemEntity lance = spawnAtLocation(new ItemStack(Things.OLD_LANCE.get()));
            if (lance != null) {
                lance.setUnlimitedLifetime();
            }
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return Things.BOAR_GRUNTS.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return Things.BOAR_HURTS.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Things.BOAR_FALLS.get();
    }

    @Override
    protected float getSoundVolume() {
        return 1.6f;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("home", NbtUtils.writeBlockPos(home));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        home = NbtUtils.readBlockPos(tag, "home").orElse(BlockPos.ZERO);
    }
}
