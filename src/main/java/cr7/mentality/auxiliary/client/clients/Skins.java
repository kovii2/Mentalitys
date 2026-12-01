package cr7.mentality.auxiliary.client.clients;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.yggdrasil.ProfileResult;
import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.mojang.blaze3d.textures.GpuTextureView;
import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.network.NetworkUtils;
import lombok.Generated;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.player.PlayerSkin;

public final class Skins implements IMinecraft {
    public static final int MAX_NAMES = 512;
    public static final int MAX_PENDING = 64;
    public static final long RETRY_DELAY_MS = 300000L;

    public final IdentityHashMap<GpuTextureView, Integer> borrowed = new IdentityHashMap<>();
    public static final Map<String, Identifier> CACHE = new ConcurrentHashMap<>();
    public static final Map<String, Boolean> SLIM = new ConcurrentHashMap<>();
    public static final Map<Identifier, byte[]> ALPHA_MASKS = new ConcurrentHashMap<>();
    public static final Map<Identifier, Boolean> MASK_LOADING = new ConcurrentHashMap<>();
    public static final Map<String, Boolean> LOADING = new ConcurrentHashMap<>();
    public static final Map<String, Identifier> FALLBACKS = new ConcurrentHashMap<>();
    public static final Map<String, Long> NEXT_RETRY_AT = new ConcurrentHashMap<>();
    public static final Map<String, Long> LAST_ACCESS = new ConcurrentHashMap<>();
    public static volatile long lastPruneAt;
    public static final Executor EXECUTOR = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "SkinLoader");
        thread.setDaemon(true);
        return thread;
    });

    public static Identifier getSkin(String name) {
        if (name != null && !name.isBlank()) {
            String key = name.toLowerCase(Locale.ROOT);
            long now = System.currentTimeMillis();
            LAST_ACCESS.put(key, now);
            pruneIfNeeded(now);
            Identifier cached = CACHE.get(key);
            if (cached != null) {
                return cached;
            }

            if (LOADING.size() < 64 && now >= NEXT_RETRY_AT.getOrDefault(key, 0L) && LOADING.putIfAbsent(key, true) == null) {
                loadAsync(name, key);
            }

            Identifier fallback = FALLBACKS.get(key);
            if (fallback != null) {
                return fallback;
            }

            Identifier created = DefaultPlayerSkin.get(NetworkUtils.offlineUUID(name)).body().texturePath();
            Identifier raced = FALLBACKS.putIfAbsent(key, created);
            return raced != null ? raced : created;
        } else {
            return DefaultPlayerSkin.getDefaultTexture();
        }
    }

    public int getSkinGlId(String name) {
        try {
            AbstractTexture texture = mc.getTextureManager().getTexture(getSkin(name));
            return id(texture);
        } catch (Exception var2) {
            return -1;
        }
    }

    public static boolean isSlim(String name) {
        return SLIM.getOrDefault(name.toLowerCase(Locale.ROOT), DefaultPlayerSkin.get(NetworkUtils.offlineUUID(name)).model().name().equals("SLIM"));
    }

    public static byte[] getLayerMask(String name) {
        Identifier id = getSkin(name);
        byte[] cached = ALPHA_MASKS.get(id);
        if (cached != null) {
            return cached.length == 4096 ? cached : null;
        }

        if (mc.getTextureManager().getTexture(id) instanceof DynamicTexture dynamic) {
            NativeImage pixels = dynamic.getPixels();
            if (pixels != null && !pixels.isClosed() && pixels.getWidth() == 64 && pixels.getHeight() == 64) {
                byte[] mask = new byte[4096];

                for (int y = 0; y < 64; y++) {
                    for (int x = 0; x < 64; x++) {
                        mask[y * 64 + x] = (byte)(pixels.getPixel(x, y) >>> 24);
                    }
                }

                ALPHA_MASKS.put(id, mask);
                return mask;
            }
        }

        if (ALPHA_MASKS.size() < 512 && MASK_LOADING.putIfAbsent(id, true) == null) {
            CompletableFuture.runAsync(() -> {
                byte[] maskx = new byte[0];

                try {
                    Optional<Resource> resource = mc.getResourceManager().getResource(id);
                    if (resource.isPresent()) {
                        try (InputStream stream = resource.get().open()) {
                            NativeImage image = NativeImage.read(stream);

                            try {
                                if (image.getWidth() == 64 && image.getHeight() == 64) {
                                    maskx = new byte[4096];

                                    for (int yx = 0; yx < 64; yx++) {
                                        for (int xx = 0; xx < 64; xx++) {
                                            maskx[yx * 64 + xx] = (byte)(image.getPixel(xx, yx) >>> 24);
                                        }
                                    }
                                }
                            } catch (Throwable t$) {
                                if (image != null) {
                                    try {
                                        image.close();
                                    } catch (Throwable x2) {
                                        t$.addSuppressed(x2);
                                    }
                                }

                                throw t$;
                            }

                            if (image != null) {
                                image.close();
                            }
                        }
                    }
                } catch (Exception var12) {
                }

                ALPHA_MASKS.put(id, maskx);
                MASK_LOADING.remove(id);
            }, EXECUTOR);
        }

        return null;
    }

    public static void loadAsync(String name, String key) {
        CompletableFuture.runAsync(() -> {
            try {
                UUID uuid = fetchUuid(name);
                if (uuid == null) {
                    failedLookup(key);
                    return;
                }

                PlayerSkin fallbackSkin = DefaultPlayerSkin.get(uuid);
                FALLBACKS.put(key, fallbackSkin.body().texturePath());
                SLIM.put(key, fallbackSkin.model().name().equals("SLIM"));
                ProfileResult result = mc.services().sessionService().fetchProfile(uuid, true);
                if (result == null || !uuid.equals(result.profile().id()) || !result.profile().properties().containsKey("textures")) {
                    failedLookup(key);
                    return;
                }

                CompletableFuture<Optional<PlayerSkin>> future = mc.getSkinManager().get(result.profile());
                future.copy().orTimeout(30L, TimeUnit.SECONDS).whenComplete((skin, error) -> {
                    if (error == null && skin != null && skin.isPresent()) {
                        CACHE.put(key, skin.get().body().texturePath());
                        SLIM.put(key, skin.get().model().name().equals("SLIM"));
                        FALLBACKS.remove(key);
                        NEXT_RETRY_AT.remove(key);
                        LOADING.remove(key);
                    } else {
                        failedLookup(key);
                    }
                });
            } catch (Exception ignored) {
                failedLookup(key);
            }
        }, EXECUTOR).exceptionally(error -> {
            failedLookup(key);
            return null;
        });
    }

    public static void failedLookup(String key) {
        NEXT_RETRY_AT.put(key, System.currentTimeMillis() + 300000L);
        LOADING.remove(key);
    }

    public static void pruneIfNeeded(long now) {
        if (LAST_ACCESS.size() > 512 && now - lastPruneAt >= 60000L) {
            lastPruneAt = now;
            ArrayList<java.util.Map.Entry<String, Long>> oldest = new ArrayList<>(LAST_ACCESS.entrySet());
            oldest.sort(Comparator.comparingLong(entryx -> (Long)entryx.getValue()));
            int excess = oldest.size() - 512;

            for (java.util.Map.Entry<String, Long> entry : oldest) {
                if (excess <= 0) {
                    break;
                }

                String key = entry.getKey();
                if (!LOADING.containsKey(key) && LAST_ACCESS.remove(key, entry.getValue())) {
                    Identifier removedSkin = CACHE.remove(key);
                    if (removedSkin != null) {
                        ALPHA_MASKS.remove(removedSkin);
                    }

                    SLIM.remove(key);
                    FALLBACKS.remove(key);
                    NEXT_RETRY_AT.remove(key);
                    excess--;
                }
            }
        }
    }

    public static UUID fetchUuid(String name) {
        try {
            HttpURLConnection connection = (HttpURLConnection)URI.create("https://api.mojang.com/users/profiles/minecraft/" + name).toURL().openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            connection.setRequestProperty("User-Agent", "Javelin/26.1.2");
            if (connection.getResponseCode() != 200) {
                connection.disconnect();
                return null;
            }

            try (InputStreamReader reader = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                if (json.has("id")) {
                    return undashedUuid(json.get("id").getAsString());
                }
            } finally {
                connection.disconnect();
            }
        } catch (Exception var13) {
        }

        return null;
    }

    public static UUID undashedUuid(String id) {
        try {
            if (id.length() == 32) {
                id = id.substring(0, 8) + "-" + id.substring(8, 12) + "-" + id.substring(12, 16) + "-" + id.substring(16, 20) + "-" + id.substring(20);
            }

            return UUID.fromString(id);
        } catch (Exception var2) {
            return null;
        }
    }
    public static int id(AbstractTexture texture) {
        if (texture == null || texture.getTextureView() == null) {
            return -1;
        } else {
            return texture.getTexture() instanceof GlTexture gl ? gl.glId() : -1;
        }
    }


    @Generated
    public Skins() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }
}
