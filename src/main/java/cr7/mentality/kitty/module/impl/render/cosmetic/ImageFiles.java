package cr7.mentality.kitty.module.impl.render.cosmetic;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.Locale;
import java.util.function.Consumer;

import static cr7.mentality.IMinecraft.mc;


public final class ImageFiles {
    private ImageFiles() {
    }

    public static void choose(Consumer<File> onPick) {
        Thread thread = new Thread(() -> {
            FileDialog dialog = null;
            try {
                dialog = new FileDialog((Frame) null, "Выберите изображение", FileDialog.LOAD);
                dialog.setFilenameFilter((dir, name) -> isImage(name));
                dialog.setFile("*.png;*.jpg;*.jpeg");
                dialog.setVisible(true);
                String name = dialog.getFile();
                if (name != null && !name.isEmpty()) {
                    onPick.accept(new File(dialog.getDirectory(), name));
                }
            } catch (Throwable ignored) {
            } finally {
                if (dialog != null) {
                    dialog.dispose();
                }
            }
        }, "mentality-image-picker");
        thread.setDaemon(true);
        thread.start();
    }

    public static boolean isImage(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg");
    }

    public static String label(String path) {
        if (path == null || path.isEmpty()) return "";
        String name = new File(path).getName();
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            name = name.substring(0, dot);
        }
        if (name.length() > 12) {
            name = name.substring(0, 11) + "…";
        }
        return name;
    }

    public static void loadSkin(File file, Consumer<Identifier> ready) {
        load(file, true, ready);
    }

    public static void loadCape(File file, Consumer<Identifier> ready) {
        load(file, false, ready);
    }

    public static void downloadSkin(String url, Consumer<Identifier> ready) {
        download(url, true, ready);
    }

    public static void downloadCape(String url, Consumer<Identifier> ready) {
        download(url, false, ready);
    }

    private static void load(File file, boolean skin, Consumer<Identifier> ready) {
        if (file == null) return;
        String path = file.getAbsolutePath();
        Thread thread = new Thread(() -> {
            try (InputStream in = new FileInputStream(file)) {
                NativeImage image = NativeImage.read(in);
                finish(image, skin, (skin ? "skin_" : "cape_") + Integer.toHexString(path.hashCode()), ready);
            } catch (Throwable ignored) {
            }
        }, "mentality-image-load");
        thread.setDaemon(true);
        thread.start();
    }

    private static void download(String url, boolean skin, Consumer<Identifier> ready) {
        if (url == null || url.isEmpty()) return;
        Thread thread = new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(8000);
                connection.setRequestProperty("User-Agent", "Mentality/1.0");
                if (connection.getResponseCode() != 200) {
                    return;
                }
                try (InputStream in = connection.getInputStream()) {
                    NativeImage image = NativeImage.read(in);
                    finish(image, skin, (skin ? "web_skin_" : "web_cape_") + Integer.toHexString(url.hashCode()), ready);
                }
            } catch (Throwable ignored) {
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }, "mentality-image-download");
        thread.setDaemon(true);
        thread.start();
    }

    private static void finish(NativeImage image, boolean skin, String key, Consumer<Identifier> ready) {
        if (image == null) return;
        if (skin && (image.getWidth() != 64 || image.getHeight() != 64)) {
            image.close();
            return;
        }
        mc.execute(() -> {
            try {
                Identifier id = Identifier.fromNamespaceAndPath("mentality", key);
                mc.getTextureManager().register(id, new DynamicTexture(() -> key, image));
                ready.accept(id);
            } catch (Throwable error) {
                image.close();
            }
        });
    }
}
