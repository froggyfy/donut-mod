package gw;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;

import javax.net.ssl.SSLSocketFactory;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletionStage;

// Только читает чаты стримов, ничего в них не пишет
final class Stream {
    static String twitch = "", key = "", video = "";
    static boolean tiktok;
    static volatile String status = "Не подключено";

    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static volatile int generation;
    private static volatile Closeable socket;
    private static volatile WebSocket web;

    static void connect(Giveaway gw) {
        disconnect();
        int g = generation;
        status = "Подключаюсь...";
        if (!twitch.isBlank()) run("Twitch", () -> readTwitch(gw, g, twitch.trim().toLowerCase()));
        if (!key.isBlank() && !video.isBlank()) run("YouTube", () -> readYoutube(gw, g, key.trim(), video.trim()));
        if (tiktok) run("TikTok", () -> readTikTok(gw, g));
    }

    static void disconnect() {
        generation++;
        try {
            if (socket != null) socket.close();
        } catch (IOException ignored) {
        }
        if (web != null) web.abort();
        status = "Не подключено";
    }

    interface Task { void run() throws Exception; }

    private static void run(String name, Task task) {
        int g = generation;
        Thread t = new Thread(() -> {
            try {
                task.run();
            } catch (Exception e) {
                // текст ошибки не выводим: в адресе YouTube есть ключ
                if (g == generation) status = name + ": ошибка подключения";
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private static void enter(Giveaway gw, int g, String user, String message) {
        MinecraftClient.getInstance().execute(() -> {
            if (g == generation) gw.enter(user, message);
        });
    }

    private static void readTwitch(Giveaway gw, int g, String channel) throws Exception {
        var s = SSLSocketFactory.getDefault().createSocket("irc.chat.twitch.tv", 6697);
        socket = s;
        var out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
        var in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
        out.print("NICK justinfan48213\r\nJOIN #" + channel + "\r\n");
        out.flush();
        status = "Twitch подключён";
        String line;
        while (g == generation && (line = in.readLine()) != null) {
            if (line.startsWith("PING")) {
                out.print("PONG :tmi.twitch.tv\r\n");
                out.flush();
                continue;
            }
            int cmd = line.indexOf(" PRIVMSG #");
            int text = cmd < 0 ? -1 : line.indexOf(" :", cmd);
            int bang = line.indexOf('!');
            if (text > 0 && bang > 1) enter(gw, g, "tw:" + line.substring(1, bang), line.substring(text + 2));
        }
    }

    private static JsonObject get(String url) throws Exception {
        var res = HTTP.send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) throw new IOException("HTTP " + res.statusCode());
        return JsonParser.parseString(res.body()).getAsJsonObject();
    }

    private static void readYoutube(Giveaway gw, int g, String apiKey, String id) throws Exception {
        String api = "https://www.googleapis.com/youtube/v3/";
        String k = "&key=" + URLEncoder.encode(apiKey, StandardCharsets.UTF_8);
        String chat = get(api + "videos?part=liveStreamingDetails&id=" + URLEncoder.encode(id, StandardCharsets.UTF_8) + k)
            .getAsJsonArray("items").get(0).getAsJsonObject()
            .getAsJsonObject("liveStreamingDetails").get("activeLiveChatId").getAsString();
        status = "YouTube подключён";
        String page = "";
        while (g == generation) {
            JsonObject data = get(api + "liveChat/messages?part=snippet,authorDetails&liveChatId=" + chat + page + k);
            for (var item : data.getAsJsonArray("items")) {
                var o = item.getAsJsonObject();
                var snippet = o.getAsJsonObject("snippet");
                if (!snippet.has("displayMessage")) continue;
                enter(gw, g, "yt:" + o.getAsJsonObject("authorDetails").get("channelId").getAsString(),
                    snippet.get("displayMessage").getAsString());
            }
            page = "&pageToken=" + data.get("nextPageToken").getAsString();
            Thread.sleep(Math.max(5000, data.get("pollingIntervalMillis").getAsLong()));
        }
    }

    // TikTok читается через программу TikFinity, запущенную на этом же компьютере
    private static void readTikTok(Giveaway gw, int g) {
        web = HTTP.newWebSocketBuilder().buildAsync(URI.create("ws://localhost:21213/"), new WebSocket.Listener() {
            private final StringBuilder buffer = new StringBuilder();

            @Override
            public CompletionStage<?> onText(WebSocket ws, CharSequence part, boolean last) {
                buffer.append(part);
                if (last) {
                    try {
                        var o = JsonParser.parseString(buffer.toString()).getAsJsonObject();
                        if ("chat".equals(o.get("event").getAsString())) {
                            var d = o.getAsJsonObject("data");
                            enter(gw, g, "tt:" + d.get("uniqueId").getAsString(), d.get("comment").getAsString());
                        }
                    } catch (RuntimeException ignored) {
                        // событие другого формата
                    }
                    buffer.setLength(0);
                }
                ws.request(1);
                return null;
            }
        }).join();
        status = "TikTok (TikFinity) подключён";
    }
}
