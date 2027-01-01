package io.github.roman16.wayfarer.burned;

import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;

final class Ground {
    private static final int FADES = 20;
    private static final int GAP = 3;
    private static final int LOOKS = 16;
    private static final int OUTSIDE = Streets.WALL + 2;
    private static final int WIDE = Streets.REACH;

    private final int flat;
    private final int[][] heights = new int[WIDE * 2 + 1][WIDE * 2 + 1];

    Ground(ServerLevel level, Frame town) {
        flat = town.origin().getY();
        for (int right = -WIDE; right <= WIDE; right++) {
            for (int out = -WIDE; out <= WIDE; out++) {
                BlockPos column = town.at(right, 0, out);
                heights[right + WIDE][out + WIDE] = Land.ground(level, column.getX(), column.getZ()).getY();
            }
        }
    }

    int was(int right, int out) {
        return heights[Math.clamp(right, -WIDE, WIDE) + WIDE][Math.clamp(out, -WIDE, WIDE) + WIDE];
    }

    private int bridged(int right, int out) {
        int[] around = new int[17];
        int each = 0;
        around[each++] = was(right, out);
        for (int far : new int[] {LOOKS / 2, LOOKS}) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dz != 0) {
                        around[each++] = was(right + dx * far, out + dz * far);
                    }
                }
            }
        }
        Arrays.sort(around);
        int usual = around[around.length / 2];
        return was(right, out) < usual - GAP ? usual - 1 : was(right, out);
    }

    int height(int right, int out) {
        double away = Math.hypot(right, out);
        if (away <= Streets.FLAT) {
            return flat;
        }
        double land = Mth.lerp(Mth.smoothstep(Math.clamp((away - OUTSIDE) / (Streets.REACH - OUTSIDE), 0, 1)), bridged(right, out), was(right, out));
        return (int) Math.round(Mth.lerp(Mth.smoothstep(Math.clamp((away - Streets.FLAT) / FADES, 0, 1)), flat, land));
    }
}
