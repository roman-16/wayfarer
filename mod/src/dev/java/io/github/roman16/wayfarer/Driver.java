package io.github.roman16.wayfarer;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import io.github.roman16.wayfarer.client.Graphics;
import io.github.roman16.wayfarer.client.Subtitles;
import io.github.roman16.wayfarer.mixin.dev.GuiAccessor;
import io.github.roman16.wayfarer.mixin.dev.MouseHandlerAccessor;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Wayfarer.MODID, value = Dist.CLIENT)
public final class Driver {
    private static final Gson GSON = new Gson();
    private static final int DAY_TICKS = 24000;
    private static final int STEP_TICKS = 1200;
    private static final Map<String, Integer> KEYS = Map.of("enter", GLFW.GLFW_KEY_ENTER, "escape", GLFW.GLFW_KEY_ESCAPE, "left", GLFW.GLFW_KEY_LEFT, "right",
            GLFW.GLFW_KEY_RIGHT, "space", GLFW.GLFW_KEY_SPACE, "tab", GLFW.GLFW_KEY_TAB);
    private static final double ARRIVED_BLOCKS = 1.5;
    private static final int DRAG_MOVES = 8;
    private static final float FULL_TURN = 360;
    private static final int TICKS_A_SECOND = 20;
    private static final Deque<String> STEPS = new ArrayDeque<>();
    private static final List<String> HEARD = new ArrayList<>();
    private static final Set<KeyMapping> HELD = new HashSet<>();
    private static boolean opened;
    private static boolean grown;
    private static boolean announced;
    private static boolean running;
    private static String step;
    private static JsonObject result;
    private static BooleanSupplier until = () -> true;
    private static Runnable each = () -> {};
    private static int ticks;
    private static int waited;
    private static long frames;
    private static int marks;
    private static long logRead;
    private static final StringBuilder OUT = new StringBuilder();

    private Driver() {}

    private static Path folder() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("driver");
    }

    @SubscribeEvent
    static void heard(ClientChatReceivedEvent event) {
        String text = event.getMessage().getString();
        if (text.startsWith(DevCommands.MARK)) {
            marks = Integer.parseInt(text.substring(DevCommands.MARK.length()).trim());
            event.setCanceled(true);
            return;
        }
        if (running) {
            HEARD.add(text);
        }
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        Path folder = folder();
        try {
            Files.createDirectories(folder);
            if (!Files.exists(folder.resolve("game.pid"))) {
                Files.writeString(folder.resolve("game.pid"), Long.toString(ProcessHandle.current().pid()));
            }
            if (Files.deleteIfExists(folder.resolve("quit"))) {
                minecraft.stop();
                return;
            }
            open(minecraft, folder);
            if (!running && Files.exists(folder.resolve("commands.txt"))) {
                STEPS.addAll(Files.readAllLines(folder.resolve("commands.txt"), StandardCharsets.UTF_8).stream().filter(line -> !line.isBlank()).toList());
                Files.delete(folder.resolve("commands.txt"));
                OUT.setLength(0);
                running = true;
                step = null;
            }
            HELD.forEach(mapping -> mapping.setDown(true));
            if (running) {
                advance(minecraft, folder);
            }
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void open(Minecraft minecraft, Path folder) throws IOException {
        if (!opened && minecraft.screen instanceof TitleScreen && minecraft.getOverlay() == null) {
            opened = true;
            String world = System.getProperty(Wayfarer.MODID + ".world", "");
            String seed = System.getProperty(Wayfarer.MODID + ".seed", "");
            if (world.isEmpty()) {
                announce(folder);
            } else if (minecraft.getLevelSource().levelExists(world)) {
                minecraft.createWorldOpenFlows().openWorld(world, () -> minecraft.setScreen(new TitleScreen()));
            } else {
                grown = true;
                LevelSettings settings = new LevelSettings(world, GameType.SURVIVAL, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                long chosen = seed.isEmpty() ? WorldOptions.randomSeed() : Long.parseLong(seed);
                minecraft.createWorldOpenFlows().createFreshLevel(world, settings, new WorldOptions(chosen, true, false), WorldPresets::createNormalWorldDimensions,
                        new TitleScreen());
            }
        }
        if (!announced && minecraft.screen != null && minecraft.level == null && waited++ % 20 == 0) {
            Files.writeString(folder.resolve("screen.txt"), minecraft.screen.getClass().getName() + " \"" + minecraft.screen.getTitle().getString() + "\"");
        }
        if ((minecraft.screen instanceof ConfirmScreen || minecraft.screen instanceof BackupConfirmScreen) && !announced) {
            Files.writeString(folder.resolve("failed.txt"), "start failed: a dialog stands: " + minecraft.screen.getTitle().getString());
        }
        if (!announced && minecraft.level != null && minecraft.player != null && (minecraft.screen == null || minecraft.screen instanceof DeathScreen)) {
            MinecraftServer server = minecraft.getSingleplayerServer();
            if (grown && server != null && server.getWorldData() instanceof PrimaryLevelData data) {
                server.execute(() -> data.withConfirmedWarning(true));
            }
            announce(folder);
        }
    }

    private static void announce(Path folder) throws IOException {
        announced = true;
        Files.writeString(folder.resolve("ready"), "");
    }

    private static void advance(Minecraft minecraft, Path folder) throws IOException {
        if (step != null) {
            ticks++;
            each.run();
            if (until.getAsBoolean()) {
                finish();
            } else if (ticks > STEP_TICKS) {
                result.addProperty("error", step + " failed: it did not finish within " + STEP_TICKS / 20 + " s");
                finish();
                STEPS.clear();
            } else {
                return;
            }
        }
        if (STEPS.isEmpty()) {
            running = false;
            Path partial = folder.resolve("done.tmp");
            Files.writeString(partial, OUT.toString());
            Files.move(partial, folder.resolve("done.txt"), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            return;
        }
        step = STEPS.poll();
        result = new JsonObject();
        result.addProperty("step", step);
        HEARD.clear();
        ticks = 0;
        until = () -> true;
        each = () -> {};
        try {
            begin(minecraft, step);
        } catch (RuntimeException exception) {
            result.addProperty("error", step + " failed: " + exception.getMessage());
            STEPS.clear();
        }
        if (until.getAsBoolean()) {
            finish();
            advance(minecraft, folder);
        }
    }

    private static void finish() {
        if (!HEARD.isEmpty()) {
            JsonArray chat = new JsonArray();
            HEARD.forEach(chat::add);
            result.add("chat", chat);
        }
        OUT.append(GSON.toJson(result)).append('\n');
        step = null;
    }

    private static void begin(Minecraft minecraft, String line) {
        String[] words = line.split(" ", 2);
        String argument = words.length > 1 ? words[1] : "";
        if (line.startsWith("/")) {
            int mark = marks + 1;
            minecraft.player.connection.sendCommand(line.substring(1));
            minecraft.player.connection.sendCommand(Wayfarer.MODID + " mark " + mark);
            until = () -> marks >= mark;
            return;
        }
        switch (words[0]) {
            case "seen" -> result.add("seen", seen(minecraft));
            case "screen" -> result.add("screen", screen(minecraft));
            case "pos" -> result.addProperty("pos", "%.1f %.1f %.1f facing %.0f %.0f".formatted(minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ(),
                    minecraft.player.getYRot(), minecraft.player.getXRot()));
            case "shot" -> shot(minecraft, argument.isEmpty() ? "shot" : argument);
            case "press" -> press(minecraft, argument);
            case "click" -> click(minecraft, argument.split(" "));
            case "drag" -> drag(minecraft, argument.split(" "));
            case "scroll" -> scroll(minecraft, argument.split(" "));
            case "point" -> point(minecraft, argument.split(" "));
            case "key" -> key(minecraft, argument);
            case "hold" -> hold(minecraft, argument.split(" "));
            case "walk" -> walk(minecraft, argument.split(" "));
            case "bench" -> bench(minecraft, Integer.parseInt(argument));
            case "graphics" -> graphics(argument.split(" "));
            case "far" -> far();
            case "save" -> save(minecraft);
            case "attack", "use" -> {
                KeyMapping.click((step.equals("attack") ? minecraft.options.keyAttack : minecraft.options.keyUse).getKey());
                until = () -> ticks >= 1;
            }
            case "answer" -> KeyMapping.click(minecraft.options.keyHotbarSlots[Integer.parseInt(argument) - 1].getKey());
            case "slot" -> minecraft.player.getInventory().selected = Integer.parseInt(argument) - 1;
            case "face" -> {
                String[] angles = argument.split(" ");
                minecraft.player.setYRot(Float.parseFloat(angles[0]));
                minecraft.player.setXRot(Float.parseFloat(angles[1]));
            }
            case "close" -> {
                if (minecraft.screen instanceof AbstractContainerScreen<?>) {
                    minecraft.player.closeContainer();
                } else {
                    minecraft.setScreen(null);
                }
            }
            case "wait" -> {
                int wait = Integer.parseInt(argument);
                until = () -> ticks >= wait;
            }
            case "gui" -> minecraft.options.hideGui = argument.equals("off");
            case "particles" -> minecraft.options.particles().set(ParticleStatus.valueOf(argument.toUpperCase(Locale.ROOT)));
            case "scale" -> {
                minecraft.options.guiScale().set(Integer.parseInt(argument));
                minecraft.resizeDisplay();
            }
            case "log" -> result.add("log", log(minecraft));
            case "join" -> join(minecraft, argument);
            case "quit" -> minecraft.stop();
            default -> throw new IllegalArgumentException("no step " + words[0]);
        }
    }

    private static void join(Minecraft minecraft, String address) {
        if (minecraft.level != null) {
            minecraft.level.disconnect();
            minecraft.disconnect();
        }
        ConnectScreen.startConnecting(new TitleScreen(), minecraft, ServerAddress.parseString(address), new ServerData(address, address, ServerData.Type.OTHER), false,
                null);
        until = () -> minecraft.level != null && minecraft.player != null && minecraft.screen == null;
    }

    private static JsonObject seen(Minecraft minecraft) {
        JsonObject seen = new JsonObject();
        LocalPlayer player = minecraft.player;
        seen.addProperty("health", player.getHealth());
        seen.addProperty("food", player.getFoodData().getFoodLevel());
        seen.addProperty("biome", minecraft.level.getBiome(player.blockPosition()).unwrapKey().map(key -> key.location().toString()).orElse("?"));
        seen.addProperty("time", minecraft.level.getDayTime() % DAY_TICKS);
        seen.addProperty("weather", minecraft.level.isThundering() ? "thunder" : minecraft.level.isRaining() ? "rain" : "clear");
        GuiAccessor gui = (GuiAccessor) minecraft.gui;
        if (gui.wayfarer$actionBarTime() > 0 && gui.wayfarer$actionBar() != null) {
            seen.addProperty("action_bar", gui.wayfarer$actionBar().getString());
        }
        if (!Subtitles.shown().isEmpty()) {
            seen.addProperty("subtitle", String.join(": ", Subtitles.shown()));
        }
        if (!Subtitles.choices().isEmpty()) {
            seen.addProperty("answers", String.join(" | ", Subtitles.choices()));
        }
        JsonArray hotbar = new JsonArray();
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            hotbar.add(stack.isEmpty() ? "" : stack.getCount() + " " + stack.getHoverName().getString());
        }
        seen.add("hotbar", hotbar);
        seen.addProperty("mode", minecraft.gameMode.getPlayerMode().getName());
        seen.addProperty("screen", minecraft.screen == null ? "" : minecraft.screen.getClass().getSimpleName() + " \"" + minecraft.screen.getTitle().getString() + "\"");
        return seen;
    }

    private static JsonObject screen(Minecraft minecraft) {
        JsonObject described = new JsonObject();
        if (minecraft.screen == null) {
            return described;
        }
        described.addProperty("class", minecraft.screen.getClass().getName());
        described.addProperty("title", minecraft.screen.getTitle().getString());
        JsonArray widgets = new JsonArray();
        minecraft.screen.children().forEach(child -> {
            if (child instanceof AbstractWidget widget) {
                widgets.add("%s at %d %d%s".formatted(widget.getMessage().getString(), widget.getX() + widget.getWidth() / 2, widget.getY() + widget.getHeight() / 2,
                        widget.active ? "" : " (inactive)"));
            }
        });
        described.add("widgets", widgets);
        return described;
    }

    private static void shot(Minecraft minecraft, String name) {
        boolean[] saved = {false, false};
        long from = frames;
        result.addProperty("screenshot", minecraft.gameDirectory.toPath().resolve("screenshots").resolve(name + ".png").toAbsolutePath().normalize().toString());
        each = () -> {
            if (!saved[1] && frames > from + 1) {
                saved[1] = true;
                Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.getMainRenderTarget(), message -> saved[0] = true);
            }
        };
        until = () -> saved[0];
    }

    @SubscribeEvent
    static void drawn(RenderFrameEvent.Post event) {
        frames++;
    }

    private static void press(Minecraft minecraft, String text) {
        if (minecraft.screen == null) {
            throw new IllegalStateException("no screen is open");
        }
        String wanted = text.toLowerCase(Locale.ROOT);
        for (var child : minecraft.screen.children()) {
            if (child instanceof AbstractWidget widget && widget.active && widget.getMessage().getString().toLowerCase(Locale.ROOT).contains(wanted)) {
                double x = widget.getX() + widget.getWidth() / 2.0;
                double y = widget.getY() + widget.getHeight() / 2.0;
                var screen = minecraft.screen;
                screen.mouseClicked(x, y, GLFW.GLFW_MOUSE_BUTTON_LEFT);
                screen.mouseReleased(x, y, GLFW.GLFW_MOUSE_BUTTON_LEFT);
                return;
            }
        }
        throw new IllegalStateException("no active button reads " + text);
    }

    private static void click(Minecraft minecraft, String[] words) {
        double x = Double.parseDouble(words[0]);
        double y = Double.parseDouble(words[1]);
        int button = words.length > 2 && words[2].equals("right") ? GLFW.GLFW_MOUSE_BUTTON_RIGHT : GLFW.GLFW_MOUSE_BUTTON_LEFT;
        if (minecraft.screen == null) {
            throw new IllegalStateException("no screen is open");
        }
        var screen = minecraft.screen;
        screen.mouseClicked(x, y, button);
        screen.mouseReleased(x, y, button);
    }

    private static void drag(Minecraft minecraft, String[] words) {
        double fromX = Double.parseDouble(words[0]);
        double fromY = Double.parseDouble(words[1]);
        double toX = Double.parseDouble(words[2]);
        double toY = Double.parseDouble(words[3]);
        if (minecraft.screen == null) {
            throw new IllegalStateException("no screen is open");
        }
        var screen = minecraft.screen;
        screen.mouseClicked(fromX, fromY, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        double x = fromX;
        double y = fromY;
        for (int move = 1; move <= DRAG_MOVES; move++) {
            double nextX = fromX + (toX - fromX) * move / DRAG_MOVES;
            double nextY = fromY + (toY - fromY) * move / DRAG_MOVES;
            screen.mouseDragged(nextX, nextY, GLFW.GLFW_MOUSE_BUTTON_LEFT, nextX - x, nextY - y);
            x = nextX;
            y = nextY;
        }
        screen.mouseReleased(toX, toY, GLFW.GLFW_MOUSE_BUTTON_LEFT);
    }

    private static void point(Minecraft minecraft, String[] words) {
        double scale = minecraft.getWindow().getGuiScale();
        MouseHandlerAccessor mouse = (MouseHandlerAccessor) minecraft.mouseHandler;
        mouse.wayfarer$setX(Double.parseDouble(words[0]) * scale);
        mouse.wayfarer$setY(Double.parseDouble(words[1]) * scale);
    }

    private static void scroll(Minecraft minecraft, String[] words) {
        if (minecraft.screen == null) {
            throw new IllegalStateException("no screen is open");
        }
        minecraft.screen.mouseScrolled(Double.parseDouble(words[0]), Double.parseDouble(words[1]), 0, Double.parseDouble(words[2]));
    }

    private static void key(Minecraft minecraft, String name) {
        KeyMapping world = switch (name) {
            case "inventory" -> minecraft.options.keyInventory;
            case "perspective" -> minecraft.options.keyTogglePerspective;
            default -> null;
        };
        if (world != null && minecraft.screen == null) {
            KeyMapping.click(world.getKey());
            until = () -> ticks >= 1;
            return;
        }
        if (name.equals("escape") && minecraft.screen == null) {
            minecraft.pauseGame(false);
            until = () -> ticks >= 1;
            return;
        }
        int code = KEYS.getOrDefault(name, name.length() == 1 ? InputConstants.getKey("key.keyboard." + name).getValue() : -1);
        if (code < 0 || minecraft.screen == null) {
            throw new IllegalArgumentException("no key " + name + (minecraft.screen == null ? " outside a screen" : ""));
        }
        minecraft.screen.keyPressed(code, 0, 0);
    }

    private static void hold(Minecraft minecraft, String[] words) {
        KeyMapping mapping = switch (words[0]) {
            case "forward" -> minecraft.options.keyUp;
            case "back" -> minecraft.options.keyDown;
            case "left" -> minecraft.options.keyLeft;
            case "right" -> minecraft.options.keyRight;
            case "jump" -> minecraft.options.keyJump;
            case "sneak" -> minecraft.options.keyShift;
            case "sprint" -> minecraft.options.keySprint;
            case "use" -> minecraft.options.keyUse;
            case "attack" -> minecraft.options.keyAttack;
            default -> throw new IllegalArgumentException("no key " + words[0] + " to hold");
        };
        if (words[1].equals("on") || words[1].equals("off")) {
            boolean on = words[1].equals("on");
            if (on) {
                HELD.add(mapping);
            } else {
                HELD.remove(mapping);
            }
            mapping.setDown(on);
            return;
        }
        int length = Integer.parseInt(words[1]);
        each = () -> mapping.setDown(ticks < length);
        until = () -> {
            if (ticks >= length) {
                mapping.setDown(false);
                return true;
            }
            return false;
        };
        mapping.setDown(true);
    }

    private static void walk(Minecraft minecraft, String[] target) {
        double x = Double.parseDouble(target[0]);
        double z = Double.parseDouble(target[1]);
        KeyMapping forward = minecraft.options.keyUp;
        KeyMapping jump = minecraft.options.keyJump;
        each = () -> {
            LocalPlayer player = minecraft.player;
            player.setYRot((float) Math.toDegrees(Math.atan2(-(x - player.getX()), z - player.getZ())));
            forward.setDown(true);
            jump.setDown(player.horizontalCollision || player.isInWater());
        };
        until = () -> {
            LocalPlayer player = minecraft.player;
            if (Math.hypot(x - player.getX(), z - player.getZ()) > ARRIVED_BLOCKS) {
                return false;
            }
            forward.setDown(false);
            jump.setDown(false);
            result.addProperty("arrived", "%.1f %.1f %.1f".formatted(player.getX(), player.getY(), player.getZ()));
            return true;
        };
    }

    private static void bench(Minecraft minecraft, int seconds) {
        List<Integer> samples = new ArrayList<>();
        float startYaw = minecraft.player.getYRot();
        each = () -> {
            minecraft.player.setYRot(startYaw + FULL_TURN * ticks / (seconds * TICKS_A_SECOND));
            if (ticks > 0 && ticks % TICKS_A_SECOND == 0) {
                samples.add(minecraft.getFps());
            }
        };
        until = () -> {
            if (ticks < seconds * TICKS_A_SECOND) {
                return false;
            }
            result.addProperty("fps", "average %.0f, lowest %d over %d s".formatted(samples.stream().mapToInt(Integer::intValue).average().orElse(0),
                    samples.stream().mapToInt(Integer::intValue).min().orElse(0), seconds));
            return true;
        };
    }

    private static void graphics(String[] words) {
        if (words.length != 3 || !words[1].equals("shaders")) {
            throw new IllegalArgumentException("graphics takes a step and shaders on or off: graphics high shaders on");
        }
        Graphics.shaders(words[2].equals("on"));
        Graphics.choose(Graphics.valueOf(words[0].toUpperCase(Locale.ROOT)));
        result.addProperty("graphics", Graphics.current().name().toLowerCase(Locale.ROOT) + (Graphics.shaded() ? " with the shader" : " without the shader"));
    }

    private static void save(Minecraft minecraft) {
        MinecraftServer server = minecraft.getSingleplayerServer();
        if (server == null) {
            throw new IllegalStateException("the client is joined to a server, which saves its own world");
        }
        CompletableFuture<Boolean> saved = server.submit(() -> server.saveEverything(false, true, true));
        until = saved::isDone;
    }

    private static void far() {
        if (!FarView.read().generating()) {
            throw new IllegalStateException("Distant Horizons draws no far view in this client; start it with --mode shipped");
        }
        long started = System.nanoTime();
        FarView.Work[] last = {FarView.read()};
        until = () -> {
            if (ticks % TICKS_A_SECOND != 0) {
                return false;
            }
            FarView.Work work = FarView.read();
            boolean still = work.equals(last[0]);
            if (!still) {
                ticks = 0;
            }
            last[0] = work;
            boolean stuck = work.left() > 0 && ticks >= STEP_TICKS / 2;
            if (!still || work.left() > 0 && !stuck) {
                return false;
            }
            result.addProperty("far", "Distant Horizons has drawn the far view, after %.0f s%s".formatted((System.nanoTime() - started) / 1e9, stuck ? ", and " + work : ""));
            return true;
        };
    }

    private static JsonArray log(Minecraft minecraft) {
        JsonArray lines = new JsonArray();
        Path latest = minecraft.gameDirectory.toPath().resolve("logs/latest.log");
        try {
            byte[] bytes = Files.readAllBytes(latest);
            if (bytes.length < logRead) {
                logRead = 0;
            }
            String text = new String(bytes, (int) logRead, bytes.length - (int) logRead, StandardCharsets.UTF_8);
            logRead = bytes.length;
            text.lines().filter(line -> line.contains("/WARN]") || line.contains("/ERROR]")).forEach(lines::add);
        } catch (IOException exception) {
            lines.add("log failed: " + exception.getMessage());
        }
        return lines;
    }
}
