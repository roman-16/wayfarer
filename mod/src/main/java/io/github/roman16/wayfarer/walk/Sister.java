package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.TollGate;
import io.github.roman16.wayfarer.trip.Trip;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class Sister extends PathfinderMob {
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(Sister.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STANCE = SynchedEntityData.defineId(Sister.class, EntityDataSerializers.INT);
    private static final double BASH_DEGREES = 60;
    private static final double BASH_REACH = 3.2;
    private static final double BEHIND = 2.4;
    private static final double COVERS = 5.5;
    private static final double DASH = 0.95;
    private static final double DASH_FROM = 9;
    private static final double GUARDS_DEGREES = 100;
    private static final double KEEPS = 6;
    private static final double PACE = 1;
    private static final double TOUCH = 1.7;
    private static final int DRAWN_BLOCKS = 6;
    private static final int HEAL_TICKS = 10;
    private static final int STRIKES_APART = 5;
    private static final int WARNS_TICKS = 50;

    private Direction facing = Direction.NORTH;
    private boolean fighting;
    private int hits;
    private BlockPos home = BlockPos.ZERO;
    private Vec3 lunge = Vec3.ZERO;
    private int next;
    private UUID partner = Util.NIL_UUID;
    private int stanceSince;
    private int warned;

    public enum Role {
        BLADES,
        SHIELD
    }

    public enum Stance {
        STANDS(0),
        GUARDS(0),
        WINDS(15),
        DASHES(9),
        BASHES(6),
        OPEN(26),
        BEATEN(0);

        private final int ticks;

        Stance(int ticks) {
            this.ticks = ticks;
        }

        public int ticks() {
            return ticks;
        }
    }

    public Sister(EntityType<? extends Sister> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.KNOCKBACK_RESISTANCE, 0.6).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROLE, 0);
        builder.define(STANCE, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STANCE.equals(key)) {
            stanceSince = tickCount;
        }
    }

    public Role role() {
        return Role.values()[entityData.get(ROLE)];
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

    public void stands(Role role, BlockPos at, Direction looks, int players) {
        entityData.set(ROLE, role.ordinal());
        home = at;
        facing = looks;
        harden(players);
        dress();
    }

    private void dress() {
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Things.SHORT_BLADE.get()));
        setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(role() == Role.SHIELD ? Items.SHIELD : Things.SHORT_BLADE.get()));
        setDropChance(EquipmentSlot.MAINHAND, 0);
        setDropChance(EquipmentSlot.OFFHAND, 0);
    }

    public void pairs(Sister other) {
        partner = other.getUUID();
        other.partner = getUUID();
    }

    private void harden(int players) {
        Balance.Sisters balance = Balance.get().sisters();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue((role() == Role.SHIELD ? balance.shieldHealth() : balance.bladesHealth()) + balance.healthPerPlayer() * (Math.max(1, players) - 1));
        setHealth(getMaxHealth());
    }

    public boolean fights() {
        return fighting;
    }

    public boolean beaten() {
        return stance() == Stance.BEATEN;
    }

    private Optional<Sister> other() {
        return level() instanceof ServerLevel level && level.getEntity(partner) instanceof Sister sister && sister.isAlive() ? Optional.of(sister) : Optional.empty();
    }

    public boolean together() {
        return other().filter(sister -> !sister.beaten() && sister.distanceTo(this) < COVERS && hasLineOfSight(sister)).isPresent();
    }

    private boolean alone() {
        return other().filter(sister -> !sister.beaten()).isEmpty();
    }

    private double quick() {
        return alone() ? Balance.get().sisters().faster() : 1;
    }

    private List<ServerPlayer> foes() {
        return ((ServerLevel) level()).getPlayers(player -> player.isAlive() && !player.isSpectator() && !player.isCreative() && home.closerToCenterThan(player.position(), Balance.get().sisters().homeBlocks()));
    }

    public void challenged(ServerPlayer by) {
        if (Trip.of(by.server).said(TollGate.BEATEN) || fighting) {
            return;
        }
        int players = Math.max(1, foes().size());
        begins(players);
        other().ifPresent(sister -> sister.begins(players));
    }

    private void begins(int players) {
        fighting = true;
        harden(players);
        take(role() == Role.SHIELD ? Stance.GUARDS : Stance.STANDS);
        next = tickCount + Balance.get().sisters().restTicks();
        playSound(role() == Role.SHIELD ? SoundEvents.ARMOR_EQUIP_IRON.value() : SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.5f, 0.8f);
    }

    private static boolean drawn(Player player) {
        return player.getMainHandItem().getItem() instanceof SwordItem || player.getMainHandItem().getItem() instanceof AxeItem || player.getMainHandItem().is(Things.SHORT_BLADE.get());
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!fighting) {
            waits();
            return;
        }
        Optional<ServerPlayer> foe = foes().stream().min(Comparator.comparingDouble(this::distanceToSqr));
        if (foe.isEmpty()) {
            rests();
            other().ifPresent(Sister::rests);
            return;
        }
        if (beaten()) {
            getNavigation().stop();
            return;
        }
        if (role() == Role.SHIELD) {
            guards(foe.get());
        } else {
            strikes(foe.get());
        }
    }

    private void rests() {
        fighting = false;
        warned = 0;
        setTarget(null);
        take(Stance.STANDS);
    }

    private void waits() {
        boolean done = level() instanceof ServerLevel level && Trip.of(level.getServer()).said(TollGate.BEATEN);
        if (!position().closerThan(Vec3.atBottomCenterOf(home), 0.8)) {
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, PACE);
        } else {
            getNavigation().stop();
            setYRot(facing.toYRot());
        }
        if (tickCount % HEAL_TICKS == 0 && getHealth() < getMaxHealth()) {
            heal(2);
        }
        Optional<ServerPlayer> near = foes().stream().filter(player -> player.closerThan(this, DRAWN_BLOCKS * 2)).min(Comparator.comparingDouble(this::distanceToSqr));
        near.ifPresentOrElse(player -> getLookControl().setLookAt(player, 30, 30), () -> getLookControl().setLookAt(getX() + facing.getStepX() * 4.0, getEyeY(), getZ() + facing.getStepZ() * 4.0));
        if (done || role() != Role.SHIELD || Talks.about(this)) {
            return;
        }
        Optional<ServerPlayer> draws = near.filter(player -> player.closerThan(this, DRAWN_BLOCKS) && drawn(player) && hasLineOfSight(player));
        if (draws.isEmpty()) {
            warned = 0;
        } else if (warned == 0) {
            warned = tickCount;
            Talks.start(Talk.with(this).say(Voice.ELDER_SISTER, "sisters.wayfarer.warns"));
        } else if (tickCount - warned > WARNS_TICKS) {
            challenged(draws.get());
        }
    }

    private void turn(Vec3 to, double degrees) {
        float yaw = Mth.approachDegrees(getYRot(), Compasses.yaw(position(), to), (float) degrees);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private boolean over(Stance stance) {
        return tickCount - stanceSince >= stance.ticks() / quick();
    }

    private void go(Vec3 to, double pace) {
        getNavigation().moveTo(to.x, to.y, to.z, pace);
    }

    private void guards(ServerPlayer foe) {
        switch (stance()) {
            case WINDS -> {
                turn(foe.position(), 6);
                getNavigation().stop();
                if (over(Stance.WINDS)) {
                    bash();
                }
            }
            case BASHES -> {
                if (over(Stance.BASHES)) {
                    take(Stance.OPEN);
                }
            }
            case OPEN -> {
                getNavigation().stop();
                if (over(Stance.OPEN)) {
                    take(Stance.GUARDS);
                    next = tickCount + (int) (Balance.get().sisters().restTicks() / quick());
                }
            }
            default -> {
                double away = distanceTo(foe);
                if (away < BASH_REACH && tickCount >= next) {
                    take(Stance.WINDS);
                    playSound(SoundEvents.SHIELD_BLOCK, 1, 0.6f);
                    return;
                }
                Optional<Sister> sister = other().filter(each -> !each.beaten());
                if (sister.isPresent() && !together()) {
                    getLookControl().setLookAt(sister.get(), 40, 40);
                    getNavigation().moveTo(sister.get(), PACE * 1.1);
                    return;
                }
                Vec3 between = sister.map(each -> foe.position().add(each.position().subtract(foe.position()).normalize().scale(Math.min(3, foe.distanceTo(each) * 0.5)))).orElse(foe.position());
                if (between.distanceTo(position()) > 0.8) {
                    go(between, PACE * quick());
                } else {
                    getNavigation().stop();
                }
                turn(foe.position(), 14);
            }
        }
    }

    private void bash() {
        take(Stance.BASHES);
        playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.7f);
        setDeltaMovement(Vec3.directionFromRotation(0, getYRot()).scale(0.5));
        for (ServerPlayer player : foes()) {
            if (player.distanceTo(this) < BASH_REACH && Mth.degreesDifferenceAbs(Compasses.yaw(position(), player.position()), getYRot()) < BASH_DEGREES) {
                strike(player, Balance.get().sisters().bash());
                player.knockback(1.1, getX() - player.getX(), getZ() - player.getZ());
            }
        }
    }

    private void strikes(ServerPlayer foe) {
        switch (stance()) {
            case WINDS -> {
                getNavigation().stop();
                turn(foe.position(), 12);
                if (over(Stance.WINDS)) {
                    lunge = foe.position().subtract(position()).multiply(1, 0, 1).normalize().scale(DASH * Math.min(1.25, quick()));
                    hits = 0;
                    take(Stance.DASHES);
                    playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.6f, 1.6f);
                }
            }
            case DASHES -> {
                setDeltaMovement(lunge.x, getDeltaMovement().y, lunge.z);
                slash();
                if (over(Stance.DASHES)) {
                    setDeltaMovement(Vec3.ZERO);
                    take(Stance.OPEN);
                }
            }
            case OPEN -> {
                getNavigation().stop();
                if (over(Stance.OPEN)) {
                    take(Stance.STANDS);
                    next = tickCount + (int) (Balance.get().sisters().restTicks() * (together() ? 1 : 1.5) / quick());
                }
            }
            default -> {
                boolean sees = hasLineOfSight(foe);
                if (tickCount >= next && distanceTo(foe) < DASH_FROM && sees) {
                    take(Stance.WINDS);
                    playSound(SoundEvents.PLAYER_ATTACK_WEAK, 1, 0.6f);
                    return;
                }
                Optional<Sister> sister = other().filter(each -> !each.beaten());
                if (sister.isPresent()) {
                    Vec3 behind = sister.get().position().add(sister.get().position().subtract(foe.position()).multiply(1, 0, 1).normalize().scale(BEHIND));
                    if (behind.distanceTo(position()) > 1) {
                        go(behind, PACE * 1.15);
                    }
                } else if (distanceTo(foe) < KEEPS) {
                    go(position().add(position().subtract(foe.position()).multiply(1, 0, 1).normalize().scale(4)), PACE);
                } else if (!sees || distanceTo(foe) > DASH_FROM) {
                    go(foe.position(), PACE * quick());
                }
                turn(foe.position(), 14);
            }
        }
    }

    private void slash() {
        if (hits > 1 || hits == 1 && (tickCount - stanceSince) % STRIKES_APART != 0) {
            return;
        }
        for (ServerPlayer player : foes()) {
            if (player.distanceTo(this) < TOUCH) {
                hits++;
                player.invulnerableTime = 0;
                strike(player, Balance.get().sisters().slash());
                playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1.4f);
            }
        }
    }

    private void strike(ServerPlayer player, double damage) {
        player.hurt(damageSources().mobAttack(this), (float) (damage * (1 + Burden.more(getServer()))));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (level().isClientSide() || beaten() || !(source.getEntity() instanceof ServerPlayer player) || Trip.of(player.server).said(TollGate.BEATEN)) {
            return false;
        }
        if (!fighting) {
            Talks.stop(this);
            challenged(player);
        }
        if (role() == Role.SHIELD && stance() == Stance.GUARDS && Mth.degreesDifferenceAbs(Compasses.yaw(position(), source.getSourcePosition() == null ? player.position() : source.getSourcePosition()), getYRot()) < GUARDS_DEGREES) {
            clang(this);
            return false;
        }
        boolean covered = role() == Role.BLADES && stance() != Stance.OPEN && other().filter(sister -> sister.stance() == Stance.GUARDS && together()).isPresent();
        float hurts = covered ? amount * (float) Balance.get().sisters().covered() : amount;
        if (covered) {
            other().ifPresent(Sister::clang);
        }
        if (hurts >= getHealth()) {
            loses(player);
            return true;
        }
        return super.hurt(source, hurts);
    }

    private static void clang(Sister shield) {
        shield.playSound(SoundEvents.SHIELD_BLOCK, 1, 0.8f + shield.random.nextFloat() * 0.3f);
        if (shield.level() instanceof ServerLevel level) {
            Vec3 at = shield.position().add(Vec3.directionFromRotation(0, shield.getYRot()).scale(0.6)).add(0, 1.2, 0);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.2);
        }
    }

    private void loses(ServerPlayer by) {
        setHealth(1);
        take(Stance.BEATEN);
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        playSound(SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1.5f, 0.5f);
        boolean shield = role() == Role.SHIELD;
        if (alone()) {
            yields(by);
        } else {
            other().ifPresent(sister -> {
                sister.next = tickCount;
                Talks.start(Talk.with(this).say(shield ? Voice.ELDER_SISTER : Voice.YOUNGER_SISTER, shield ? "sisters.wayfarer.out.elder" : "sisters.wayfarer.out.younger").say(shield ? Voice.YOUNGER_SISTER : Voice.ELDER_SISTER, shield ? "sisters.wayfarer.angry.younger" : "sisters.wayfarer.angry.elder"));
            });
        }
    }

    private void yields(ServerPlayer by) {
        ServerLevel level = by.serverLevel();
        Trip.of(by.server).say(TollGate.BEATEN);
        Talks.stop(this);
        other().ifPresent(Talks::stop);
        Talks.start(Talk.with(this).say(Voice.YOUNGER_SISTER, "sisters.wayfarer.lost").say(Voice.ELDER_SISTER, "sisters.wayfarer.lost.more").say(Voice.YOUNGER_SISTER, "sisters.wayfarer.take").then(() -> {
            for (int each = 0; each < 2; each++) {
                ItemStack blade = new ItemStack(Things.SHORT_BLADE.get());
                if (!by.getInventory().add(blade)) {
                    by.drop(blade, false);
                }
            }
            level.playSound(null, by.blockPosition(), SoundEvents.ITEM_PICKUP, getSoundSource(), 0.6f, 0.8f);
            stop();
            other().ifPresent(Sister::stop);
        }).say(Voice.ELDER_SISTER, "sisters.wayfarer.pass"));
    }

    private void stop() {
        fighting = false;
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        if (role() == Role.BLADES) {
            setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
        take(Stance.STANDS);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer visitor) {
            TollGate.greet(this, visitor);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    @Override
    public boolean isPushable() {
        return !beaten() && super.isPushable();
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable(role() == Role.SHIELD ? "voice.wayfarer.elder_sister" : "voice.wayfarer.younger_sister");
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("facing", facing.get2DDataValue());
        tag.put("home", NbtUtils.writeBlockPos(home));
        tag.putUUID("partner", partner);
        tag.putString("role", role().name());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("role")) {
            facing = Direction.from2DDataValue(tag.getInt("facing"));
            home = NbtUtils.readBlockPos(tag, "home").orElse(blockPosition());
            partner = tag.getUUID("partner");
            entityData.set(ROLE, Role.valueOf(tag.getString("role")).ordinal());
        }
    }
}
