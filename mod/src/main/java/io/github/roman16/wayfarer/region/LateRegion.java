package io.github.roman16.wayfarer.region;

import io.github.roman16.wayfarer.Balance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

public abstract class LateRegion extends Region {
    private long risesOn = -1;

    protected abstract int risesAfter();

    @Override
    protected void restore(CompoundTag tag) {
        super.restore(tag);
        risesOn = tag.getLong("rises_on");
    }

    @Override
    protected void keep(CompoundTag tag) {
        super.keep(tag);
        tag.putLong("rises_on", risesOn);
    }

    @Override
    public boolean risen(long dayTime) {
        return risesOn >= 0 && dayTime / Level.TICKS_PER_DAY >= risesOn;
    }

    public void rise(int done, long dayTime) {
        if (risesOn < 0 && done >= risesAfter()) {
            boolean dark = Math.floorMod(dayTime, (long) Level.TICKS_PER_DAY) >= Balance.get().beam().duskTicks();
            risesOn = dayTime / Level.TICKS_PER_DAY + (dark ? 1 : 0);
            setDirty();
        }
    }
}
