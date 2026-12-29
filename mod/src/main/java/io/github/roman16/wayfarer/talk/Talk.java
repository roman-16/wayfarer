package io.github.roman16.wayfarer.talk;

import io.github.roman16.wayfarer.Balance;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class Talk {
    private static final int TICKS_A_SECOND = 20;

    private final Entity about;
    private final Deque<Step> steps = new ArrayDeque<>();
    private List<Answer> standing = List.of();
    private double reach = Balance.get().talk().reachBlocks();
    private int waiting;

    private sealed interface Step permits Ask, Line, Run {}

    private record Ask(List<Answer> answers) implements Step {}

    record Line(Voice by, Component text, int ticks) implements Step {}

    private record Run(Runnable what) implements Step {}

    public record Answer(Component text, Runnable then) {
        public Answer(String key, Runnable then) {
            this(Component.translatable(key), then);
        }
    }

    public Talk(Entity about) {
        this.about = about;
    }

    public Talk say(Voice by, String key, Object... with) {
        Component text = Component.translatable(key, with);
        Balance.Talk balance = Balance.get().talk();
        steps.add(new Line(by, text, Math.max(balance.leastTicks(), text.getString().length() * TICKS_A_SECOND / balance.charactersPerSecond())));
        return this;
    }

    public Talk ask(Answer... answers) {
        steps.add(new Ask(List.of(answers)));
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

    double reach() {
        return reach;
    }

    Entity about() {
        return about;
    }

    List<Answer> standing() {
        return standing;
    }

    boolean over() {
        return steps.isEmpty() && standing.isEmpty() && waiting == 0;
    }

    void pick(ServerPlayer player, int index) {
        if (index < 0 || index >= standing.size()) {
            return;
        }
        Answer answer = standing.get(index);
        standing = List.of();
        Talks.chosen(this, player, answer.text());
        answer.then().run();
    }

    void tick() {
        if (!standing.isEmpty()) {
            return;
        }
        if (waiting > 0) {
            waiting--;
            return;
        }
        switch (steps.poll()) {
            case Ask ask -> {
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
