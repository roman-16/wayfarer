package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.people.Person;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class Hook extends Entity {
    private static final EntityDataAccessor<Integer> CAUGHT = SynchedEntityData.defineId(Hook.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(Hook.class, EntityDataSerializers.INT);
    private static final double ARRIVED = 2.4;
    private static final double LIFT = 0.12;
    private static final double SPEED = 1.8;
    private static final int PULLS_TICKS = 40;

    private boolean back;
    private int pulled;

    public Hook(EntityType<? extends Hook> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(CAUGHT, 0);
        builder.define(OWNER, 0);
    }

    Hook cast(Player player) {
        entityData.set(OWNER, player.getId());
        Vec3 from = player.getEyePosition().add(player.getLookAngle().scale(0.6)).subtract(0, 0.2, 0);
        moveTo(from.x, from.y, from.z, player.getYRot(), player.getXRot());
        setDeltaMovement(player.getLookAngle().scale(SPEED));
        return this;
    }

    public Optional<Player> owner() {
        return level().getEntity(entityData.get(OWNER)) instanceof Player player ? Optional.of(player) : Optional.empty();
    }

    private Optional<LivingEntity> caught() {
        return level().getEntity(entityData.get(CAUGHT)) instanceof LivingEntity target ? Optional.of(target) : Optional.empty();
    }

    @Override
    public void tick() {
        super.tick();
        Optional<Player> owner = owner().filter(Player::isAlive);
        if (level().isClientSide()) {
            caught().ifPresentOrElse(target -> setPos(chest(target)), () -> setPos(position().add(getDeltaMovement())));
            return;
        }
        if (owner.isEmpty()) {
            discard();
            return;
        }
        Player player = owner.get();
        if (entityData.get(CAUGHT) != 0) {
            caught().filter(LivingEntity::isAlive).ifPresentOrElse(target -> pull(player, target), this::discard);
        } else if (back) {
            Vec3 home = player.getEyePosition().subtract(position());
            if (home.length() < SPEED * 1.2) {
                discard();
            }
            setDeltaMovement(home.normalize().scale(SPEED));
            setPos(position().add(getDeltaMovement()));
        } else {
            fly(player);
        }
    }

    private static Vec3 chest(LivingEntity target) {
        return target.position().add(0, target.getBbHeight() * 0.6, 0);
    }

    private static boolean spares(Player player, Entity target) {
        return target instanceof Player || target == player.getVehicle() || target instanceof Person || target instanceof Raven || target instanceof LostHorse || target instanceof TamableAnimal pet && pet.isTame() || target.hasPassenger(player);
    }

    private void fly(Player player) {
        Vec3 to = position().add(getDeltaMovement());
        HitResult wall = level().clip(new ClipContext(position(), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level(), this, position(), end, getBoundingBox().expandTowards(getDeltaMovement()).inflate(1), other -> other instanceof LivingEntity && other.isAlive() && !other.isSpectator() && !spares(player, other), 0.4f);
        if (hit != null && hit.getEntity() instanceof LivingEntity target) {
            target.hurt(damageSources().playerAttack(player), Balance.get().harpoon().hookDamage());
            level().playSound(null, target.blockPosition(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1, 0.9f);
            entityData.set(CAUGHT, target.getId());
            setPos(chest(target));
            return;
        }
        setPos(end);
        if (wall.getType() != HitResult.Type.MISS || end.distanceTo(player.getEyePosition()) > Balance.get().harpoon().reachBlocks()) {
            back = true;
            if (wall.getType() != HitResult.Type.MISS) {
                level().playSound(null, blockPosition(), SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 1, 0.9f);
            }
        }
    }

    private void pull(Player player, LivingEntity target) {
        setPos(chest(target));
        Vec3 way = player.position().subtract(target.position());
        if (++pulled > PULLS_TICKS || way.length() < ARRIVED + target.getBbWidth() / 2) {
            discard();
            return;
        }
        double gives = 1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        double strength = Balance.get().harpoon().pull() * gives;
        if (strength > 0) {
            target.setDeltaMovement(way.normalize().scale(strength).add(0, target.onGround() ? LIFT * gives : 0, 0));
            target.hurtMarked = true;
            target.resetFallDistance();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
