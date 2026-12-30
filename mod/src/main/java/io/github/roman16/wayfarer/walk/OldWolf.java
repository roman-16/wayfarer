package io.github.roman16.wayfarer.walk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.Wayfarer;
import io.github.roman16.wayfarer.desert.Desert;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Trip;
import io.github.roman16.wayfarer.trip.Works;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = Wayfarer.MODID)
public final class OldWolf extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> GROWLS = SynchedEntityData.defineId(OldWolf.class, EntityDataSerializers.BOOLEAN);
    private static final double BACK_DEGREES = 110;
    private static final double BITE_BLOCKS = 2.2;
    private static final double CREEP_PACE = 0.9;
    private static final double FACED_DEGREES = 62;
    private static final double HESITATES_BLOCKS = 7;
    private static final double RUN_PACE = 1.75;
    private static final int CHECK_TICKS = 40;
    private static final int COMES_FROM = 1000;
    private static final int COMES_UNTIL = 7000;
    private static final int DAY_TICKS = 9000;
    private static final int FAR_BLOCKS = 72;
    private static final int FARTHEST = 34;
    private static final int FLEES_TICKS = 80;
    private static final int HESITATES_TICKS = 44;
    private static final int LOST_TICKS = 300;
    private static final int NEAREST = 12;
    private static final int NIGHT = 13000;
    private static final int OUT_BLOCKS = 384;
    private static final int PATH_TICKS = 10;

    private int flees;
    private int hesitates;
    private int lost;
    private int stalks;

    public OldWolf(EntityType<? extends OldWolf> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, 0.5).add(Attributes.FOLLOW_RANGE, 64);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GROWLS, false);
    }

    public boolean growls() {
        return entityData.get(GROWLS);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    public void hunt(int players) {
        Balance.Wolf balance = Balance.get().wolf();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(balance.health() + balance.healthPerPlayer() * (players - 1));
        setHealth(getMaxHealth());
    }

    private double turned(Player quarry) {
        Vec3 to = position().subtract(quarry.position()).multiply(1, 0, 1).normalize();
        Vec3 look = Vec3.directionFromRotation(0, quarry.getYHeadRot());
        return Math.toDegrees(Math.acos(Mth.clamp(to.dot(look), -1, 1)));
    }

    private boolean night() {
        return Math.floorMod(level().getDayTime(), (long) Level.TICKS_PER_DAY) >= NIGHT;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        List<ServerPlayer> near = level.getPlayers(player -> player.isAlive() && !player.isSpectator() && !player.isCreative() && player.distanceTo(this) < FAR_BLOCKS);
        boolean gives = Desert.of(level.getServer()).holds(getX(), getZ(), 1) || near.isEmpty();
        lost = gives ? lost + 1 : 0;
        if (lost > LOST_TICKS) {
            discard();
            return;
        }
        if (near.isEmpty()) {
            getNavigation().stop();
            return;
        }
        stalks++;
        ServerPlayer quarry = near.stream().max(Comparator.comparingDouble(this::turned)).orElseThrow();
        double away = distanceTo(quarry);
        double turned = turned(quarry);
        getLookControl().setLookAt(quarry, 30, 30);
        entityData.set(GROWLS, away < NEAREST && turned < FACED_DEGREES);
        if (flees > 0) {
            flees--;
            run(position().add(position().subtract(quarry.position()).multiply(1, 0, 1).normalize().scale(12)), RUN_PACE);
            return;
        }
        if (hesitates > 0) {
            hesitates--;
            getNavigation().stop();
            if (hesitates == 0 && away < NEAREST) {
                flees = FLEES_TICKS / 2;
            }
            return;
        }
        boolean strikes = (night() || stalks > DAY_TICKS || getLastHurtByMob() != null && tickCount - getLastHurtByMobTimestamp() < 600) && away < FARTHEST;
        if (strikes) {
            strike(level, quarry, away, turned);
        } else {
            stalk(quarry, away, turned);
        }
    }

    private void run(Vec3 to, double pace) {
        if (tickCount % PATH_TICKS == 0 || getNavigation().isDone()) {
            getNavigation().moveTo(to.x, to.y, to.z, pace);
        }
    }

    private void stalk(ServerPlayer quarry, double away, double turned) {
        double keeps = Mth.lerp(Math.min(1, stalks / (double) DAY_TICKS), FARTHEST, NEAREST);
        if (turned < FACED_DEGREES / 2 && away > keeps * 0.6) {
            getNavigation().stop();
        } else if (away < keeps * 0.6) {
            run(position().add(position().subtract(quarry.position()).multiply(1, 0, 1).normalize().scale(8)), RUN_PACE);
        } else if (away > keeps) {
            Vec3 behind = quarry.position().subtract(Vec3.directionFromRotation(0, quarry.getYHeadRot()).scale(keeps));
            run(behind, away > keeps * 1.6 ? RUN_PACE : CREEP_PACE);
        }
    }

    private void strike(ServerLevel level, ServerPlayer quarry, double away, double turned) {
        if (turned < FACED_DEGREES && away < HESITATES_BLOCKS) {
            hesitates = HESITATES_TICKS;
            playSound(Things.WOLF_GROWLS.get(), 1.4f, 0.7f);
            return;
        }
        if (away < BITE_BLOCKS + quarry.getBbWidth() / 2 && turned > FACED_DEGREES) {
            swing(InteractionHand.MAIN_HAND);
            quarry.hurt(damageSources().mobAttack(this), Balance.get().wolf().bite() * (1 + (float) Burden.more(level.getServer())));
            playSound(SoundEvents.WOLF_GROWL, 1.2f, 0.6f);
            flees = FLEES_TICKS;
            return;
        }
        if (turned > BACK_DEGREES || away < NEAREST) {
            run(quarry.position(), RUN_PACE);
        } else {
            Vec3 look = Vec3.directionFromRotation(0, quarry.getYHeadRot());
            Vec3 side = new Vec3(-look.z, 0, look.x).scale(Math.signum(position().subtract(quarry.position()).dot(new Vec3(-look.z, 0, look.x))));
            run(quarry.position().subtract(look.scale(8)).add(side.scale(6)), RUN_PACE);
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level && !Trip.of(level.getServer()).said("wolf.dead")) {
            Trip.of(level.getServer()).say("wolf.dead");
            ItemEntity fang = spawnAtLocation(new ItemStack(Things.WOLF_FANG.get()));
            if (fang != null) {
                fang.setUnlimitedLifetime();
            }
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return growls() ? Things.WOLF_GROWLS.get() : night() && random.nextInt(4) == 0 ? SoundEvents.WOLF_HOWL : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WOLF_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WOLF_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.65f + random.nextFloat() * 0.1f;
    }

    @Override
    protected void playStepSound(BlockPos at, BlockState state) {
        playSound(SoundEvents.WOLF_STEP, 0.15f, 0.8f);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("stalks", stalks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        stalks = tag.getInt("stalks");
    }

    @SubscribeEvent
    static void comes(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Trip trip = Trip.of(server);
        if (server.getTickCount() % CHECK_TICKS != 0 || Regions.done(server) == 0 || trip.said("wolf.dead")) {
            return;
        }
        ServerLevel level = server.overworld();
        long time = Math.floorMod(level.getDayTime(), (long) Level.TICKS_PER_DAY);
        long day = level.getDayTime() / Level.TICKS_PER_DAY;
        if (time < COMES_FROM || time > COMES_UNTIL || trip.said("wolf." + day)) {
            return;
        }
        level.getPlayers(player -> player.isAlive() && !player.isSpectator() && !player.isCreative() && open(level, player)).stream().findFirst().ifPresent(player -> {
            Vec3 behind = player.position().subtract(Vec3.directionFromRotation(0, player.getYHeadRot()).scale(FARTHEST + 6));
            BlockPos ground = Land.ground(level, Mth.floor(behind.x), Mth.floor(behind.z)).above();
            if (level.getFluidState(ground.below()).isEmpty()) {
                trip.say("wolf." + day);
                Works.spawn(level, Things.OLD_WOLF.get(), Vec3.atBottomCenterOf(ground), player.getYHeadRot(), wolf -> wolf.hunt(server.getPlayerCount()));
            }
        });
    }

    private static boolean open(ServerLevel level, ServerPlayer player) {
        return level.canSeeSky(player.blockPosition()) && Regions.all(level.getServer()).stream().flatMap(region -> region.beam().stream())
                .allMatch(beam -> Math.hypot(beam.getX() - player.getX(), beam.getZ() - player.getZ()) > OUT_BLOCKS) && !Desert.of(level.getServer()).holds(player.getX(), player.getZ(), 1.3);
    }
}
