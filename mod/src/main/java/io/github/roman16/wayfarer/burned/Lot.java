package io.github.roman16.wayfarer.burned;

import io.github.roman16.wayfarer.trip.Sketch.Frame;
import io.github.roman16.wayfarer.trip.Works;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

record Lot(int right, int out, Side side, int wide, int deep, int storeys, int kind) {
    private static final int APART = 13;
    private static final int CITY_CELLS = 7;
    private static final int CITY_FROM = 52;
    private static final int CITY_TO = 82;
    private static final int STOREY = 4;
    private static final int STREET = 4;

    private static final List<Lot> HOMES = List.of(
            new Lot(-20, 9, Side.RIGHT, 3, 4, 2, 0),
            new Lot(-20, -9, Side.RIGHT, 4, 3, 1, 1),
            new Lot(-9, -21, Side.FRONT, 3, 3, 2, 2),
            new Lot(9, -21, Side.FRONT, 4, 4, 1, 3),
            new Lot(21, -9, Side.LEFT, 3, 3, 1, 4),
            new Lot(21, 9, Side.LEFT, 4, 3, 2, 5),
            new Lot(9, 21, Side.BACK, 3, 3, 1, 6),
            new Lot(-9, 21, Side.BACK, 3, 4, 1, 7),
            new Lot(-38, 10, Side.RIGHT, 3, 3, 1, 8),
            new Lot(-38, -10, Side.RIGHT, 3, 4, 2, 9),
            new Lot(-32, -26, Side.RIGHT, 4, 3, 1, 10),
            new Lot(-20, -37, Side.FRONT, 3, 3, 1, 11),
            new Lot(-7, -38, Side.FRONT, 3, 3, 1, 12),
            new Lot(10, -38, Side.FRONT, 3, 4, 2, 13),
            new Lot(25, -33, Side.FRONT, 3, 3, 1, 14),
            new Lot(38, -14, Side.LEFT, 4, 3, 1, 15),
            new Lot(39, 9, Side.LEFT, 3, 3, 2, 16),
            new Lot(30, 27, Side.LEFT, 3, 3, 1, 17),
            new Lot(12, 38, Side.BACK, 4, 3, 1, 18),
            new Lot(-16, 37, Side.BACK, 3, 3, 2, 19));

    enum Side {
        BACK,
        FRONT,
        LEFT,
        RIGHT;

        Direction of(Frame town) {
            return switch (this) {
                case BACK -> town.back();
                case FRONT -> town.front();
                case LEFT -> town.left();
                case RIGHT -> town.right();
            };
        }
    }

    static List<Lot> homes() {
        return HOMES;
    }

    static List<Lot> city() {
        List<Lot> city = new ArrayList<>();
        for (int column = -CITY_CELLS; column <= CITY_CELLS; column++) {
            for (int row = -CITY_CELLS; row <= CITY_CELLS; row++) {
                int seed = Works.mix(new BlockPos(column, 7, row), 1000);
                int right = column * APART + (row % 2 == 0 ? 3 : -2) + seed % 3 - 1;
                int out = row * APART + seed / 10 % 3 - 1;
                double away = Math.hypot(right, out);
                int wide = 3 + seed / 7 % 3;
                int deep = 3 + seed / 11 % 3;
                if (away < CITY_FROM || away > CITY_TO || Math.abs(right) < wide + STREET || Math.abs(out) < deep + STREET || seed % 9 == 0) {
                    continue;
                }
                Side side = Math.abs(right) < Math.abs(out) ? out > 0 ? Side.BACK : Side.FRONT : right > 0 ? Side.LEFT : Side.RIGHT;
                city.add(new Lot(right, out, side, wide, deep, 2 + seed / 13 % 2, seed));
            }
        }
        return city;
    }

    Frame frame(Frame town) {
        return new Frame(town.at(right, 0, out), side.of(town));
    }

    int tall() {
        return storeys * STOREY - 1;
    }

    boolean across() {
        return kind % 3 == 1;
    }

    int span() {
        return across() ? deep : wide;
    }

    int ridge() {
        return tall() + 1 + span();
    }

    int flank() {
        return kind % 2 == 0 ? 1 : -1;
    }

    BlockPos step(Frame town) {
        return frame(town).at(0, 1, deep + 1);
    }

    BlockPos bed(Frame town) {
        return frame(town).at(-flank() * (wide - 1), storeys > 1 ? STOREY + 1 : 1, 1 - deep);
    }

    boolean covers(int otherRight, int otherOut, int more) {
        boolean turned = side == Side.LEFT || side == Side.RIGHT;
        return Math.abs(otherRight - right) <= (turned ? deep : wide) + more && Math.abs(otherOut - out) <= (turned ? wide : deep) + more;
    }
}
