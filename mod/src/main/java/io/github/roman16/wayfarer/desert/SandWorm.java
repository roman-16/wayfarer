package io.github.roman16.wayfarer.desert;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

public final class SandWorm extends Entity {
    public static final int LENGTH = 60;
    private static final EntityDataAccessor<Float> LIFT = SynchedEntityData.defineId(SandWorm.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> MOUTH = SynchedEntityData.defineId(SandWorm.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> SLEEPS = SynchedEntityData.defineId(SandWorm.class, EntityDataSerializers.BOOLEAN);
    private static final double LEAST_MOVED = 0.05;
    private static final double LYING_BEND = 7;
    private static final double LYING_SHARE = 0.94;
    private static final double LYING_UP = 2.6;
    private static final double LYING_WAVE = 11;
    private static final int PARTS = 10;
    private static final int PART_BLOCKS = 6;
    private static final float PART_WIDE = 7;
    private static final int FULL_BLOCKS = 30;
    private static final double SLIMMEST = 0.2;

    private final Part[] parts = new Part[PARTS];
    private final Deque<Vec3> trail = new ArrayDeque<>();

    public SandWorm(EntityType<? extends SandWorm> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
        for (int each = 0; each < PARTS; each++) {
            parts[each] = new Part(this, (each + 0.5) * PART_BLOCKS);
        }
        setId(ENTITY_COUNTER.getAndAdd(PARTS + 1) + 1);
    }

    static final class Part extends PartEntity<SandWorm> {
        private final double along;
        private final float girth;

        private Part(SandWorm worm, double along) {
            super(worm);
            this.along = along;
            this.girth = PART_WIDE * (float) girth(along);
            refreshDimensions();
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {}

        @Override
        protected void readAdditionalSaveData(CompoundTag tag) {}

        @Override
        protected void addAdditionalSaveData(CompoundTag tag) {}

        @Override
        public EntityDimensions getDimensions(Pose pose) {
            return EntityDimensions.fixed(girth, girth);
        }

        @Override
        public boolean isPickable() {
            return true;
        }

        @Override
        public boolean canBeCollidedWith() {
            return getParent().sleeps();
        }

        @Override
        public boolean hurt(DamageSource source, float amount) {
            return getParent().hurt(source, amount);
        }

        @Override
        public boolean is(Entity entity) {
            return this == entity || getParent() == entity;
        }
    }

    public static double girth(double along) {
        return along < FULL_BLOCKS ? 1 : Math.max(SLIMMEST, 1 - Math.pow((along - FULL_BLOCKS) / (LENGTH - FULL_BLOCKS), 1.5) * (1 - SLIMMEST));
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        for (int each = 0; each < PARTS; each++) {
            if (parts != null && parts[each] != null) {
                parts[each].setId(id + each + 1);
            }
        }
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return parts;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(LIFT, (float) Worm.DEEP);
        builder.define(MOUTH, 0f);
        builder.define(SLEEPS, false);
    }

    public float lift() {
        return entityData.get(LIFT);
    }

    public float mouth() {
        return entityData.get(MOUTH);
    }

    public boolean sleeps() {
        return entityData.get(SLEEPS);
    }

    void lie() {
        entityData.set(SLEEPS, true);
    }

    void mouth(float open) {
        entityData.set(MOUTH, open);
    }

    void follow(Vec3 surface, float yaw, double lift, float mouth) {
        setPos(surface);
        setYRot(yaw);
        entityData.set(LIFT, (float) lift);
        entityData.set(MOUTH, mouth);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 head = position().add(0, lift(), 0);
        if (trail.isEmpty()) {
            Vec3 back = Vec3.directionFromRotation(0, getYRot()).scale(-1);
            for (int behind = LENGTH + 2; behind > 0; behind -= 2) {
                trail.addFirst(head.add(back.scale(behind)));
            }
        }
        if (trail.peekFirst().distanceToSqr(head) > LEAST_MOVED * LEAST_MOVED) {
            trail.addFirst(head);
        }
        double length = 0;
        Vec3 last = null;
        int kept = 0;
        for (Vec3 point : trail) {
            length += last == null ? 0 : point.distanceTo(last);
            last = point;
            kept++;
            if (length > LENGTH + 4) {
                break;
            }
        }
        while (trail.size() > kept) {
            trail.removeLast();
        }
        List<Vec3> spine = spine(1);
        for (Part part : parts) {
            Vec3 at = on(spine, part.along);
            part.xo = part.getX();
            part.yo = part.getY();
            part.zo = part.getZ();
            part.setPos(at.x, at.y - part.girth / 2, at.z);
        }
    }

    static Vec3 lying(Vec3 head, float yaw, double along) {
        Vec3 forth = Vec3.directionFromRotation(0, yaw);
        Vec3 aside = new Vec3(-forth.z, 0, forth.x);
        return head.subtract(forth.scale(along * LYING_SHARE)).add(aside.scale(LYING_BEND * Math.sin(along / LYING_WAVE)));
    }

    public List<Vec3> spine(float partial) {
        List<Vec3> spine = new ArrayList<>(LENGTH + 1);
        if (sleeps()) {
            for (int along = 0; along <= LENGTH; along++) {
                Vec3 at = lying(position(), getYRot(), along);
                double ground = level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(at.x), Mth.floor(at.z));
                spine.add(new Vec3(at.x, Mth.clamp(ground, getY() - 2, getY() + 2) + LYING_UP * girth(along), at.z));
            }
            return eased(spine);
        }
        Vec3 last = new Vec3(Mth.lerp(partial, xo, getX()), Mth.lerp(partial, yo, getY()) + lift(), Mth.lerp(partial, zo, getZ()));
        spine.add(last);
        double carried = 0;
        for (Vec3 point : trail) {
            double step = point.distanceTo(last);
            while (carried + step >= 1 && spine.size() <= LENGTH) {
                last = last.lerp(point, (1 - carried) / step);
                spine.add(last);
                step = point.distanceTo(last);
                carried = 0;
            }
            carried += step;
            last = point;
        }
        while (spine.size() <= LENGTH) {
            spine.add(last);
        }
        return spine;
    }

    private static List<Vec3> eased(List<Vec3> spine) {
        List<Vec3> eased = new ArrayList<>(spine.size());
        for (int each = 0; each < spine.size(); each++) {
            double height = 0;
            for (int near = -3; near <= 3; near++) {
                height += spine.get(Mth.clamp(each + near, 0, spine.size() - 1)).y;
            }
            eased.add(new Vec3(spine.get(each).x, height / 7, spine.get(each).z));
        }
        return eased;
    }

    public static Vec3 on(List<Vec3> spine, double along) {
        int at = Mth.clamp((int) along, 0, spine.size() - 2);
        return spine.get(at).lerp(spine.get(at + 1), Mth.clamp(along - at, 0, 1));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level() instanceof ServerLevel level && source.getEntity() instanceof Player) {
            level.playSound(null, source.getSourcePosition() == null ? blockPosition() : BlockPos.containing(source.getSourcePosition()), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1, 0.5f);
            Worm.struck();
        }
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
