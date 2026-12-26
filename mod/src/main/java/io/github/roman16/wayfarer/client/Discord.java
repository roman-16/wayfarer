package io.github.roman16.wayfarer.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.EOFException;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.slf4j.Logger;

final class Discord {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String MINECRAFT = "356875570916753438";
    private static final String SOCKET = "discord-ipc-";
    private static final int SOCKETS = 10;
    private static final String[] SOCKET_FOLDERS = {"", "app/com.discordapp.Discord", "snap.discord"};
    private static final String[] TEMPORARY_FOLDERS = {"XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"};
    private static final int HANDSHAKE = 0;
    private static final int FRAME = 1;
    private static final int CLOSE = 2;
    private static final int PING = 3;
    private static final int PONG = 4;
    private static final int HEADER_BYTES = 8;
    private static final int LARGEST_FRAME_BYTES = 1 << 20;
    private static final long UPDATE_SECONDS = 15;
    private static final long RETRY_SECONDS = 60;
    private static final long STARTED = System.currentTimeMillis();
    private static final Set<String> said = new HashSet<>();
    private static volatile Status wanted;
    private static ScheduledExecutorService worker;
    private static Pipe pipe;
    private static Status sent;
    private static long sentAt;
    private static long triedAt = System.nanoTime() - TimeUnit.SECONDS.toNanos(RETRY_SECONDS);

    private Discord() {}

    record Status(String details, String state, String image, String imageText) {
        String line() {
            return details + " | " + state;
        }
    }

    static synchronized void show(Status status) {
        wanted = status;
        if (worker == null) {
            worker = Executors.newSingleThreadScheduledExecutor(task -> {
                Thread thread = new Thread(task, "Discord status");
                thread.setDaemon(true);
                return thread;
            });
            worker.scheduleWithFixedDelay(Discord::update, 0, UPDATE_SECONDS, TimeUnit.SECONDS);
        }
    }

    private static void update() {
        Status status = wanted;
        long now = System.nanoTime();
        if (status.equals(sent) && now - sentAt < TimeUnit.SECONDS.toNanos(RETRY_SECONDS)) {
            return;
        }
        if (pipe == null) {
            if (now - triedAt < TimeUnit.SECONDS.toNanos(RETRY_SECONDS)) {
                return;
            }
            triedAt = now;
            pipe = open();
            if (pipe == null) {
                return;
            }
        }
        try {
            if (sent == null) {
                handshake();
            }
            send(status);
            sent = status;
            sentAt = now;
        } catch (IOException exception) {
            close();
        }
    }

    private static void handshake() throws IOException {
        JsonObject hello = new JsonObject();
        hello.addProperty("v", 1);
        hello.addProperty("client_id", MINECRAFT);
        write(HANDSHAKE, hello);
        read();
    }

    private static void send(Status status) throws IOException {
        JsonObject timestamps = new JsonObject();
        timestamps.addProperty("start", STARTED);
        JsonObject assets = new JsonObject();
        assets.addProperty("large_image", status.image());
        assets.addProperty("large_text", status.imageText());
        JsonObject activity = new JsonObject();
        activity.addProperty("details", status.details());
        activity.addProperty("state", status.state());
        activity.add("timestamps", timestamps);
        activity.add("assets", assets);
        JsonObject arguments = new JsonObject();
        arguments.addProperty("pid", ProcessHandle.current().pid());
        arguments.add("activity", activity);
        JsonObject command = new JsonObject();
        command.addProperty("cmd", "SET_ACTIVITY");
        command.add("args", arguments);
        command.addProperty("nonce", UUID.randomUUID().toString());
        write(FRAME, command);
        JsonObject reply = read();
        if (reply.has("evt") && "ERROR".equals(reply.get("evt").getAsString())) {
            fail(reply.getAsJsonObject("data").get("message").getAsString());
        }
    }

    private static void write(int opcode, JsonObject payload) throws IOException {
        byte[] json = payload.toString().getBytes(StandardCharsets.UTF_8);
        ByteBuffer frame = ByteBuffer.allocate(HEADER_BYTES + json.length).order(ByteOrder.LITTLE_ENDIAN);
        frame.putInt(opcode).putInt(json.length).put(json);
        pipe.write(frame.array());
    }

    private static JsonObject read() throws IOException {
        while (true) {
            byte[] header = new byte[HEADER_BYTES];
            pipe.read(header);
            ByteBuffer fields = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
            int opcode = fields.getInt();
            int length = fields.getInt();
            if (length < 0 || length > LARGEST_FRAME_BYTES) {
                throw new IOException("a frame of " + length + " bytes");
            }
            byte[] body = new byte[length];
            pipe.read(body);
            JsonObject payload = JsonParser.parseString(new String(body, StandardCharsets.UTF_8)).getAsJsonObject();
            switch (opcode) {
                case FRAME -> {
                    return payload;
                }
                case PING -> write(PONG, payload);
                case CLOSE -> {
                    fail(payload.has("message") ? payload.get("message").getAsString() : payload.toString());
                    throw new EOFException();
                }
                default -> throw new IOException("opcode " + opcode);
            }
        }
    }

    private static void fail(String why) {
        if (said.add(why)) {
            LOGGER.warn("Discord status failed: {}", why);
        }
    }

    private static void close() {
        try {
            pipe.close();
        } catch (IOException alreadyClosed) {
        }
        pipe = null;
        sent = null;
    }

    private static Pipe open() {
        if (System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows")) {
            for (int number = 0; number < SOCKETS; number++) {
                try {
                    return new WindowsPipe(new RandomAccessFile("\\\\.\\pipe\\" + SOCKET + number, "rw"));
                } catch (FileNotFoundException absent) {
                }
            }
            return null;
        }
        Set<Path> folders = new LinkedHashSet<>();
        Stream.of(TEMPORARY_FOLDERS).map(System::getenv).filter(Objects::nonNull).map(Path::of).forEach(folders::add);
        folders.add(Path.of("/tmp"));
        for (Path folder : folders) {
            for (String inside : SOCKET_FOLDERS) {
                for (int number = 0; number < SOCKETS; number++) {
                    Path socket = folder.resolve(inside).resolve(SOCKET + number);
                    if (Files.exists(socket)) {
                        try {
                            return new UnixPipe(SocketChannel.open(UnixDomainSocketAddress.of(socket)));
                        } catch (IOException stale) {
                        }
                    }
                }
            }
        }
        return null;
    }

    private interface Pipe {
        void write(byte[] bytes) throws IOException;

        void read(byte[] bytes) throws IOException;

        void close() throws IOException;
    }

    private record UnixPipe(SocketChannel channel) implements Pipe {
        @Override
        public void write(byte[] bytes) throws IOException {
            ByteBuffer buffer = ByteBuffer.wrap(bytes);
            while (buffer.hasRemaining()) {
                channel.write(buffer);
            }
        }

        @Override
        public void read(byte[] bytes) throws IOException {
            ByteBuffer buffer = ByteBuffer.wrap(bytes);
            while (buffer.hasRemaining()) {
                if (channel.read(buffer) < 0) {
                    throw new EOFException();
                }
            }
        }

        @Override
        public void close() throws IOException {
            channel.close();
        }
    }

    private record WindowsPipe(RandomAccessFile file) implements Pipe {
        @Override
        public void write(byte[] bytes) throws IOException {
            file.write(bytes);
        }

        @Override
        public void read(byte[] bytes) throws IOException {
            file.readFully(bytes);
        }

        @Override
        public void close() throws IOException {
            file.close();
        }
    }
}
