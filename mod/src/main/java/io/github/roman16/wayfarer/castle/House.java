package io.github.roman16.wayfarer.castle;

import io.github.roman16.wayfarer.trip.Sketch.Frame;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

record House(int right, int out, int ring, int wide, int deep, int storeys, int kind, Use use) {
    static final int STOREY = 4;
    private static final double MARKET_FROM = 9;
    private static final double MARKET_TO = 52;
    private static final double OFF_WALL = 5.5;
    private static final double APART = 10.4;
    private static final double YARD_FROM = -44;
    private static final double YARD_TO = -9;
    private static final List<House> ALL = plan();

    enum Use {
        BAKERY,
        HOME,
        INN
    }

    static List<House> all() {
        return ALL;
    }

    static House of(Use use) {
        return ALL.stream().filter(house -> house.use() == use).findFirst().orElseThrow();
    }

    static List<House> homes() {
        return ALL.stream().filter(house -> house.use() == Use.HOME).toList();
    }

    private static List<House> plan() {
        List<House> houses = new ArrayList<>();
        houses.add(new House(10, 67, 3, 4, 4, 2, 2, Use.BAKERY));
        houses.add(new House(-11, 66, 3, 5, 4, 3, 5, Use.INN));
        for (int ring = 1; ring < Hill.RINGS.length; ring++) {
            double far = Hill.RINGS[ring] - OFF_WALL;
            int many = (int) (Math.PI * 2 * far / APART);
            for (int each = 0; each < many; each++) {
                double angle = Math.PI * 2 * (each + 0.5) / many;
                int right = (int) Math.round(Math.sin(angle) * far);
                int out = (int) Math.round(Math.cos(angle) * far);
                int kind = Math.floorMod(Mth.murmurHash3Mixer(ring * 97 + each * 13), 1000);
                House house = new House(right, out, ring, 3 + kind % 2, 3 + kind / 2 % 2, 2 + kind / 7 % (ring == 4 ? 2 : 3), kind, Use.HOME);
                if (!taken(house) && houses.stream().noneMatch(other -> other.near(house))) {
                    houses.add(house);
                }
            }
        }
        return List.copyOf(houses);
    }

    private static boolean taken(House house) {
        double degrees = Math.toDegrees(Math.atan2(house.right, house.out));
        boolean stairs = Math.abs(house.right) < house.wide + 6 && house.out > 0;
        boolean side = house.ring == 1 && house.right < 0 && Math.abs(house.out) < 7;
        return stairs || side || house.ring == 4 && (degrees > MARKET_FROM && degrees < MARKET_TO || degrees > YARD_FROM && degrees < YARD_TO);
    }

    private boolean near(House other) {
        return use != Use.HOME && Math.abs(right - other.right) < wide + other.wide + 2 && Math.abs(out - other.out) < deep + other.deep + 3;
    }

    Direction front(Frame town) {
        return Math.abs(right) > Math.abs(out) ? right > 0 ? town.left() : town.right() : out > 0 ? town.back() : town.front();
    }

    Frame frame(Frame town) {
        return new Frame(town.at(right, Hill.HIGHS[ring], out), front(town));
    }

    int tall() {
        return storeys * STOREY - 1;
    }

    BlockPos step(Frame town) {
        return frame(town).at(0, 1, deep + 1);
    }

    BlockPos bed(Frame town) {
        return frame(town).at(wide - 1, tall() - 2, 1 - deep);
    }

    List<BlockPos> shutters(Frame town) {
        Frame frame = frame(town);
        List<BlockPos> shutters = new ArrayList<>();
        int pane = pane();
        for (int storey = 1; storey < storeys; storey++) {
            shutters.add(frame.at(-pane, storey * STOREY + 2, deep + 2));
            shutters.add(frame.at(pane, storey * STOREY + 2, deep + 2));
        }
        return shutters;
    }

    int pane() {
        return wide == 3 ? 1 : 2;
    }
}
