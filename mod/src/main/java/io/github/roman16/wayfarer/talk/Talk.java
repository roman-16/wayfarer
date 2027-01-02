package io.github.roman16.wayfarer.talk;

import io.github.roman16.wayfarer.Balance;
import io.github.roman16.wayfarer.dragon.Truth;
import io.github.roman16.wayfarer.end.Ending;
import io.github.roman16.wayfarer.end.Reminders;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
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
    private final BooleanSupplier gone;
    private final Predicate<ServerPlayer> hears;
    private final Map<UUID, Integer> picks = new HashMap<>();
    private final MinecraftServer server;
    private final Deque<Step> steps = new ArrayDeque<>();
    private List<Answer> standing = List.of();
    private double reach = Balance.get().talk().reachBlocks();
    private int waiting;
    private Agreement agreement = Agreement.FIRST;
    private boolean yields;

    private enum Agreement {
        ALL,
        FIRST,
        YES
    }

    private sealed interface Step permits Ask, Line, Run {}

    private record Ask(List<Answer> answers, Agreement agreement) implements Step {}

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
        Talk talk = new Talk(about);
        Reminders.greets(talk, about);
        return talk;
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
        if ((by == Voice.DRAGON || by == Voice.WAYFARER) && Ending.of(server).mute()) {
            return this;
        }
        boolean honest = by == Voice.WAYFARER && Truth.of(server).known();
        Voice speaker = honest ? Voice.DRAGON : by;
        Component text = Component.translatable(honest && Language.getInstance().has(key + HONEST) ? key + HONEST : key, with);
        Balance.Talk balance = Balance.get().talk();
        steps.add(new Line(speaker.named(server), speaker.colour(), text, Math.max(balance.leastTicks(), text.getString().length() * TICKS_A_SECOND / balance.charactersPerSecond())));
        return this;
    }

    public Talk ask(Answer... answers) {
        steps.add(new Ask(List.of(answers), Agreement.FIRST));
        return this;
    }

    public Talk agree(Answer yes, Answer no) {
        steps.add(new Ask(List.of(yes, no), Agreement.YES));
        return this;
    }

    public Talk choose(Answer... answers) {
        steps.add(new Ask(List.of(answers), Agreement.ALL));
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


    boolean waitsFor(ServerPlayer player) {
        return !standing.isEmpty() && (agreement == Agreement.ALL || !picks.containsKey(player.getUUID()));
    }

    int place(String key) {
        return IntStream.range(0, standing.size()).filter(index -> standing.get(index).text().getContents() instanceof TranslatableContents words && words.getKey().equals(key)).findFirst().orElse(-1);
    }

    List<Component> offers() {
        return IntStream.range(0, standing.size()).mapToObj(index -> {
            List<String> names = agreement == Agreement.ALL ? audience().stream().filter(player -> picks.getOrDefault(player.getUUID(), -1) == index).map(ServerPlayer::getScoreboardName).sorted().toList() : List.of();
            return names.isEmpty() ? standing.get(index).text() : Component.empty().append(standing.get(index).text()).append(Component.literal(" (" + String.join(", ", names) + ")").withStyle(ChatFormatting.GRAY));
        }).toList();
    }

    boolean over() {
        return steps.isEmpty() && standing.isEmpty() && waiting == 0;
    }

    void pick(ServerPlayer player, int index) {
        if (index < 0 || index >= standing.size()) {
            return;
        }
        Answer answer = standing.get(index);
        if (agreement == Agreement.YES && index == 0) {
            picks.put(player.getUUID(), index);
            Talks.agrees(this, player, answer.text());
            settle();
            return;
        }
        if (agreement == Agreement.ALL) {
            picks.put(player.getUUID(), index);
            if (!settle()) {
                Talks.offer(this);
            }
            return;
        }
        standing = List.of();
        Talks.chosen(this, player, answer.text());
        answer.then().run();
    }

    private boolean settle() {
        List<Integer> chosen = audience().stream().map(player -> picks.getOrDefault(player.getUUID(), -1)).distinct().toList();
        if (chosen.size() != 1 || chosen.getFirst() < 0) {
            return false;
        }
        Answer answer = standing.get(chosen.getFirst());
        standing = List.of();
        Talks.settled(this);
        answer.then().run();
        return true;
    }

    void tick() {
        if (!standing.isEmpty()) {
            if (!picks.isEmpty()) {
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
                picks.clear();
                agreement = ask.agreement();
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
