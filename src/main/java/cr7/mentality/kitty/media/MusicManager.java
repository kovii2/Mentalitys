package cr7.mentality.kitty.media;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import dev.redstones.mediaplayerinfo.IMediaSession;
import dev.redstones.mediaplayerinfo.MediaInfo;
import dev.redstones.mediaplayerinfo.MediaPlayerInfo;
import lombok.Getter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import java.io.ByteArrayInputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static cr7.mentality.IMinecraft.mc;

public final class MusicManager {
    private static final MusicManager INSTANCE = new MusicManager();
    public static MusicManager getInstance() { return INSTANCE; }

    private interface WinMediaKeys extends Library {
        WinMediaKeys INSTANCE = Native.load("user32", WinMediaKeys.class);
        void keybd_event(byte bVk, byte bScan, int dwFlags, int dwExtraInfo);
    }

    private interface Ole32 extends Library {
        Ole32 INSTANCE = Native.load("ole32", Ole32.class);
        int CoInitializeEx(Pointer pvReserved, int dwCoInit);
        void CoUninitialize();
    }

    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .build();

    public static class LyricLine {
        public final long timeMs;
        public final String text;
        public LyricLine(long timeMs, String text) {
            this.timeMs = timeMs;
            this.text = text;
        }
    }

    @Getter
    private String currentTitle = "No media playing";
    @Getter
    private String currentArtist = "Unknown";
    @Getter
    private volatile boolean isPlaying = false;
    @Getter
    private long trackDurationMs = 0;
    private volatile long anchorPosMs = 0;
    private volatile long anchorSysTime = System.currentTimeMillis();
    @Getter
    private volatile List<LyricLine> lyrics = Collections.emptyList();
    private final Map<String, List<LyricLine>> lyricsCache = new java.util.concurrent.ConcurrentHashMap<>();
    private final AtomicLong lyricsRequestId = new AtomicLong(0);

    @Getter
    private Identifier coverTexture = null;
    private byte[] lastCoverBytes = null;

    private MusicManager() {
        Thread worker = new Thread(this::pollLoop, "MusicManager-Worker");
        worker.setDaemon(true);
        worker.start();
    }

    private void pollLoop() {
        try {
            Ole32.INSTANCE.CoInitializeEx(null, 0x0);
        } catch (Throwable ignored) {}

        while (true) {
            try {
                updateFromSessions();
                Thread.sleep(500);
            } catch (InterruptedException e) {
                break;
            } catch (Throwable ignored) {}
        }

        try {
            Ole32.INSTANCE.CoUninitialize();
        } catch (Throwable ignored) {}
    }

    private boolean isTelegram(IMediaSession session) {
        if (session == null) return true;
        try {
            String owner = session.getOwner();
            if (owner != null) {
                String o = owner.toLowerCase();
                if (o.contains("telegram") || o.contains("kotatogram") || o.contains("unigram") || o.contains("ayugram")) {
                    return true;
                }
            }
        } catch (Throwable ignored) {}

        try {
            MediaInfo m = session.getMedia();
            if (m != null) {
                String title = m.getTitle() != null ? m.getTitle().toLowerCase() : "";
                String artist = m.getArtist() != null ? m.getArtist().toLowerCase() : "";
                if (title.contains("telegram") || artist.contains("telegram")
                        || title.contains("voice message") || title.contains("голосовое сообщение")) {
                    return true;
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private void updateFromSessions() {
        try {
            List<IMediaSession> sessions = MediaPlayerInfo.Instance.getMediaSessions();
            if (sessions == null || sessions.isEmpty()) {
                this.isPlaying = false;
                return;
            }

            IMediaSession activeSession = null;
            for (IMediaSession s : sessions) {
                if (isTelegram(s)) continue;
                try {
                    MediaInfo m = s.getMedia();
                    if (m != null && m.getPlaying()) {
                        activeSession = s;
                        break;
                    }
                } catch (Throwable ignored) {}
            }

            if (activeSession == null) {
                for (IMediaSession s : sessions) {
                    if (!isTelegram(s)) {
                        try {
                            if (s.getMedia() != null) {
                                activeSession = s;
                                break;
                            }
                        } catch (Throwable ignored) {}
                    }
                }
            }

            if (activeSession != null && activeSession.getMedia() != null) {
                MediaInfo info = activeSession.getMedia();
                boolean playing = info.getPlaying();

                long rawDur = info.getDuration();
                long rawPos = info.getPosition();

                boolean is100ns = rawDur > 5_000_000L || rawPos > 5_000_000L;
                long durMs = is100ns ? (rawDur / 10_000L) : rawDur;
                long reportedPos = is100ns ? (rawPos / 10_000L) : rawPos;

                if (durMs > 0 && durMs < 1000 && reportedPos < 1000) {
                    durMs *= 1000L;
                    reportedPos *= 1000L;
                }

                this.trackDurationMs = durMs;
                String title = info.getTitle() != null ? info.getTitle().trim() : "Unknown";
                String artist = (info.getArtist() != null && !info.getArtist().trim().isEmpty()) ? info.getArtist().trim() : "Unknown";

                long now = System.currentTimeMillis();
                synchronized (this) {
                    if (!title.equalsIgnoreCase(this.currentTitle) || !artist.equalsIgnoreCase(this.currentArtist)) {
                        this.currentTitle = title;
                        this.currentArtist = artist;
                        this.anchorPosMs = reportedPos;
                        this.anchorSysTime = now;
                        fetchSmartLyrics(artist, title, this.trackDurationMs);
                    } else {
                        long expectedPos = this.anchorPosMs + (this.isPlaying ? (now - this.anchorSysTime) : 0);
                        if (Math.abs(reportedPos - expectedPos) > 1000L || reportedPos < expectedPos - 400L) {
                            this.anchorPosMs = reportedPos;
                            this.anchorSysTime = now;
                        }
                    }
                    this.isPlaying = playing;
                }

                byte[] artwork = info.getArtworkPng();
                if (artwork != null && artwork.length > 0 && !Arrays.equals(artwork, lastCoverBytes)) {
                    this.lastCoverBytes = artwork;
                    loadCoverFromBytes(artwork);
                }
            } else {
                this.isPlaying = false;
            }
        } catch (Throwable ignored) {}
    }

    private void loadCoverFromBytes(byte[] bytes) {
        try {
            NativeImage image = NativeImage.read(new ByteArrayInputStream(bytes));
           mc.execute(() -> {
                try {
                    Identifier id = Identifier.fromNamespaceAndPath("mentality", "music_cover_" + System.currentTimeMillis());
                    DynamicTexture texture = new DynamicTexture(() -> "music_cover", image);
                    mc.getTextureManager().register(id, texture);
                    this.coverTexture = id;
                } catch (Exception ignored) {}
            });
        } catch (Exception ignored) {}
    }

    private void fetchSmartLyrics(String rawArtist, String rawTitle, long durationMs) {
        this.lyrics = Collections.emptyList();
        final long reqId = lyricsRequestId.incrementAndGet();

        new Thread(() -> {
            try {
                String title = rawTitle.replaceAll("(?i)\\s*[\\[\\(](?:Prod\\.|feat\\.|ft\\.|Official|Audio|Video|Remix|Remaster(?:ed)?).*?[\\]\\)]", "")
                        .replaceAll("(?i)\\s*-\\s*(?:Official|Audio|Video|Remaster).*$", "")
                        .replaceAll("[\"«»“”]", "")
                        .trim();

                String artist = (rawArtist != null) ? rawArtist.replaceAll("[\"«»“”]", "").trim() : "";

                if ((artist.isEmpty() || artist.equalsIgnoreCase("Unknown")) && title.contains(" - ")) {
                    String[] parts = title.split(" - ", 2);
                    artist = parts[0].trim();
                    title = parts[1].trim();
                }
                if (!artist.isEmpty() && !artist.equalsIgnoreCase("Unknown")) {
                    String lTitle = title.toLowerCase();
                    String lArtist = artist.toLowerCase();
                    if (lTitle.startsWith(lArtist + " - ")) {
                        title = title.substring(artist.length() + 3).trim();
                    } else if (lTitle.startsWith(lArtist + " ")) {
                        title = title.substring(artist.length() + 1).trim();
                    }
                }

                String cleanArtist = (!artist.equalsIgnoreCase("Unknown") && !artist.isEmpty())
                        ? artist.split("(?i)\\s+(?:feat\\.?|ft\\.?)\\s+|,\\s*", 2)[0].trim()
                        : "";

                int targetDurSec = (int) (durationMs / 1000L);

                String cacheKey = normalize(cleanArtist) + "|" + normalize(title) + "|" + (targetDurSec / 2);
                List<LyricLine> cachedLyrics = lyricsCache.get(cacheKey);
                if (cachedLyrics != null) {
                    if (reqId == lyricsRequestId.get()) this.lyrics = cachedLyrics;
                    return;
                }

                String lyricsData = null;

                if (!cleanArtist.isEmpty()) {
                    lyricsData = fetchExactLrc(cleanArtist, title, targetDurSec);
                }

                if (lyricsData == null && !cleanArtist.isEmpty()) {
                    String query = cleanArtist + " " + title;
                    lyricsData = searchLrcLibStrict(query, cleanArtist, title, targetDurSec);
                }

                if (lyricsData == null) {
                    lyricsData = searchLrcLibStrict(title, cleanArtist, title, targetDurSec);
                }

                if (lyricsData != null && reqId == lyricsRequestId.get()) {
                    List<LyricLine> parsed = parseLrc(lyricsData);
                    if (!parsed.isEmpty()) lyricsCache.put(cacheKey, parsed);
                }
            } catch (Throwable ignored) {}
        }, "Lyrics-Worker-" + reqId).start();
    }

    private String fetchExactLrc(String artist, String title, int targetDurSec) {
        try {
            StringBuilder sb = new StringBuilder("https://lrclib.net/api/get?");
            sb.append("artist_name=").append(URLEncoder.encode(artist, StandardCharsets.UTF_8));
            sb.append("&track_name=").append(URLEncoder.encode(title, StandardCharsets.UTF_8));
            if (targetDurSec > 0) {
                sb.append("&duration=").append(targetDurSec);
            }

            Request req = new Request.Builder()
                    .url(sb.toString())
                    .header("User-Agent", "mentalityClient/1.2 (MinecraftMod)")
                    .build();

            try (Response res = httpClient.newCall(req).execute()) {
                if (res.isSuccessful() && res.body() != null) {
                    JsonObject obj = JsonParser.parseString(res.body().string()).getAsJsonObject();
                    if (obj.has("syncedLyrics") && !obj.get("syncedLyrics").isJsonNull()
                            && isAcceptableMatch(obj, artist, title, targetDurSec)) {
                        return obj.get("syncedLyrics").getAsString();
                    }
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private String searchLrcLibStrict(String query, String expectedArtist, String expectedTitle, int targetDurSec) {
        try {
            String url = "https://lrclib.net/api/search?q=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
            Request req = new Request.Builder()
                    .url(url)
                    .header("User-Agent", "mentalityClient/1.2 (MinecraftMod)")
                    .build();

            try (Response res = httpClient.newCall(req).execute()) {
                if (res.isSuccessful() && res.body() != null) {
                    JsonElement root = JsonParser.parseString(res.body().string());
                    if (!root.isJsonArray()) return null;

                    JsonArray list = root.getAsJsonArray();
                    JsonObject bestMatch = null;
                    int bestScore = Integer.MIN_VALUE;

                    for (JsonElement el : list) {
                        if (!el.isJsonObject()) continue;
                        JsonObject item = el.getAsJsonObject();

                        if (!item.has("syncedLyrics") || item.get("syncedLyrics").isJsonNull()) continue;
                        String lrc = item.get("syncedLyrics").getAsString();
                        if (lrc == null || lrc.trim().isEmpty()) continue;

                        if (!isAcceptableMatch(item, expectedArtist, expectedTitle, targetDurSec)) continue;

                        float titleSim = similarity(normalize(expectedTitle), normalize(textOf(item, "trackName")));
                        float artistSim = similarity(normalize(expectedArtist), normalize(textOf(item, "artistName")));
                        int score = Math.round(titleSim * 1000.0F + artistSim * 600.0F);

                        int itemDur = durationOf(item);
                        if (targetDurSec > 0 && itemDur > 0) {
                            score -= Math.min(300, Math.abs(itemDur - targetDurSec) * 8);
                        }

                        if (score > bestScore) {
                            bestScore = score;
                            bestMatch = item;
                        }
                    }

                    if (bestMatch != null) {
                        return bestMatch.get("syncedLyrics").getAsString();
                    }
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static String textOf(JsonObject obj, String field) {
        return obj.has(field) && !obj.get(field).isJsonNull() ? obj.get(field).getAsString() : "";
    }

    private static int durationOf(JsonObject obj) {
        if (!obj.has("duration") || obj.get("duration").isJsonNull()) return 0;
        try {
            return (int) Math.round(obj.get("duration").getAsDouble());
        } catch (Throwable ignored) {
            return 0;
        }
    }


    private static boolean isAcceptableMatch(JsonObject item, String wantArtist, String wantTitle, int targetDurSec) {
        String title = normalize(wantTitle);
        String artist = normalize(wantArtist);
        String itemTitle = normalize(textOf(item, "trackName"));
        String itemArtist = normalize(textOf(item, "artistName"));

        if (title.isEmpty() || itemTitle.isEmpty()) return false;
        if (similarity(title, itemTitle) < 0.86F) return false;
        if (!artist.isEmpty() && similarity(artist, itemArtist) < 0.55F) return false;

        int itemDur = durationOf(item);
        if (targetDurSec > 0 && itemDur > 0 && Math.abs(itemDur - targetDurSec) > 10) return false;

        String lrc = textOf(item, "syncedLyrics");
        return countTimedLines(lrc) >= 4;
    }

    private static int countTimedLines(String lrc) {
        if (lrc == null || lrc.isEmpty()) return 0;
        int count = 0;
        Matcher m = Pattern.compile("\\[\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?\\]").matcher(lrc);
        while (m.find()) count++;
        return count;
    }

    private static String normalize(String value) {
        if (value == null || value.isEmpty()) return "";
        String s = value.toLowerCase(Locale.ROOT);
        s = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        s = s.replaceAll("\\([^)]*\\)|\\[[^\\]]*\\]", " ");
        s = s.replaceAll("(?i)\\b(feat\\.?|ft\\.?|prod\\.?|official|audio|video|lyrics?|remaster(?:ed)?|remix|sped up|slowed|nightcore|version|edit)\\b.*$", " ");
        s = s.replaceAll("[^\\p{L}\\p{N}]+", " ");
        return s.trim().replaceAll("\\s+", " ");
    }

    private static float similarity(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) return 0.0F;
        if (a.equals(b)) return 1.0F;
        if (a.length() < 2 || b.length() < 2) return 1.0F;

        HashMap<String, Integer> grams = new HashMap<>();
        for (int i = 0; i < a.length() - 1; i++) grams.merge(a.substring(i, i + 2), 1, Integer::sum);

        int hits = 0;
        int total = 0;
        for (int i = 0; i < b.length() - 1; i++) {
            String gram = b.substring(i, i + 2);
            Integer left = grams.get(gram);
            if (left != null && left > 0) {
                hits++;
                grams.put(gram, left - 1);
            }
            total++;
        }
        return (2.0F * hits) / (float) ((a.length() - 1) + total);
    }

    private static long timeTagToMs(Matcher m) {
        long minutes = Long.parseLong(m.group(1));
        long seconds = Long.parseLong(m.group(2));
        long millis = 0L;
        if (m.group(3) != null) {
            String fraction = m.group(3);
            if (fraction.length() == 1) millis = Long.parseLong(fraction) * 100L;
            else if (fraction.length() == 2) millis = Long.parseLong(fraction) * 10L;
            else millis = Long.parseLong(fraction.substring(0, 3));
        }
        return minutes * 60000L + seconds * 1000L + millis;
    }

    private List<LyricLine> parseLrc(String lrc) {
        List<LyricLine> parsed = new ArrayList<>();
        if (lrc == null || lrc.isEmpty()) {
            this.lyrics = Collections.emptyList();
            return this.lyrics;
        }

        long offsetMs = 0L;
        Matcher offsetMatcher = Pattern.compile("\\[offset:\\s*([+-]?\\d+)\\]", Pattern.CASE_INSENSITIVE).matcher(lrc);
        if (offsetMatcher.find()) {
            try {
                offsetMs = Long.parseLong(offsetMatcher.group(1));
            } catch (NumberFormatException ignored) {}
        }

        Pattern timeTag = Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?\\]");
        Pattern wordTag = Pattern.compile("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>");

        for (String rawLine : lrc.split("\\r?\\n")) {
            List<Long> times = new ArrayList<>(1);
            Matcher tm = timeTag.matcher(rawLine);
            int textStart = 0;
            while (tm.find()) {
                times.add(timeTagToMs(tm));
                textStart = tm.end();
            }
            if (times.isEmpty()) continue;

            String text = wordTag.matcher(rawLine.substring(textStart)).replaceAll("").trim();
            if (text.isEmpty()) continue;

            for (long time : times) {
                parsed.add(new LyricLine(Math.max(0L, time + offsetMs), text));
            }
        }

        parsed.sort(Comparator.comparingLong(l -> l.timeMs));

        List<LyricLine> unique = new ArrayList<>(parsed.size());
        for (LyricLine line : parsed) {
            if (!unique.isEmpty()) {
                LyricLine last = unique.get(unique.size() - 1);
                if (last.timeMs == line.timeMs && last.text.equals(line.text)) continue;
            }
            unique.add(line);
        }

        this.lyrics = Collections.unmodifiableList(unique);
        return this.lyrics;
    }

    public void mediaPlayPause() { new Thread(() -> sendKey((byte) 0xB3)).start(); }
    public void mediaNext() { new Thread(() -> sendKey((byte) 0xB0)).start(); }
    public void mediaPrev() { new Thread(() -> sendKey((byte) 0xB1)).start(); }

    private void sendKey(byte vk) {
        try {
            WinMediaKeys.INSTANCE.keybd_event(vk, (byte) 0, 0, 0);
            WinMediaKeys.INSTANCE.keybd_event(vk, (byte) 0, 2, 0);
        } catch (Throwable ignored) {}
    }

    public boolean hasMedia() {
        return currentTitle != null && !currentTitle.isEmpty() && !currentTitle.equalsIgnoreCase("No media playing");
    }

    public long getTrackPositionMs() {
        if (!isPlaying) {
            return anchorPosMs;
        }
        return anchorPosMs + (System.currentTimeMillis() - anchorSysTime);
    }
}