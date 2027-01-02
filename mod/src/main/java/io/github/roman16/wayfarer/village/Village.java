package io.github.roman16.wayfarer.village;

import io.github.roman16.wayfarer.trip.Land;
import io.github.roman16.wayfarer.trip.Sketch.Frame;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

public final class Village extends SavedData {
    public static final String NAME = "wayfarer_village";
    private static final Factory<Village> FACTORY = new Factory<>(Village::new, Village::load);
    private static final int LEVELS = 8;
    private static final int LOOKS = 40;
    private static final int NIGHTS = 3;
    private static final int ROUGHEST = 24;
    private static final int WET = 2;

    private boolean boarDead;
    private boolean burned;
    private long burnsOn = -1;
    private BlockPos cart = BlockPos.ZERO;
    private boolean charred;
    private boolean content;
    private long contentOn;
    private UUID donkey = Util.NIL_UUID;
    private boolean fieldMade;
    private long helpedAt = -1;
    private boolean glows;
    private boolean helps;
    private boolean lowered;
    private boolean lowers;
    private boolean made;
    private Optional<Frame> place = Optional.empty();
    private long plantsOn = -1;
    private boolean roadMade;
    private int settlers;
    private Size size = Size.SMALL;
    private int stones;

    public Village() {}

    enum Size {
        SMALL,
        WALL,
        MARKET,
        TOWER;

        Size next() {
            return values()[Math.min(ordinal() + 1, values().length - 1)];
        }
    }

    public enum Plea {
        NONE,
        BURNED,
        SMALL,
        TOWER
    }

    public static Village of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    static Village load(CompoundTag tag, HolderLookup.Provider registries) {
        Village village = new Village();
        village.boarDead = tag.getBoolean("boar_dead");
        village.burned = tag.getBoolean("burned");
        village.burnsOn = tag.getLong("burns_on");
        village.cart = NbtUtils.readBlockPos(tag, "cart").orElse(BlockPos.ZERO);
        village.charred = tag.getBoolean("charred");
        village.content = tag.getBoolean("content");
        village.contentOn = tag.getLong("content_on");
        village.donkey = tag.getUUID("donkey");
        village.fieldMade = tag.getBoolean("field_made");
        village.glows = tag.getBoolean("glows");
        village.helpedAt = tag.getLong("helped_at");
        village.helps = tag.getBoolean("helps");
        village.lowered = tag.getBoolean("lowered");
        village.lowers = tag.getBoolean("lowers");
        village.made = tag.getBoolean("made");
        village.place = NbtUtils.readBlockPos(tag, "middle").map(middle -> new Frame(middle, Direction.from2DDataValue(tag.getInt("front"))));
        village.plantsOn = tag.getLong("plants_on");
        village.roadMade = tag.getBoolean("road_made");
        village.settlers = tag.getInt("settlers");
        village.size = Size.valueOf(tag.getString("size"));
        village.stones = tag.getInt("stones");
        return village;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("boar_dead", boarDead);
        tag.putBoolean("burned", burned);
        tag.putLong("burns_on", burnsOn);
        tag.put("cart", NbtUtils.writeBlockPos(cart));
        tag.putBoolean("charred", charred);
        tag.putBoolean("content", content);
        tag.putLong("content_on", contentOn);
        tag.putUUID("donkey", donkey);
        tag.putBoolean("field_made", fieldMade);
        tag.putBoolean("glows", glows);
        tag.putLong("helped_at", helpedAt);
        tag.putBoolean("helps", helps);
        tag.putBoolean("lowered", lowered);
        tag.putBoolean("lowers", lowers);
        tag.putBoolean("made", made);
        place.ifPresent(frame -> {
            tag.put("middle", NbtUtils.writeBlockPos(frame.origin()));
            tag.putInt("front", frame.front().get2DDataValue());
        });
        tag.putLong("plants_on", plantsOn);
        tag.putBoolean("road_made", roadMade);
        tag.putInt("settlers", settlers);
        tag.putString("size", size.name());
        tag.putInt("stones", stones);
        return tag;
    }

    private static List<BlockPos> looks(ServerLevel level, BlockPos at) {
        List<BlockPos> grounds = new ArrayList<>();
        for (int dx = -LOOKS; dx <= LOOKS; dx += LEVELS) {
            for (int dz = -LOOKS; dz <= LOOKS; dz += LEVELS) {
                grounds.add(Land.ground(level, at.getX() + dx, at.getZ() + dz));
            }
        }
        return grounds;
    }

    public static List<BlockPos> lands(BlockPos at, Direction front) {
        Frame frame = new Frame(at, front);
        return List.of(at, Plan.field(frame), Plan.road(frame));
    }

    private static boolean wet(ServerLevel level, List<BlockPos> grounds) {
        return grounds.stream().filter(ground -> !level.getFluidState(ground).isEmpty()).count() > WET;
    }

    public static Optional<String> refuses(ServerLevel level, BlockPos at, Direction front) {
        List<BlockPos> grounds = looks(level, at);
        BlockPos field = Plan.field(new Frame(at, front));
        if (wet(level, grounds) || wet(level, looks(level, field).stream().filter(ground -> Math.max(Math.abs(ground.getX() - field.getX()), Math.abs(ground.getZ() - field.getZ())) <= Plan.FIELD).toList())) {
            return Optional.of("water runs there");
        }
        int most = grounds.stream().mapToInt(BlockPos::getY).max().orElseThrow();
        int least = grounds.stream().mapToInt(BlockPos::getY).min().orElseThrow();
        return most - least > ROUGHEST ? Optional.of("the ground is too steep") : Optional.empty();
    }

    public static BlockPos settle(ServerLevel level, BlockPos at, Direction front) {
        List<Integer> heights = new ArrayList<>(looks(level, at).stream().map(BlockPos::getY).toList());
        Collections.sort(heights);
        BlockPos middle = at.atY(heights.get(heights.size() / 2));
        of(level.getServer()).place(new Frame(middle, front));
        return middle;
    }

    void place(Frame frame) {
        place = Optional.of(frame);
        setDirty();
    }

    Optional<Frame> place() {
        return place;
    }

    Optional<Frame> standing() {
        return place.filter(frame -> made);
    }

    void made() {
        made = true;
        setDirty();
    }

    boolean fieldMade() {
        return fieldMade;
    }

    void makeField() {
        fieldMade = true;
        setDirty();
    }

    boolean roadMade() {
        return roadMade;
    }

    Frame cart() {
        return new Frame(cart, place.orElseThrow().front());
    }

    void makeRoad(BlockPos end) {
        cart = end;
        roadMade = true;
        setDirty();
    }

    int settlers() {
        return settlers;
    }

    void settlerComes() {
        settlers++;
        setDirty();
    }

    Size size() {
        return size;
    }

    boolean helps() {
        return helps;
    }

    void help() {
        helps = true;
        stones = 0;
        setDirty();
    }

    int stones() {
        return stones;
    }

    void bring(int more) {
        stones += more;
        setDirty();
    }

    boolean builds() {
        return helpedAt >= 0;
    }

    long helpedAt() {
        return helpedAt;
    }

    void helped(long dayTime) {
        helps = false;
        helpedAt = dayTime;
        setDirty();
    }

    void grows() {
        size = size.next();
        if (size == Size.TOWER) {
            burnsOn = helpedAt / Level.TICKS_PER_DAY + NIGHTS;
        }
        helpedAt = -1;
        setDirty();
    }

    public boolean content() {
        return content;
    }

    boolean told(long dayTime) {
        return content && dayTime / Level.TICKS_PER_DAY > contentOn;
    }

    void contents(long dayTime) {
        content = true;
        contentOn = dayTime / Level.TICKS_PER_DAY;
        helps = false;
        burnsOn = -1;
        if (size == Size.TOWER) {
            lowers = true;
            helpedAt = dayTime;
        }
        setDirty();
    }

    boolean treeStands() {
        return lowered;
    }

    boolean lowers() {
        return lowers;
    }

    void lowered() {
        lowered = true;
        lowers = false;
        helpedAt = -1;
        size = Size.MARKET;
        setDirty();
    }

    boolean doomed(long dayTime) {
        return burnsOn >= 0 && !burned && dayTime / Level.TICKS_PER_DAY >= burnsOn;
    }

    void doom(long day) {
        burnsOn = day;
        setDirty();
    }

    boolean overdue(long dayTime) {
        return burnsOn >= 0 && !burned && dayTime / Level.TICKS_PER_DAY > burnsOn;
    }

    public boolean burned() {
        return burned;
    }

    public Plea plea(boolean met) {
        if (!met || !made || content && !burned) {
            return Plea.NONE;
        }
        return burned ? Plea.BURNED : size == Size.TOWER ? Plea.TOWER : Plea.SMALL;
    }

    public void waits(long dayTime) {
        if (size == Size.TOWER && !burned && burnsOn >= 0) {
            burnsOn = dayTime / Level.TICKS_PER_DAY + NIGHTS;
            setDirty();
        }
    }

    void burns() {
        burned = true;
        setDirty();
    }

    boolean glows() {
        return glows;
    }

    void glow(boolean now) {
        glows = now;
        setDirty();
    }

    boolean charred() {
        return charred;
    }

    void chars() {
        charred = true;
        setDirty();
    }

    boolean boarDead() {
        return boarDead;
    }

    public void boarDies(long dayTime) {
        boarDead = true;
        plantsOn = dayTime / Level.TICKS_PER_DAY + 1;
        setDirty();
    }

    boolean plants(long dayTime) {
        return plantsOn >= 0 && dayTime / Level.TICKS_PER_DAY >= plantsOn;
    }

    void planted() {
        plantsOn = -1;
        setDirty();
    }

    UUID donkey() {
        return donkey;
    }

    void donkey(UUID id) {
        donkey = id;
        setDirty();
    }
}
