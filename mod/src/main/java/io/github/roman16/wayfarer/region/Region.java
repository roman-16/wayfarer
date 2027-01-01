package io.github.roman16.wayfarer.region;

import io.github.roman16.wayfarer.Balance;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

public abstract class Region extends SavedData {
    private boolean gift;
    private long leftAt;
    private Shard shard = Shard.OPEN;
    private boolean shardSeen;

    public enum Shard {
        LEFT,
        OPEN,
        TAKEN
    }

    public abstract String id();

    public abstract int colour();

    public abstract Optional<BlockPos> beam();

    public abstract void show(MinecraftServer server);

    protected void restore(CompoundTag tag) {
        gift = tag.getBoolean("gift");
        leftAt = tag.getLong("left_at");
        shard = Shard.valueOf(tag.getString("shard"));
        shardSeen = tag.getBoolean("shard_seen");
    }

    protected void keep(CompoundTag tag) {
        tag.putBoolean("gift", gift);
        tag.putLong("left_at", leftAt);
        tag.putString("shard", shard.name());
        tag.putBoolean("shard_seen", shardSeen);
    }

    public boolean beamStands(long dayTime) {
        boolean leftTonight = shard == Shard.LEFT && leftAt % Level.TICKS_PER_DAY >= Balance.get().beam().duskTicks() && dayTime / Level.TICKS_PER_DAY == leftAt / Level.TICKS_PER_DAY;
        return beam().isPresent() && risen(dayTime) && (shard == Shard.OPEN || leftTonight);
    }

    public boolean lit(long dayTime) {
        return !done() && beam().isPresent() && risen(dayTime);
    }

    public boolean risen(long dayTime) {
        return true;
    }

    public boolean gift() {
        return gift;
    }

    public void give() {
        gift = true;
        setDirty();
    }

    public void giveBack(long dayTime) {
        gift = false;
        leave(dayTime);
    }

    public Shard shard() {
        return shard;
    }

    public boolean done() {
        return shard != Shard.OPEN;
    }

    public void take() {
        shard = Shard.TAKEN;
        setDirty();
    }

    public void leave(long dayTime) {
        shard = Shard.LEFT;
        leftAt = dayTime;
        setDirty();
    }

    public boolean shardSeen() {
        return shardSeen;
    }

    public void seeShard() {
        if (!shardSeen) {
            shardSeen = true;
            setDirty();
        }
    }
}
