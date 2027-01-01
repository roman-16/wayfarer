package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.people.Person;
import io.github.roman16.wayfarer.people.Rounds;
import io.github.roman16.wayfarer.region.Region.Shard;
import io.github.roman16.wayfarer.talk.Talk;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.talk.Voice;
import io.github.roman16.wayfarer.trip.Campfires;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Dark;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import io.github.roman16.wayfarer.walk.Burden;
import io.github.roman16.wayfarer.walk.Hook;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Duelist extends PathfinderMob {
    private static final EntityDataAccessor<Integer> SLIPS = SynchedEntityData.defineId(Duelist.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STANCE = SynchedEntityData.defineId(Duelist.class, EntityDataSerializers.INT);
    private static final double ABOVE = 0.9;
    private static final double CUT_DEGREES = 70;
    private static final double CUT_REACH = 3.3;
    private static final double FRONT_DEGREES = 95;
    private static final double LUNGE = 0.75;
    private static final double NEAR = 2.7;
    private static final double SHOVE_REACH = 4;
    private static final int APART_TICKS = 8;
    private static final int COURT_BLOCKS = 32;
    private static final int COURT_UP = 7;
    private static final int GIVES_UP_TICKS = 200;
    private static final int HEARD_BLOCKS = 32;
    private static final int SLIPS_MOST = 3;

    private Direction facing = Direction.NORTH;
    private int hitAt = -APART_TICKS;
    private BlockPos home = BlockPos.ZERO;
    private int lonely;
    private int next;
    private int stanceSince;

    public enum Stance {
        GUARDS(0),
        WINDS(14),
        CUTS(7),
        OPEN(24),
        GRABS(26),
        SHOVES(10),
        BEATEN(0);

        private final int ticks;

        Stance(int ticks) {
            this.ticks = ticks;
        }

        public int ticks() {
            return ticks;
        }
    }

    public Duelist(EntityType<? extends Duelist> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1);
    }

    static Optional<Duelist> in(ServerLevel level, Frame town) {
        return level.getEntitiesOfClass(Duelist.class, new AABB(stands(town)).inflate(COURT_BLOCKS * 2), Entity::isAlive).stream().findFirst();
    }

    private static BlockPos stands(Frame town) {
        return Court.stands(town);
    }

    static void stands(Person lord) {
        if (!(lord.level() instanceof ServerLevel level) || lord.isRemoved()) {
            return;
        }
        Frame town = Castle.of(level.getServer()).lived().orElseThrow();
        Duelist duelist = Works.spawn(level, Things.DUELIST.get(), lord.position(), lord.getYRot(), each -> {
            each.home = stands(town);
            each.facing = town.front();
            each.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            each.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            each.setDropChance(EquipmentSlot.MAINHAND, 0);
            each.setDropChance(EquipmentSlot.OFFHAND, 0);
            each.next = Balance.get().castle().restTicks() * 2;
        });
        duelist.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 1.5f, 0.8f);
        Rounds.gone(lord);
        Courtiers.gather(level, town);
        duelist.crowd("starts");
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SLIPS, 0);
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

    public int slips() {
        return entityData.get(SLIPS);
    }

    public boolean crowned() {
        return slips() < SLIPS_MOST;
    }

    public Stance stance() {
        return Stance.values()[entityData.get(STANCE)];
    }

    public float stanceTicks(float partial) {
        return tickCount - stanceSince + partial;
    }

    void take(Stance stance) {
        entityData.set(STANCE, stance.ordinal());
        stanceSince = tickCount;
    }

    private boolean over(Stance stance) {
        return tickCount - stanceSince >= stance.ticks();
    }

    private List<ServerPlayer> foes() {
        return ((ServerLevel) level()).getPlayers(player -> player.isAlive() && !player.isSpectator() && !player.isCreative() && home.closerToCenterThan(player.position(), COURT_BLOCKS) && Math.abs(player.getY() - home.getY()) < COURT_UP);
    }

    private void crowd(String line) {
        Talks.narrate(((ServerLevel) level()).getPlayers(player -> player.distanceTo(this) < HEARD_BLOCKS), "duel.wayfarer." + line);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        Castle castle = Castle.of(level.getServer());
        if (castle.lived().isEmpty()) {
            discard();
            return;
        }
        castle.crown(blockPosition());
        if (stance() == Stance.BEATEN) {
            getNavigation().stop();
            if (castle.shard() == Shard.TAKEN && tickCount - stanceSince > GIVES_UP_TICKS / 2 || CrownFall.lying(level, castle.lived().get()).isEmpty()) {
                ends();
            }
            return;
        }
        Optional<ServerPlayer> foe = foes().stream().min(Comparator.comparingDouble(this::distanceToSqr));
        lonely = foe.isPresent() ? 0 : lonely + 1;
        if (castle.shard() == Shard.TAKEN || lonely > GIVES_UP_TICKS || Court.hour(level, castle) != Court.Hour.COURT) {
            ends();
            return;
        }
        if (foe.isEmpty()) {
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1);
            return;
        }
        fights(foe.get());
    }

    private void ends() {
        ServerLevel level = (ServerLevel) level();
        Talks.stop(this);
        Works.spawn(level, Things.PERSON.get(), position(), getYRot(), lord -> lord.who(Person.Who.LORD));
        discard();
    }

    private void turn(Vec3 to, double degrees) {
        float yaw = Mth.approachDegrees(getYRot(), Compasses.yaw(position(), to), (float) degrees);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private int rest() {
        return Balance.get().castle().restTicks() * (SLIPS_MOST + 1 - slips()) / (SLIPS_MOST + 1);
    }

    private void fights(ServerPlayer foe) {
        Balance.Castle balance = Balance.get().castle();
        switch (stance()) {
            case WINDS -> {
                getNavigation().stop();
                turn(foe.position(), balance.turns() / 2);
                if (over(Stance.WINDS)) {
                    take(Stance.CUTS);
                    cuts();
                }
            }
            case CUTS -> {
                if (over(Stance.CUTS)) {
                    take(Stance.OPEN);
                }
            }
            case OPEN, GRABS, SHOVES -> {
                getNavigation().stop();
                if (over(stance())) {
                    take(Stance.GUARDS);
                    next = tickCount + rest();
                }
            }
            default -> {
                turn(foe.position(), balance.turns());
                if (distanceTo(foe) > NEAR) {
                    getNavigation().moveTo(foe, 1);
                } else {
                    getNavigation().stop();
                    if (tickCount >= next) {
                        take(Stance.WINDS);
                        playSound(SoundEvents.PLAYER_ATTACK_WEAK, 1, 0.6f);
                    }
                }
            }
        }
    }

    private void cuts() {
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        setDeltaMovement(ahead.scale(LUNGE));
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.8f);
        for (ServerPlayer player : foes()) {
            if (player.distanceTo(this) < CUT_REACH && Mth.degreesDifferenceAbs(Compasses.yaw(position(), player.position()), getYRot()) < CUT_DEGREES) {
                player.hurt(damageSources().mobAttack(this), (float) (Balance.get().castle().cut() * (1 + Burden.more(getServer()))));
            }
        }
    }

    private void shoves() {
        take(Stance.SHOVES);
        playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.4f, 0.7f);
        for (ServerPlayer player : foes()) {
            if (player.distanceTo(this) < SHOVE_REACH) {
                player.knockback(1.3, getX() - player.getX(), getZ() - player.getZ());
                player.hurtMarked = true;
            }
        }
    }

    private boolean good(DamageSource source, ServerPlayer player) {
        if (stance() == Stance.OPEN || stance() == Stance.GRABS) {
            return true;
        }
        Vec3 from = source.getSourcePosition() == null ? player.position() : source.getSourcePosition();
        boolean behind = Mth.degreesDifferenceAbs(Compasses.yaw(position(), from), getYRot()) > FRONT_DEGREES;
        boolean above = player.getY() > getY() + ABOVE;
        boolean heavy = source.getDirectEntity() == player && player.getMainHandItem().is(Things.GIANTS_HAMMER.get()) || source.getDirectEntity() instanceof Hook;
        return behind || above || heavy;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (level().isClientSide() || stance() == Stance.BEATEN || stance() == Stance.SHOVES || !(source.getEntity() instanceof ServerPlayer player) || tickCount - hitAt < APART_TICKS) {
            return false;
        }
        if (!good(source, player)) {
            clang();
            return false;
        }
        hitAt = tickCount;
        slip(player);
        return true;
    }

    private void clang() {
        playSound(SoundEvents.SHIELD_BLOCK, 1, 0.8f + random.nextFloat() * 0.3f);
        Vec3 at = position().add(Vec3.directionFromRotation(0, getYRot()).scale(0.6)).add(0, 1.2, 0);
        ((ServerLevel) level()).sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.2);
    }

    private void slip(ServerPlayer by) {
        boolean again = stance() == Stance.GRABS;
        int slips = slips() + 1;
        entityData.set(SLIPS, slips);
        playSound(SoundEvents.PLAYER_HURT, 1, 0.8f);
        playSound(SoundEvents.ARMOR_EQUIP_GOLD.value(), 2, 0.7f + slips * 0.15f);
        level().playSound(null, blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 2, 0.9f);
        crowd("slip." + slips);
        if (slips >= SLIPS_MOST) {
            loses(by);
        } else if (again) {
            shoves();
        } else {
            take(Stance.GRABS);
        }
    }

    private void loses(ServerPlayer by) {
        take(Stance.BEATEN);
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        Vec3 away = position().subtract(by.position()).multiply(1, 0, 1).normalize();
        CrownFall.drop((ServerLevel) level(), getEyePosition(), new Vec3(-away.z, 0, away.x).scale(0.25));
        Talks.start(Talk.with(this).reach(HEARD_BLOCKS).say(Voice.LORD, "lord.wayfarer.beaten"));
    }

    static void sends(ServerPlayer player) {
        ServerLevel level = player.server.overworld();
        player.setHealth(player.getMaxHealth() / 2);
        player.clearFire();
        PacketDistributor.sendToPlayer(player, new Dark(Court.DARK_TICKS, false));
        Court.later(Court.DARK_TICKS, () -> {
            Campfires.last(player).ifPresent(level::getChunkAt);
            Campfires.last(player).flatMap(fire -> Campfires.beside(level, fire)).ifPresentOrElse(at -> player.teleportTo(level, at.x, at.y, at.z, player.getYRot(), 0),
                    () -> Castle.of(player.server).standing().ifPresent(town -> Court.bring(level, town, List.of(player))));
            Talks.narrate(List.of(player), "duel.wayfarer.lost");
        });
    }

    @Override
    public boolean isPushable() {
        return stance() != Stance.BEATEN && super.isPushable();
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("voice.wayfarer.lord");
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @EventBusSubscriber(modid = Wayfarer.MODID)
    static final class Mercy {
        private Mercy() {}

        @SubscribeEvent
        static void spares(LivingDamageEvent.Pre event) {
            if (event.getEntity() instanceof ServerPlayer player && event.getSource().getEntity() instanceof Duelist && event.getNewDamage() >= player.getHealth()) {
                event.setNewDamage(0);
                sends(player);
            }
        }
    }
}
