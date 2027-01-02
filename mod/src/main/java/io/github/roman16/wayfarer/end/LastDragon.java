package io.github.roman16.wayfarer.end;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.Things;
import io.github.roman16.wayfarer.dragon.PassingDragon;
import io.github.roman16.wayfarer.dragon.Scorch;
import io.github.roman16.wayfarer.region.Regions;
import io.github.roman16.wayfarer.talk.Talks;
import io.github.roman16.wayfarer.trip.Compasses;
import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.walk.MusicBoxItem;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class LastDragon extends Mob implements Enemy {
    private static final EntityDataAccessor<Float> LOOK = SynchedEntityData.defineId(LastDragon.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> STANCE = SynchedEntityData.defineId(LastDragon.class, EntityDataSerializers.INT);
    private static final double BITE_BLOCKS = 7.5;
    private static final double BLIND_FROM = 25;
    private static final double BLIND_TO = 165;
    private static final double BREATH_BLOCKS = 17;
    private static final double BREATH_DEGREES = 24;
    private static final double CIRCLES = 0.7;
    private static final double CLIMB = 0.7;
    private static final double DIVES = 1.1;
    private static final double HEAD_BLOCKS = 5;
    private static final double SMELLS_BLOCKS = 4.5;
    private static final double SWEEP_BLOCKS = 7.5;
    private static final double TURNS = 3.2;
    private static final double WALKS = 0.17;
    private static final int ABOVE = 30;
    private static final int AGAIN_TICKS = 90;
    private static final int CANOPY_BLOCKS = 4;
    private static final int CHECK_TICKS = 10;
    private static final int COOLS_TICKS = 24;
    private static final int CRUSHES_UP = 11;
    private static final int DIVES_BLOCKS = 48;
    private static final int FLAP_TICKS = 24;
    private static final int HIDES_TICKS = 110;
    private static final int LANDS_BLOCKS = 12;
    private static final int LANDS_FARTHEST = 24;
    private static final int LIES_BLOCKS = 6;
    private static final int LOOK_DEGREES = 60;
    private static final int PHASES = 3;
    private static final int ROUND_BLOCKS = 34;
    private static final int SCORCH_BLOCKS = 5;
    private static final int STEP_TICKS = 18;
    private static final int STRUCK_LEAST = 4;
    private static final int STRUCK_TICKS = 50;

    private final Deque<Integer> struck = new ArrayDeque<>();
    private Vec3 aim = Vec3.ZERO;
    private int cools;
    private int dived;
    private float least = 1;
    private Vec3 from = Vec3.ZERO;
    private int grounded;
    private Vec3 heard;
    private int hidden;
    private double loud;
    private int phase = 1;
    private boolean soothed;
    private int stanceSince;
    private Vec3 to = Vec3.ZERO;
    private Vec3 way = Vec3.ZERO;

    public enum Stance {
        FLIES(0),
        DIVES(0),
        LANDS(46),
        PROWLS(0),
        BITES(26),
        BREATHES(60),
        SWEEPS(34),
        HOLDS(110),
        RISES(50),
        FALLS(40),
        LIES(0),
        DIES(90),
        LEAVES(160);

        private final int ticks;

        Stance(int ticks) {
            this.ticks = ticks;
        }

        public int ticks() {
            return ticks;
        }

        public boolean aloft() {
            return this == FLIES || this == DIVES || this == LANDS || this == RISES || this == LEAVES;
        }
    }

    public LastDragon(EntityType<? extends LastDragon> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
        setNoGravity(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.ATTACK_DAMAGE, 1).add(Attributes.FOLLOW_RANGE, 64).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK, 0f);
        builder.define(STANCE, Stance.FLIES.ordinal());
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

    public float look() {
        return entityData.get(LOOK);
    }

    private void take(Stance stance) {
        entityData.set(STANCE, stance.ordinal());
        stanceSince = tickCount;
    }

    void comes(BlockPos above, int players) {
        Balance.End balance = Balance.get().end();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(balance.health() + balance.healthPerPlayer() * Math.max(0, players - 1));
        setHealth(getMaxHealth());
        moveTo(above.getX() + ROUND_BLOCKS, above.getY(), above.getZ(), 0, 0);
    }

    private void sounds(SoundEvent what, float volume, float pitch) {
        level().playSound(null, getX(), getY(), getZ(), what, SoundSource.HOSTILE, volume, pitch);
    }

    private void says(String line) {
        LastFight.says(getServer(), line);
    }

    private double strong(double damage) {
        return damage * getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    private double sharp() {
        return 0.5 + 0.5 * Regions.carried(getServer()) / Regions.all(getServer()).size();
    }

    @Override
    public void travel(Vec3 wanted) {}

    @Override
    protected void registerGoals() {}

    @Override
    public void checkDespawn() {}

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {}

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    @Override
    public boolean isPickable() {
        return !stance().aloft() && super.isPickable();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (tickCount % PassingDragon.AWAKE_TICKS == 0) {
            PassingDragon.awake(level, chunkPosition());
        }
        int since = tickCount - stanceSince;
        List<ServerPlayer> near = LastFight.hunters(level);
        cools = Math.max(0, cools - 1);
        switch (stance()) {
            case FLIES -> flies(level, near);
            case DIVES -> dives(level, since);
            case LANDS -> lands(level, since);
            case PROWLS -> prowls(level, near);
            case BITES -> bites(near, since);
            case BREATHES -> breathes(level, near, since);
            case SWEEPS -> sweeps(near, since);
            case HOLDS -> holds(near, since);
            case RISES -> rises(level, since);
            case FALLS -> falls(level, since);
            case LIES -> {}
            case DIES -> {
                if (since == Stance.DIES.ticks()) {
                    LastFight.killed(level);
                }
            }
            case LEAVES -> {
                glides(way.scale(DIVES).add(0, CLIMB * 0.6, 0));
                if (since > Stance.LEAVES.ticks()) {
                    discard();
                }
            }
        }
        if (stance().aloft() && tickCount % FLAP_TICKS == 0) {
            sounds(SoundEvents.ENDER_DRAGON_FLAP, 5, 0.8f + random.nextFloat() * 0.3f);
        }
    }

    private void glides(Vec3 by) {
        setPos(position().add(by));
        float yaw = Mth.approachDegrees(getYRot(), Compasses.yaw(Vec3.ZERO, by), 8);
        faces(yaw);
        setXRot((float) -Math.toDegrees(Math.atan2(by.y, Math.max(0.1, by.horizontalDistance()))));
    }

    private void faces(float yaw) {
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private double canopy(double x, double z) {
        return level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
    }

    private void flies(ServerLevel level, List<ServerPlayer> near) {
        Vec3 middle = !LastFight.rages() || near.isEmpty() ? Vec3.atCenterOf(LastFight.wood()) : near.stream().map(ServerPlayer::position).reduce(Vec3::add).orElseThrow().scale(1.0 / near.size());
        Vec3 off = position().subtract(middle).multiply(1, 0, 1);
        Vec3 round = off.length() > ROUND_BLOCKS * 1.5 ? off.normalize().scale(-1) : new Vec3(-off.z, 0, off.x).normalize().add(off.normalize().scale(Mth.clamp((ROUND_BLOCKS - off.length()) / ROUND_BLOCKS, -1, 1))).normalize();
        float yaw = Mth.approachDegrees(getYRot(), Compasses.yaw(Vec3.ZERO, round), (float) TURNS);
        double wanted = canopy(middle.x, middle.z) + ABOVE;
        glides(Vec3.directionFromRotation(0, yaw).scale(CIRCLES).add(0, Mth.clamp(wanted - getY(), -CLIMB, CLIMB), 0));
        if (!LastFight.rages() || near.isEmpty()) {
            return;
        }
        if (tickCount % CHECK_TICKS != 0) {
            return;
        }
        Optional<ServerPlayer> seen = near.stream().filter(this::sees).min(Comparator.comparingDouble(this::distanceToSqr));
        hidden = seen.isPresent() ? 0 : hidden + CHECK_TICKS;
        if (seen.isPresent() && cools == 0) {
            aim = seen.get().position();
            way = aim.subtract(position()).multiply(1, 0, 1).normalize();
            dived = 0;
            take(Stance.DIVES);
            sounds(SoundEvents.ENDER_DRAGON_GROWL, 8, 1);
            says("seen");
        } else if (hidden >= HIDES_TICKS) {
            comesDown(level, near);
        } else if (hidden == HIDES_TICKS / 2) {
            says("lost");
        }
    }

    private boolean sees(ServerPlayer player) {
        return level().canSeeSky(BlockPos.containing(player.getEyePosition()).above()) && canopy(player.getX(), player.getZ()) <= player.getY() + CANOPY_BLOCKS && player.position().subtract(position()).horizontalDistance() < Balance.get().end().seesBlocks() * sharp();
    }

    private void comesDown(ServerLevel level, List<ServerPlayer> near) {
        ServerPlayer prey = near.get(random.nextInt(near.size()));
        Vec3 side = position().subtract(prey.position()).multiply(1, 0, 1).normalize();
        Vec3 best = null;
        double least = Double.MAX_VALUE;
        for (int out = LANDS_BLOCKS; out <= LANDS_FARTHEST; out += LIES_BLOCKS) {
            for (int turn = 0; turn < 360; turn += 30) {
                Vec3 column = prey.position().add(side.yRot(turn * Mth.DEG_TO_RAD).scale(out));
                BlockPos ground = Land.ground(level, Mth.floor(column.x), Mth.floor(column.z));
                double rough = steep(level, ground) + (out - LANDS_BLOCKS) / 2.0 + Math.abs(ground.getY() - prey.getY()) / 2 + (level.getFluidState(ground).isEmpty() ? 0 : 16) + (Wild.made(level, ground.above(3), 3, 2, 4).isEmpty() ? 0 : 24);
                if (rough < least) {
                    least = rough;
                    best = new Vec3(ground.getX() + 0.5, ground.getY() + 1, ground.getZ() + 0.5);
                }
            }
        }
        from = position();
        to = best;
        heard = null;
        take(Stance.LANDS);
        sounds(SoundEvents.ENDER_DRAGON_GROWL, 6, 0.7f);
        says("down");
    }

    private static double steep(ServerLevel level, BlockPos ground) {
        double steep = 0;
        for (int dx = -LIES_BLOCKS; dx <= LIES_BLOCKS; dx += LIES_BLOCKS / 2) {
            for (int dz = -LIES_BLOCKS; dz <= LIES_BLOCKS; dz += LIES_BLOCKS / 2) {
                steep += Math.abs(Land.ground(level, ground.getX() + dx, ground.getZ() + dz).getY() - ground.getY());
            }
        }
        return steep / 4;
    }

    private void dives(ServerLevel level, int since) {
        double along = position().subtract(aim).multiply(1, 0, 1).dot(way);
        double wanted = Math.max(canopy(getX() + way.x * 8, getZ() + way.z * 8), aim.y) + (along < DIVES_BLOCKS ? 9 : ABOVE);
        glides(way.scale(DIVES).add(0, Mth.clamp(wanted - getY(), -CLIMB * 1.4, CLIMB), 0));
        if (along > -SCORCH_BLOCKS * 3 && along < SCORCH_BLOCKS * 3 && dived++ % (int) Math.ceil(SCORCH_BLOCKS / DIVES) == 0) {
            sounds(SoundEvents.ENDER_DRAGON_SHOOT, 5, 0.8f);
            Vec3 at = position().add(way.scale(HEAD_BLOCKS));
            Scorch scorch = new Scorch(Things.SCORCH.get(), level);
            scorch.setPos(at.x, Land.ground(level, Mth.floor(at.x), Mth.floor(at.z)).getY() + 1, at.z);
            level.addFreshEntity(scorch);
        }
        if (along > DIVES_BLOCKS || since > 200) {
            cools = AGAIN_TICKS;
            take(Stance.FLIES);
        }
    }

    private void lands(ServerLevel level, int since) {
        float share = Mth.clamp(since / (float) Stance.LANDS.ticks(), 0, 1);
        double eased = Mth.smoothstep(share);
        Vec3 over = to.add(0, 14, 0);
        Vec3 at = from.lerp(over, eased).lerp(over.lerp(to, eased), eased);
        Vec3 flown = at.subtract(position());
        setPos(at);
        setXRot(0);
        if (flown.horizontalDistance() > 0.05) {
            faces(Mth.approachDegrees(getYRot(), Compasses.yaw(Vec3.ZERO, flown), 6));
        }
        if (since == Stance.LANDS.ticks() * 2 / 3) {
            crushes(level, 6, 20);
        }
        if (since >= Stance.LANDS.ticks()) {
            grounded = 0;
            struck.clear();
            least = Math.max(1, getMaxHealth() * (PHASES - phase) / PHASES);
            take(Stance.PROWLS);
            sounds(SoundEvents.RAVAGER_STEP, 5, 0.5f);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.3, getZ(), 30, 3, 0.3, 3, 0.03);
            says("listens");
        }
    }

    private void crushes(ServerLevel level, int wide, int up) {
        for (BlockPos at : Wild.breaks(level, BlockPos.containing(to.equals(Vec3.ZERO) || stance() != Stance.LANDS ? position() : to), wide, up)) {
            if (random.nextInt(4) == 0) {
                level.levelEvent(2001, at, Block.getId(level.getBlockState(at)));
            }
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16);
        }
    }

    void hears(Vec3 at, double blocks) {
        Stance now = stance();
        double away = at.subtract(position()).horizontalDistance();
        if (now.aloft() || now == Stance.LIES || now == Stance.DIES || now == Stance.FALLS || away > blocks * sharp() || heard != null && blocks < loud) {
            return;
        }
        heard = at;
        loud = blocks;
    }

    private float aside(Vec3 at) {
        return Mth.wrapDegrees(Compasses.yaw(position(), at) - getYRot());
    }

    private boolean blind(Vec3 at) {
        float aside = aside(at);
        return aside > BLIND_FROM && aside < BLIND_TO;
    }

    private boolean notices(ServerPlayer player) {
        double away = player.position().subtract(position()).horizontalDistance();
        boolean smells = away < SMELLS_BLOCKS && Math.abs(aside(player.position())) < 50;
        return !blind(player.position()) && (smells || away < LastFight.loudness(player) * sharp());
    }

    private void prowls(ServerLevel level, List<ServerPlayer> near) {
        if (getHealth() <= least) {
            if (phase >= PHASES) {
                take(Stance.FALLS);
                sounds(SoundEvents.ENDER_DRAGON_HURT, 8, 0.6f);
            } else {
                phase++;
                up(level);
            }
            return;
        }
        if (++grounded > Balance.get().end().groundSeconds() * 20) {
            up(level);
            return;
        }
        if (!soothed && near.stream().anyMatch(player -> MusicBoxItem.plays(player) && player.distanceTo(this) < Balance.get().musicBox().calmBlocks())) {
            soothed = true;
            take(Stance.HOLDS);
            return;
        }
        struck.removeIf(at -> tickCount - at > STRUCK_TICKS);
        if (struck.size() >= STRUCK_LEAST && cools == 0) {
            struck.clear();
            take(Stance.SWEEPS);
            sounds(SoundEvents.ENDER_DRAGON_GROWL, 5, 1.3f);
            return;
        }
        Optional<ServerPlayer> prey = near.stream().filter(this::notices).min(Comparator.comparingDouble(this::distanceToSqr));
        if (prey.isPresent()) {
            heard = prey.get().position();
            loud = Noises.LOUD;
            if (attacks(prey.get())) {
                return;
            }
        }
        walks(level);
    }

    private boolean attacks(ServerPlayer prey) {
        float aside = Math.abs(aside(prey.position()));
        double away = prey.position().subtract(position()).horizontalDistance();
        if (cools > 0 || aside > 40) {
            return false;
        }
        if (away < BITE_BLOCKS) {
            take(Stance.BITES);
            sounds(SoundEvents.ENDER_DRAGON_AMBIENT, 4, 1.3f);
            return true;
        }
        if (away < BREATH_BLOCKS) {
            aim = prey.position();
            take(Stance.BREATHES);
            sounds(SoundEvents.ENDER_DRAGON_GROWL, 5, 1.5f);
            return true;
        }
        return false;
    }

    private void walks(ServerLevel level) {
        if (heard == null) {
            entityData.set(LOOK, tickCount % 50 == 0 ? (random.nextFloat() - 0.5f) * 2 * LOOK_DEGREES : look());
            if (tickCount % 70 == 0) {
                sounds(SoundEvents.ENDER_DRAGON_AMBIENT, 1.5f, 0.6f);
            }
            if (random.nextInt(90) == 0) {
                heard = position().add(Vec3.directionFromRotation(0, getYRot() + random.nextInt(160) - 80).scale(10));
                loud = 1;
            }
            return;
        }
        float aside = aside(heard);
        entityData.set(LOOK, Mth.clamp(aside, -LOOK_DEGREES, LOOK_DEGREES));
        faces(Mth.approachDegrees(getYRot(), Compasses.yaw(position(), heard), (float) TURNS));
        double away = heard.subtract(position()).horizontalDistance();
        if (away < HEAD_BLOCKS + 1) {
            if (Math.abs(aside) < 20) {
                heard = null;
                loud = 0;
            }
            return;
        }
        if (Math.abs(aside) < 75) {
            Vec3 step = Vec3.directionFromRotation(0, getYRot()).scale(WALKS);
            double y = Land.ground(level, Mth.floor(getX() + step.x), Mth.floor(getZ() + step.z)).getY() + 1;
            setPos(getX() + step.x, getY() + Mth.clamp(y - getY(), -0.3, 0.3), getZ() + step.z);
            if (tickCount % STEP_TICKS == 0) {
                sounds(SoundEvents.RAVAGER_STEP, 2.5f, 0.6f);
                crushes(level, 3, CRUSHES_UP);
            }
        }
    }

    private void strikes(LivingEntity other, double damage, double throwsBack) {
        if (other.hurt(damageSources().mobAttack(this), (float) strong(damage))) {
            Vec3 away = other.position().subtract(position()).multiply(1, 0, 1).normalize();
            other.push(away.x * throwsBack, 0.4, away.z * throwsBack);
            other.hurtMarked = true;
        }
    }

    private void back() {
        cools = COOLS_TICKS;
        take(Stance.PROWLS);
    }

    private void bites(List<ServerPlayer> near, int since) {
        if (since == 13) {
            sounds(SoundEvents.EVOKER_FANGS_ATTACK, 3, 0.6f);
            near.stream().filter(player -> player.position().subtract(position()).horizontalDistance() < BITE_BLOCKS && Math.abs(aside(player.position())) < 55 && Math.abs(player.getY() - getY()) < 5).forEach(player -> strikes(player, Balance.get().end().bite(), 0.9));
        }
        if (since >= Stance.BITES.ticks()) {
            back();
        }
    }

    public Vec3 mouth() {
        return position().add(Vec3.directionFromRotation(0, getYRot()).scale(HEAD_BLOCKS)).add(0, 1.6, 0);
    }

    private void breathes(ServerLevel level, List<ServerPlayer> near, int since) {
        if (since < 20) {
            faces(Mth.approachDegrees(getYRot(), Compasses.yaw(position(), aim), (float) TURNS));
            return;
        }
        if (since >= 24 && since < 52) {
            Vec3 mouth = mouth();
            Vec3 ahead = Vec3.directionFromRotation(6, getYRot());
            for (int each = 0; each < 5; each++) {
                Vec3 flame = ahead.xRot((random.nextFloat() - 0.5f) * 0.3f).yRot((random.nextFloat() - 0.5f) * 0.7f).scale(0.9 + random.nextDouble() * 0.5);
                level.sendParticles(ParticleTypes.FLAME, mouth.x, mouth.y, mouth.z, 0, flame.x, flame.y, flame.z, 1);
            }
            if (since % 6 == 0) {
                sounds(SoundEvents.BLAZE_SHOOT, 3, 0.6f);
                near.stream().filter(player -> player.distanceTo(this) < BREATH_BLOCKS && Math.abs(aside(player.position())) < BREATH_DEGREES && open(level, mouth, player)).forEach(player -> {
                    player.hurt(damageSources().source(DamageTypes.IN_FIRE), (float) strong(Balance.get().end().breath()));
                    player.igniteForSeconds(3);
                });
            }
        }
        if (since >= Stance.BREATHES.ticks()) {
            back();
        }
    }

    private boolean open(ServerLevel level, Vec3 mouth, ServerPlayer player) {
        return level.clip(new ClipContext(mouth, player.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    private void sweeps(List<ServerPlayer> near, int since) {
        if (since == 17) {
            sounds(SoundEvents.PLAYER_ATTACK_SWEEP, 4, 0.5f);
            ((ServerLevel) level()).sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.5, getZ(), 24, 4, 0.2, 4, 0.05);
            near.stream().filter(player -> player.position().subtract(position()).horizontalDistance() < SWEEP_BLOCKS && Math.abs(player.getY() - getY()) < 4).forEach(player -> strikes(player, Balance.get().end().sweep(), 1.4));
        }
        if (since >= Stance.SWEEPS.ticks()) {
            back();
        }
    }

    private void holds(List<ServerPlayer> near, int since) {
        if (since == 10) {
            says("music");
        }
        near.stream().filter(MusicBoxItem::plays).findFirst().ifPresent(player -> entityData.set(LOOK, Mth.clamp(aside(player.position()), -LOOK_DEGREES, LOOK_DEGREES)));
        if (since >= Stance.HOLDS.ticks()) {
            take(Stance.PROWLS);
        }
    }

    private void up(ServerLevel level) {
        take(Stance.RISES);
        hidden = 0;
        heard = null;
        loud = 0;
        way = Vec3.directionFromRotation(0, getYRot());
        sounds(SoundEvents.ENDER_DRAGON_GROWL, 8, 0.9f);
        LastFight.burns(level, blockPosition());
        says("up." + phase);
    }

    private void rises(ServerLevel level, int since) {
        glides(way.scale(0.35).add(0, CLIMB, 0));
        if (since % 4 == 0) {
            level.sendParticles(ParticleTypes.FLAME, getX(), getY() - 1, getZ(), 30, 4, 1, 4, 0.1);
        }
        if (since >= Stance.RISES.ticks()) {
            cools = AGAIN_TICKS;
            take(Stance.FLIES);
        }
    }

    private void falls(ServerLevel level, int since) {
        if (since == Stance.FALLS.ticks() / 2) {
            sounds(SoundEvents.RAVAGER_STEP, 6, 0.4f);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.3, getZ(), 40, 4, 0.2, 4, 0.03);
        }
        if (since >= Stance.FALLS.ticks()) {
            entityData.set(LOOK, 0f);
            take(Stance.LIES);
            LastFight.down(level);
        }
    }

    void dies() {
        take(Stance.DIES);
        sounds(SoundEvents.ENDER_DRAGON_HURT, 6, 0.5f);
    }

    void leaves() {
        way = Vec3.directionFromRotation(0, getYRot());
        take(Stance.LEAVES);
    }

    boolean gone() {
        return stance() == Stance.LEAVES;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide()) {
            return false;
        }
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        Stance now = stance();
        if (now == Stance.LIES && source.getEntity() instanceof ServerPlayer player) {
            Talks.answer(player, "fight.wayfarer.ask.strike");
            return false;
        }
        if (now.aloft() || now == Stance.FALLS || now == Stance.LIES || now == Stance.DIES || !(source.getEntity() instanceof Player by)) {
            return false;
        }
        boolean hit = super.hurt(source, amount);
        if (hit) {
            struck.add(tickCount);
            says(source.getDirectEntity() instanceof Projectile ? "arrow" : blind(by.position()) ? "blind" : "hit");
            if (now == Stance.HOLDS) {
                take(Stance.PROWLS);
            }
        }
        return hit;
    }

    @Override
    public void setHealth(float health) {
        super.setHealth(Math.max(health, Math.min(least, getMaxHealth())));
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENDER_DRAGON_HURT;
    }

    @Override
    protected float getSoundVolume() {
        return 3;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {}
}
