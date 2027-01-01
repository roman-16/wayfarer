package io.github.roman16.wayfarer.talk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.dragon.Truth;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class Talk {
    private static final String HONEST = ".honest";
    private static final int FIGHT_TICKS = 100;
    private static final int TICKS_A_SECOND = 20;

    private final Object about;
    private final Set<UUID> agreed = new HashSet<>();
    private final BooleanSupplier gone;
    private final Predicate<ServerPlayer> hears;
    private final MinecraftServer server;
    private final Deque<Step> steps = new ArrayDeque<>();
    private List<Answer> standing = List.of();
    private double reach = Balance.get().talk().reachBlocks();
    private int waiting;
    private boolean everyone;
    private boolean yields;

    private sealed interface Step permits Ask, Line, Run {}

    private record Ask(List<Answer> answers, boolean everyone) implements Step {}

    record Line(Component by, int colour, Component text, int ticks) implements Step {}

    private record Run(Runnable what) implements Step {}

    public record Answer(Component text, Runnable then) {
        public Answer(String key, Runnable then) {
            this(Component.translatable(key), then);
        }
    }

    private Talk(Object about, MinecraftServer server, Predicate<ServerPlayer> hears, BooleanSupplier gone) {
        this.about = about;
        this.gone = gone;
        this.hears = hears;
        this.server = server;
    }

    private Talk(Entity about) {
        this.about = about;
        this.gone = about::isRemoved;
        this.hears = player -> player.level() == about.level() && player.distanceToSqr(about) <= reach() * reach();
        this.server = about.getServer();
    }

    public static Talk with(Entity about) {
        return new Talk(about);
    }

    public static Talk everywhere(Voice about, MinecraftServer server) {
        return new Talk(about, server, player -> true, () -> false);
    }

    public static Talk only(ServerPlayer player, Object about, BooleanSupplier gone) {
        return new Talk(about, player.server, each -> each.getUUID().equals(player.getUUID()), gone);
    }

    public static Talk at(ServerLevel level, BlockPos about, double reach) {
        return new Talk(about, level.getServer(), player -> player.level() == level && player.position().closerThan(Vec3.atCenterOf(about), reach), () -> false);
    }

    public static Talk by(ServerLevel level, BlockPos fire) {
        double reach = Balance.get().talk().fireBlocks();
        Talk talk = new Talk(fire, level.getServer(), player -> player.level() == level && player.position().closerThan(Vec3.atCenterOf(fire), reach) && !fights(player), () -> false);
        talk.yields = true;
        return talk;
    }

    public static boolean fights(ServerPlayer player) {
        boolean strikes = player.getLastHurtMob() != null && player.tickCount - player.getLastHurtMobTimestamp() < FIGHT_TICKS;
        return strikes || player.getLastHurtByMob() != null && player.tickCount - player.getLastHurtByMobTimestamp() < FIGHT_TICKS;
    }

    boolean yields() {
        return yields;
    }

    public Talk say(Voice by, String key, Object... with) {
        boolean honest = by == Voice.WAYFARER && Truth.of(server).known();
        Voice speaker = honest ? Voice.DRAGON : by;
        Component text = Component.translatable(honest && Language.getInstance().has(key + HONEST) ? key + HONEST : key, with);
        Balance.Talk balance = Balance.get().talk();
        steps.add(new Line(speaker.named(server), speaker.colour(), text, Math.max(balance.leastTicks(), text.getString().length() * TICKS_A_SECOND / balance.charactersPerSecond())));
        return this;
    }

    public Talk ask(Answer... answers) {
        steps.add(new Ask(List.of(answers), false));
        return this;
    }

    public Talk agree(Answer yes, Answer no) {
        steps.add(new Ask(List.of(yes, no), true));
        return this;
    }

    public Talk then(Runnable what) {
        steps.add(new Run(what));
        return this;
    }

    public Talk reach(double blocks) {
        reach = blocks;
        return this;
    }

    private double reach() {
        return reach;
    }

    public Object about() {
        return about;
    }

    List<ServerPlayer> audience() {
        return server.getPlayerList().getPlayers().stream().filter(player -> player.isAlive() && !player.isSpectator() && hears.test(player)).toList();
    }

    boolean gone() {
        return gone.getAsBoolean();
    }

    MinecraftServer server() {
        return server;
    }

    List<Answer> standing() {
        return standing;
    }

    boolean waitsFor(ServerPlayer player) {
        return !standing.isEmpty() && !agreed.contains(player.getUUID());
    }

    boolean over() {
        return steps.isEmpty() && standing.isEmpty() && waiting == 0;
    }

    void pick(ServerPlayer player, int index) {
        if (index < 0 || index >= standing.size()) {
            return;
        }
        Answer answer = standing.get(index);
        if (everyone && index == 0) {
            agreed.add(player.getUUID());
            Talks.agrees(this, player, answer.text());
            settle();
            return;
        }
        standing = List.of();
        Talks.chosen(this, player, answer.text());
        answer.then().run();
    }

    private void settle() {
        if (audience().stream().allMatch(player -> agreed.contains(player.getUUID()))) {
            Answer yes = standing.getFirst();
            standing = List.of();
            yes.then().run();
        }
    }

    void tick() {
        if (!standing.isEmpty()) {
            if (everyone && !agreed.isEmpty()) {
                settle();
            }
            return;
        }
        if (waiting > 0) {
            waiting--;
            return;
        }
        switch (steps.poll()) {
            case Ask ask -> {
                agreed.clear();
                everyone = ask.everyone();
                standing = ask.answers();
                Talks.offer(this);
            }
            case Line line -> {
                waiting = line.ticks();
                Talks.hear(this, line);
            }
            case Run run -> run.what().run();
            case null -> {}
        }
    }
}
