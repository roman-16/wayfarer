package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Works;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class Reflection extends PathfinderMob {
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(Reflection.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> STANCE = SynchedEntityData.defineId(Reflection.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WAYS = SynchedEntityData.defineId(Reflection.class, EntityDataSerializers.INT);
    private static final double ASIDE_MOST = 2;
    private static final double MOVED = 1.5;
    private static final double PACE = 1.15;
    private static final double REACH = 2.7;
    private static final double SINKS = 0.06;
    private static final int APART_TICKS = 10;
    private static final int DRIES_TICKS = 30;
    private static final int FALLS_IN_TICKS = 40;
    private static final int FAR_BLOCKS = 40;
    private static final int HITS_TICKS = 7;
    private static final int LEAPS_TICKS = 70;
    private static final int LOSES_TICKS = 200;
    private static final int MIRRORS_TICKS = 50;
    private static final int PULLS_TICKS = 120;
    private static final int RESTS_TICKS = 26;
    private static final int SHOOTS_TICKS = 50;
    private static final int STARES_TICKS = 100;
    private static final int STUNNED_TICKS = 24;

    private final Set<String> known = new HashSet<>();
    private double across;
    private int dry;
    private boolean parried;
    private int away;
    private int hitAt = -APART_TICKS;
    private BlockPos lake = BlockPos.ZERO;
    private int rests = RESTS_TICKS;
    private int shoots;
    private int stanceSince;
    private int strikes = -1;
    private Vec3 stood = Vec3.ZERO;
    private int stunned;
    private int tricks = PULLS_TICKS;

    public enum Stance {
        MIRRORS(0),
        STARES(0),
        CLIMBS(34),
        FIGHTS(0),
        SINKS(44),
        BEATEN(70);

        private final int ticks;

        Stance(int ticks) {
            this.ticks = ticks;
        }

        public int ticks() {
            return ticks;
        }

        public boolean under() {
            return this == MIRRORS || this == STARES;
        }
    }

    public Reflection(EntityType<? extends Reflection> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.ATTACK_DAMAGE, 1).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.STEP_HEIGHT, 1).add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1);
    }

    static Reflection appears(ServerLevel level, BlockPos water, ServerPlayer owner) {
        Vec3 at = Vec3.atBottomCenterOf(water).add(0, 0.9, 0);
        return Works.spawn(level, Things.REFLECTION.get(), at, Compasses.yaw(at, owner.position()), each -> {
            each.entityData.set(OWNER, Optional.of(owner.getUUID()));
            each.lake = water.immutable();
            each.stood = owner.position();
            each.setNoGravity(true);
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (slot.getType() != EquipmentSlot.Type.ANIMAL_ARMOR) {
                    each.setItemSlot(slot, owner.getItemBySlot(slot).copy());
                    each.setDropChance(slot, 0);
                }
            }
        });
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER, Optional.empty());
        builder.define(STANCE, 0);
        builder.define(WAYS, 0);
    }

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

    public Optional<UUID> owner() {
        return entityData.get(OWNER);
    }

    public int ways() {
        return entityData.get(WAYS);
    }

    private void take(Stance stance) {
        entityData.set(STANCE, stance.ordinal());
        stanceSince = tickCount;
    }

    private Optional<ServerPlayer> mine() {
        return owner().map(id -> level().getPlayerByUUID(id)).filter(ServerPlayer.class::isInstance).map(ServerPlayer.class::cast).filter(player -> player.isAlive() && !player.isSpectator());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    public boolean isPushable() {
        return stance() == Stance.FIGHTS;
    }

    @Override
    public boolean isPickable() {
        return stance() == Stance.FIGHTS;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    private void sounds(SoundEvent what, float volume, float pitch) {
        level().playSound(null, getX(), getY(), getZ(), what, SoundSource.HOSTILE, volume, pitch);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        int since = tickCount - stanceSince;
        Optional<ServerPlayer> mine = mine();
        if (mine.isEmpty() && stance() != Stance.SINKS && stance() != Stance.BEATEN) {
            sinks();
            return;
        }
        switch (stance()) {
            case MIRRORS -> mirrors(mine.orElseThrow(), since);
            case STARES -> stares(mine.orElseThrow(), since);
            case CLIMBS -> {
                faces(mine.orElseThrow());
                if (since % 6 == 0) {
                    splashes(level, 12);
                }
                if (since >= Stance.CLIMBS.ticks()) {
                    setNoGravity(false);
                    take(Stance.FIGHTS);
                }
            }
            case FIGHTS -> fights(level, mine.orElseThrow());
            case SINKS, BEATEN -> {
                setNoGravity(true);
                setDeltaMovement(0, 0, 0);
                setPos(getX(), getY() - SINKS, getZ());
                if (since % 4 == 0) {
                    splashes(level, 8);
                }
                if (since >= stance().ticks()) {
                    discard();
                }
            }
        }
        if (stance() == Stance.FIGHTS && tickCount % 5 == 0) {
            level.sendParticles(ParticleTypes.FALLING_WATER, getX(), getY() + 1, getZ(), 2, 0.3, 0.5, 0.3, 0);
        }
    }

    private void splashes(ServerLevel level, int drops) {
        level.sendParticles(ParticleTypes.SPLASH, getX(), lake.getY() + 1, getZ(), drops, 0.4, 0.1, 0.4, 0.1);
        sounds(SoundEvents.PLAYER_SWIM, 0.6f, 0.8f);
    }

    private void faces(ServerPlayer player) {
        float yaw = Compasses.yaw(position(), player.position());
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private Vec3 side(ServerPlayer player) {
        Vec3 way = player.position().subtract(Vec3.atBottomCenterOf(lake)).multiply(1, 0, 1).normalize();
        return new Vec3(-way.z, 0, way.x);
    }

    private void mirrors(ServerPlayer player, int since) {
        across = Mth.clamp(player.position().subtract(stood).dot(side(player)), -ASIDE_MOST, ASIDE_MOST);
        Vec3 at = Vec3.atBottomCenterOf(lake).add(side(player).scale(across)).add(0, 0.9, 0);
        setPos(at);
        faces(player);
        setXRot(player.getXRot());
        if (StillWater.looksAt(player, this) && since > MIRRORS_TICKS) {
            stood = player.position();
            take(Stance.STARES);
            StillWater.says(player.server, "see");
        } else if (player.distanceTo(this) > StillWater.SEEN_BLOCKS) {
            discard();
        }
    }

    private void stares(ServerPlayer player, int since) {
        if (player.distanceTo(this) > StillWater.SEEN_BLOCKS) {
            discard();
        } else if (since > STARES_TICKS || since > APART_TICKS && player.position().subtract(stood).horizontalDistance() > MOVED) {
            take(Stance.CLIMBS);
            sounds(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1, 0.7f);
        }
    }

    private void fights(ServerLevel level, ServerPlayer player) {
        double far = player.distanceTo(this);
        away = far > FAR_BLOCKS || !LastEvening.night(level) ? away + 1 : 0;
        if (away > LOSES_TICKS) {
            sinks();
            return;
        }
        if (player.isCreative()) {
            getNavigation().stop();
            return;
        }
        boolean falls = isInWater() && dry > DRIES_TICKS;
        dry = isInWater() ? 0 : dry + 1;
        if (falls && tickCount - hitAt < FALLS_IN_TICKS && !known.contains(Ways.WATER)) {
            known.add(Ways.WATER);
            entityData.set(WAYS, known.size());
            hit(player);
            return;
        }
        getLookControl().setLookAt(player, 60, 60);
        rests = Math.max(0, rests - 1);
        shoots = Math.max(0, shoots - 1);
        tricks = Math.max(0, tricks - 1);
        if (stunned > 0) {
            stunned--;
            getNavigation().stop();
            return;
        }
        if (strikes >= 0) {
            if (strikes-- == 0) {
                strikes(player);
            }
            return;
        }
        if (far < REACH && rests == 0) {
            rests = RESTS_TICKS;
            strikes = HITS_TICKS;
            swing(InteractionHand.MAIN_HAND);
            return;
        }
        if (far > REACH * 2 && shoots == 0 && (known.contains(Ways.ARROW) || known.contains(Ways.THROWN)) && hasLineOfSight(player)) {
            shoots = SHOOTS_TICKS;
            shoots(level, player);
        }
        if (far > REACH * 2 && tricks == 0 && known.contains(Ways.HARPOON) && hasLineOfSight(player)) {
            tricks = PULLS_TICKS;
            Vec3 pull = position().subtract(player.position()).normalize().scale(1.4);
            player.push(pull.x, 0.35, pull.z);
            player.hurtMarked = true;
            sounds(SoundEvents.FISHING_BOBBER_RETRIEVE, 1.5f, 0.6f);
        } else if (far > REACH && far < 6 && tricks == 0 && known.contains(Ways.JUMP) && onGround()) {
            tricks = LEAPS_TICKS;
            Vec3 leap = player.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.55);
            setDeltaMovement(leap.x, 0.42, leap.z);
        }
        if (tickCount % 5 == 0) {
            getNavigation().moveTo(player, PACE);
        }
    }

    private void strikes(ServerPlayer player) {
        if (player.distanceTo(this) > REACH + 0.6) {
            return;
        }
        double damage = Mth.clamp(player.getAttributeValue(Attributes.ATTACK_DAMAGE) * Balance.get().reflection().share(), Balance.get().reflection().least(), Balance.get().reflection().most());
        if (player.hurt(damageSources().mobAttack(this), (float) damage)) {
            Vec3 push = player.position().subtract(position()).multiply(1, 0, 1).normalize().scale(known.contains(Ways.HAMMER) ? 1.4 : 0.35);
            player.push(push.x, known.contains(Ways.HAMMER) ? 0.5 : 0.15, push.z);
            player.hurtMarked = true;
        }
    }

    private void shoots(ServerLevel level, ServerPlayer player) {
        boolean arrow = known.contains(Ways.ARROW);
        Projectile thrown = arrow ? new Arrow(level, this, new ItemStack(Items.ARROW), new ItemStack(Items.BOW)) : new Snowball(level, this);
        if (thrown instanceof Arrow shot) {
            shot.setBaseDamage(Balance.get().reflection().shot());
        }
        Vec3 to = player.getEyePosition().subtract(getEyePosition());
        thrown.shoot(to.x, to.y + to.horizontalDistance() * 0.12, to.z, 1.6f, 2);
        level.addFreshEntity(thrown);
        sounds(arrow ? SoundEvents.ARROW_SHOOT : SoundEvents.SNOWBALL_THROW, 1, 0.9f);
        swing(InteractionHand.MAIN_HAND);
    }

    private void sinks() {
        getNavigation().stop();
        take(Stance.SINKS);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide()) {
            return false;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        Optional<ServerPlayer> mine = mine();
        if (stance() != Stance.FIGHTS || mine.isEmpty() || source.getEntity() != mine.get() || tickCount - hitAt < APART_TICKS) {
            return false;
        }
        hitAt = tickCount;
        ServerPlayer player = mine.get();
        List<String> ways = Ways.of(source, player);
        Optional<String> fresh = ways.stream().filter(way -> !known.contains(way)).findFirst();
        if (fresh.isEmpty()) {
            parries(player);
            return false;
        }
        known.add(fresh.get());
        entityData.set(WAYS, known.size());
        hit(player);
        return true;
    }

    private void parries(ServerPlayer player) {
        sounds(SoundEvents.SHIELD_BLOCK, 1, 1.1f);
        swing(InteractionHand.OFF_HAND);
        rests = 0;
        if (!parried) {
            parried = true;
            StillWater.says(player.server, "knows");
        }
    }

    private void hit(ServerPlayer player) {
        ServerLevel level = (ServerLevel) level();
        stunned = STUNNED_TICKS;
        strikes = -1;
        level.broadcastDamageEvent(this, damageSources().playerAttack(player));
        level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 1, getZ(), 40, 0.3, 0.5, 0.3, 0.2);
        sounds(SoundEvents.PLAYER_SPLASH, 1, 1.3f);
        sounds(SoundEvents.AMETHYST_BLOCK_CHIME, 2, 0.7f + known.size() * 0.15f);
        Vec3 back = position().subtract(player.position()).multiply(1, 0, 1).normalize().scale(0.5);
        setDeltaMovement(back.x, 0.25, back.z);
        int all = Balance.get().reflection().ways();
        if (known.size() >= all) {
            getNavigation().stop();
            take(Stance.BEATEN);
            StillWater.beaten(level, player, lake);
        } else if (known.size() == all - 1) {
            StillWater.says(player.server, "never");
        } else if (known.size() == 2) {
            StillWater.says(player.server, "surprised");
        }
    }
}
