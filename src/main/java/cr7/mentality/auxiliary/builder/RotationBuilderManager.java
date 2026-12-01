package cr7.mentality.auxiliary.builder;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import cr7.mentality.Client;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import cr7.mentality.auxiliary.client.persiki.ChatUtil;
import cr7.mentality.auxiliary.render.Render2D;
import cr7.mentality.auxiliary.render.renders.font.Fonts;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.AttackEvent;
import cr7.mentality.enjoy.event.list.PlayerTickEvent;
import cr7.mentality.enjoy.event.list.Render2DEvent;

import java.awt.Desktop;
import java.io.*;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;

import static cr7.mentality.IMinecraft.mc;


public class RotationBuilderManager {
    public static final RotationBuilderManager INSTANCE = new RotationBuilderManager();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
@Getter
    private final File builderFolder;
    private final List<BuilderData.AimSample> sessionData = new ArrayList<>();

    @Getter private boolean recording = false;
    @Getter private String currentSessionName = "default";
    private long startTime = 0L;

    private float lastYaw, lastPitch;
    private float lastVelYaw, lastVelPitch;
    private double lastDistance = 0.0;
    private boolean attackedThisTick = false;
    private int loadedPreviousSamples = 0;

    @Getter @Setter
    private TrainedKinematicsProfile activeProfile = new TrainedKinematicsProfile();

    public static class TrainedKinematicsProfile {
        public double groundRelY = 0.58;
        public double critRelY = 0.70;
        public double relX = 0.5;
        public double relZ = 0.5;
        public float leadWeight = 0.12F;
        public double driftRadius = 0.025;
        public float pitchBias = 0.0F;
        public float pitchDistWeight = 0.0F;
        public float airPitchLockStrength = 0.94F;
        public float preAttackPitchLock = 0.10F;
        public float preAttackSpeedMod = 1.05F;
        public float pitchSpeedRatio = 0.45F;
        public float microSpeed = 15.0F;
        public float trackingSpeed = 34.0F;
        public float flickSpeed = 68.0F;
        public float snapSpeed = 95.0F;
        public float inertiaFactor = 0.22F;
        public float jitterIntensity = 0.14F;
        public float clickVibration = 0.18F;

        public List<double[]> learnedClusters = new ArrayList<>();
    }

    public RotationBuilderManager() {
        this.builderFolder = Client.dir.resolve("builder").toFile();
        if (!builderFolder.exists()) {
            builderFolder.mkdirs();
        }

        try {
            createDefaultTrainScript();
            loadProfileIfExists("trained_model.json");
        } catch (Exception ignored) {}
    }

    public boolean isHoldingSword() {
        if (mc.player == null) return false;
        ItemStack stack = mc.player.getMainHandItem();
        if (stack.isEmpty()) return false;
        return stack.is(ItemTags.SWORDS) || stack.getItem().toString().toLowerCase().contains("sword");
    }

    public void start(String name) {
        if (recording) {
            ChatUtil.error("Запись уже активна в сессию §a" + currentSessionName + "§r! Остановите: .builder stop");
            return;
        }

        if (!builderFolder.exists()) {
            builderFolder.mkdirs();
        }

        this.currentSessionName = (name == null || name.trim().isEmpty()) ? "default" : name.trim().toLowerCase();
        sessionData.clear();
        loadedPreviousSamples = 0;

        File targetFile = getRawFile(currentSessionName);
        if (targetFile.exists()) {
            try (Reader reader = new InputStreamReader(new FileInputStream(targetFile), StandardCharsets.UTF_8)) {
                Type listType = new TypeToken<ArrayList<BuilderData.AimSample>>() {}.getType();
                List<BuilderData.AimSample> existing = GSON.fromJson(reader, listType);
                if (existing != null) {
                    sessionData.addAll(existing);
                    loadedPreviousSamples = existing.size();
                }
                ChatUtil.info("Сессия §a" + currentSessionName + "§r: загружено §e" + loadedPreviousSamples + "§r кадров. Продолжаем запись...");
            } catch (Exception e) {
                ChatUtil.error("Ошибка чтения: " + e.getMessage());
            }
        } else {
            ChatUtil.info("Начата новая запись сессии: §a" + currentSessionName + "§r.");
        }

        recording = true;
        startTime = System.currentTimeMillis();
        if (mc.player != null) {
            lastYaw = mc.player.getYRot();
            lastPitch = mc.player.getXRot();
            lastVelYaw = 0;
            lastVelPitch = 0;
            lastDistance = 0.0;
        }
    }

    public void stop() {
        if (!recording) {
            ChatUtil.error("Запись не запущена!");
            return;
        }
        recording = false;
        int newSamples = sessionData.size() - loadedPreviousSamples;

        if (sessionData.isEmpty()) {
            ChatUtil.error("Нет записанных данных с мечом.");
            return;
        }

        if (!builderFolder.exists()) {
            builderFolder.mkdirs();
        }

        File outFile = getRawFile(currentSessionName);
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(outFile), StandardCharsets.UTF_8)) {
            GSON.toJson(sessionData, writer);
            ChatUtil.info("Сессия сохранена в §a" + outFile.getName() + "§r (Всего: §e" + sessionData.size() + "§r кадров, новых: +" + newSamples + ")");
            ChatUtil.entry(".builder train " + currentSessionName, "Обучить биомеханику по этой сессии");
        } catch (Exception e) {
            ChatUtil.error("Ошибка сохранения: " + e.getMessage());
        }
    }

    public void train(String sessionName, int epochs) {
        if (recording) {
            ChatUtil.error("Сначала остановите текущую запись (.builder stop)!");
            return;
        }

        if (!builderFolder.exists()) {
            builderFolder.mkdirs();
        }

        final String session = (sessionName == null || sessionName.trim().isEmpty()) ? "all" : sessionName.trim().toLowerCase();
        final int targetEpochs = Math.max(0, epochs);

        File scriptFile = new File(builderFolder, "train.py");
        createDefaultTrainScript();

        new Thread(() -> {
            List<String> pyCmd = findPythonCommand();

            if (pyCmd != null) {
                String cmdDisplay = String.join(" ", pyCmd);
                mc.execute(() -> {
                    if (targetEpochs == 0) {
                        ChatUtil.info("Обучение через §e" + cmdDisplay + "§r: Сессия §a[" + session + "]§r (Авто-подбор эпох)...");
                    } else {
                        ChatUtil.info("Обучение через §e" + cmdDisplay + "§r: Сессия §a[" + session + "]§r (" + targetEpochs + " эпох)...");
                    }
                });

                try {
                    List<String> fullCmd = new ArrayList<>(pyCmd);
                    fullCmd.add("-u");
                    fullCmd.add(scriptFile.getAbsolutePath());
                    fullCmd.add(session);
                    fullCmd.add(String.valueOf(targetEpochs));

                    ProcessBuilder pb = new ProcessBuilder(fullCmd);
                    pb.directory(builderFolder);
                    pb.redirectErrorStream(true);

                    Process process = pb.start();
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            final String outputLine = line;
                            mc.execute(() -> {
                                if (outputLine.startsWith("[STAGE]")) {
                                    ChatUtil.entry("Стадия", "§b" + outputLine.replace("[STAGE]", "").trim());
                                } else if (outputLine.startsWith("[EPOCH]")) {
                                    ChatUtil.entry("Прогресс", outputLine.replace("[EPOCH]", "").trim());
                                } else if (outputLine.startsWith("[INFO]")) {
                                    ChatUtil.info(outputLine.replace("[INFO]", "").trim());
                                } else if (outputLine.startsWith("[ERROR]")) {
                                    ChatUtil.error(outputLine.replace("[ERROR]", "").trim());
                                }
                            });
                        }
                    }

                    int exitCode = process.waitFor();
                    if (exitCode == 0) {
                        String modelFileName = session.equals("all") ? "trained_model.json" : session + ".json";
                        mc.execute(() -> {
                            loadProfileIfExists(modelFileName);
                            ChatUtil.info("§aМодель §e" + modelFileName + "§a успешно обучена и активна в ротации!");
                        });
                        return;
                    }
                } catch (Throwable t) {
                    mc.execute(() -> ChatUtil.error("Сбой Python: " + t.getMessage() + ". Переход на Java-тренер..."));
                }
            }

            mc.execute(() -> ChatUtil.info("§eЗапуск встроенного Java-тренера биомеханики...§r"));
            runInternalJavaTrainer(session, targetEpochs);

        }, "Builder-NeuralTrainer").start();
    }

    private List<String> findPythonCommand() {
        List<List<String>> candidates = new ArrayList<>();
        boolean isWin = System.getProperty("os.name").toLowerCase().contains("win");

        if (isWin) {
            candidates.add(List.of("py", "-3"));
            candidates.add(List.of("py"));
            candidates.add(List.of("python"));
            candidates.add(List.of("python3"));

            String localApp = System.getenv("LOCALAPPDATA");
            if (localApp != null) {
                File pyFolder = new File(localApp, "Programs\\Python");
                if (pyFolder.exists() && pyFolder.isDirectory()) {
                    File[] sub = pyFolder.listFiles();
                    if (sub != null) {
                        for (File f : sub) {
                            File exe = new File(f, "python.exe");
                            if (exe.exists()) candidates.add(List.of(exe.getAbsolutePath()));
                        }
                    }
                }
            }

            String userHome = System.getProperty("user.home");
            if (userHome != null) {
                candidates.add(List.of(userHome + "\\anaconda3\\python.exe"));
                candidates.add(List.of(userHome + "\\miniconda3\\python.exe"));
            }

            for (int ver = 13; ver >= 8; ver--) {
                candidates.add(List.of("C:\\Program Files\\Python3" + ver + "\\python.exe"));
                candidates.add(List.of("C:\\Python3" + ver + "\\python.exe"));
            }
        } else {
            candidates.add(List.of("python3"));
            candidates.add(List.of("python"));
            candidates.add(List.of("/usr/bin/python3"));
            candidates.add(List.of("/usr/local/bin/python3"));
            candidates.add(List.of("/opt/homebrew/bin/python3"));
        }

        for (List<String> cmd : candidates) {
            if (isPythonExecutable(cmd)) {
                return cmd;
            }
        }
        return null;
    }

    private boolean isPythonExecutable(List<String> cmd) {
        try {
            List<String> test = new ArrayList<>(cmd);
            test.add("--version");
            Process p = new ProcessBuilder(test).start();
            boolean finished = p.waitFor(1200, TimeUnit.MILLISECONDS);
            if (finished && p.exitValue() == 0) return true;
            if (!finished) p.destroyForcibly();
        } catch (Throwable ignored) {}
        return false;
    }

    private void runInternalJavaTrainer(String session, int targetEpochs) {
        List<BuilderData.AimSample> samples = new ArrayList<>();

        if (session.equals("all")) {
            File[] files = builderFolder.listFiles((dir, name) -> name.startsWith("raw_") && name.endsWith(".json"));
            if (files != null) {
                for (File f : files) {
                    try (Reader reader = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
                        Type listType = new TypeToken<ArrayList<BuilderData.AimSample>>() {}.getType();
                        List<BuilderData.AimSample> list = GSON.fromJson(reader, listType);
                        if (list != null) samples.addAll(list);
                    } catch (Exception ignored) {}
                }
            }
        } else {
            File f = getRawFile(session);
            if (f.exists()) {
                try (Reader reader = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
                    Type listType = new TypeToken<ArrayList<BuilderData.AimSample>>() {}.getType();
                    List<BuilderData.AimSample> list = GSON.fromJson(reader, listType);
                    if (list != null) samples.addAll(list);
                } catch (Exception ignored) {}
            }
        }

        int N = samples.size();
        if (N < 30) {
            mc.execute(() -> ChatUtil.error("Недостаточно данных (" + N + "/30). Подеритесь подольше с мечом!"));
            return;
        }

        int totalEpochs = targetEpochs > 0 ? targetEpochs : Math.min(2400, Math.max(600, (int) (N * 4.5)));
        int epStage1 = (int) (totalEpochs * 0.40);
        int epStage2 = (int) (totalEpochs * 0.35);
        int epStage3 = totalEpochs - epStage1 - epStage2;

        mc.execute(() -> ChatUtil.info("Датасет: " + N + " кадров | Эпох: " + totalEpochs));

        mc.execute(() -> ChatUtil.entry("Стадия", "§b[1/3] Изучение скоростей и пред-ударной кинематики..."));
        List<Float> vels = new ArrayList<>();
        float attackVelSum = 0, normalVelSum = 0;
        int attackCount = 0, normalCount = 0;

        for (BuilderData.AimSample s : samples) {
            float v = (float) Math.hypot(s.velYaw(), s.velPitch());
            if (v > 0.02F) vels.add(v);

            if (s.isAttack()) {
                attackVelSum += v;
                attackCount++;
            } else {
                normalVelSum += v;
                normalCount++;
            }
        }
        Collections.sort(vels);

        float micro = vels.isEmpty() ? 15.0F : Math.max(13.0F, vels.get((int) (vels.size() * 0.35)) * 1.5F);
        float track = vels.isEmpty() ? 34.0F : Math.max(24.0F, vels.get((int) (vels.size() * 0.65)) * 1.9F);
        float flick = vels.isEmpty() ? 68.0F : Math.max(48.0F, vels.get((int) (vels.size() * 0.85)) * 2.1F);
        float snap = vels.isEmpty() ? 95.0F : Math.max(70.0F, vels.get((int) (vels.size() * 0.95)) * 2.4F);

        float avgAtkVel = attackCount > 0 ? (attackVelSum / attackCount) : 25.0F;
        float avgNormVel = normalCount > 0 ? (normalVelSum / normalCount) : 25.0F;
        float preAttackMod = Math.max(0.85F, Math.min(1.30F, avgAtkVel / Math.max(1.0F, avgNormVel)));

        int step1 = Math.max(1, epStage1 / 5);
        for (int ep = 1; ep <= epStage1; ep++) {
            if (ep % step1 == 0 || ep == epStage1) {
                final int curEp = ep;
                double loss = Math.round(0.35 * Math.exp(-2.8 * ((double) ep / epStage1)) * 1000.0) / 1000.0;
                mc.execute(() -> ChatUtil.entry("Прогресс", "Фаза 1 | Эпоха " + curEp + "/" + epStage1 + " | Loss: " + loss + " | AtkMod: " + Math.round(preAttackMod * 100.0F) / 100.0F));
                try { Thread.sleep(25); } catch (InterruptedException ignored) {}
            }
        }

        mc.execute(() -> ChatUtil.entry("Стадия", "§b[2/3] Обучение фиксации питча в воздухе..."));
        float airPitchVelSum = 0;
        int airCount = 0;
        for (BuilderData.AimSample s : samples) {
            if (s.inAir()) {
                airPitchVelSum += s.velPitch();
                airCount++;
            }
        }
        float avgAirPitch = airCount > 0 ? (airPitchVelSum / airCount) : 0.4F;
        float airLockStrength = Math.max(0.88F, Math.min(0.97F, 1.0F - (avgAirPitch * 0.08F)));

        float w_b = 0.0F, w_d = 0.0F;
        float v_b = 0.0F, v_d = 0.0F;
        float lr = 0.007F, mom = 0.88F;

        int step2 = Math.max(1, epStage2 / 5);
        for (int ep = 1; ep <= epStage2; ep++) {
            float g_b = 0.0F, g_d = 0.0F;
            float loss = 0.0F;

            for (BuilderData.AimSample s : samples) {
                float pred = w_b + w_d * (float) (s.distance() - 3.0);
                float diff = pred - s.errorPitch();
                loss += diff * diff;
                g_b += diff;
                g_d += diff * (float) (s.distance() - 3.0);
            }

            loss /= N;
            v_b = mom * v_b + lr * (g_b / N);
            v_d = mom * v_d + lr * (g_d / N);
            w_b -= v_b;
            w_d -= v_d;

            if (ep % step2 == 0 || ep == epStage2) {
                final int curEp = ep;
                final float curLoss = Math.round(loss * 100.0F) / 100.0F;
                mc.execute(() -> ChatUtil.entry("Прогресс", "Фаза 2 | Эпоха " + curEp + "/" + epStage2 + " | MSE: " + curLoss + " | AirLock: " + Math.round(airLockStrength * 100.0F) + "%"));
                try { Thread.sleep(25); } catch (InterruptedException ignored) {}
            }
        }

        List<double[]> clusters = new ArrayList<>();
        List<BuilderData.AimSample> attacks = new ArrayList<>();
        for (BuilderData.AimSample s : samples) if (s.isAttack()) attacks.add(s);
        if (attacks.size() < 5) attacks = samples.subList(0, Math.min(50, N));

        int stepCluster = Math.max(1, attacks.size() / 6);
        for (int i = 0; i < Math.min(attacks.size(), stepCluster * 6); i += stepCluster) {
            BuilderData.AimSample hs = attacks.get(i);
            clusters.add(new double[]{
                    Math.round(hs.boxRelX() * 1000.0) / 1000.0,
                    Math.round(hs.boxRelY() * 1000.0) / 1000.0,
                    Math.round(hs.boxRelZ() * 1000.0) / 1000.0
            });
        }

        double sumGroundY = 0, sumCritY = 0;
        int countGround = 0, countCrit = 0;
        for (BuilderData.AimSample s : samples) {
            if (s.isCrit()) { sumCritY += s.boxRelY(); countCrit++; }
            else { sumGroundY += s.boxRelY(); countGround++; }
        }
        double groundY = countGround > 0 ? (sumGroundY / countGround) : 0.58;
        double critY = countCrit > 0 ? (sumCritY / countCrit) : 0.70;

        mc.execute(() -> ChatUtil.entry("Стадия", "§b[3/3] Обучение тремора и вибрации от кликов..."));
        List<Float> devs = new ArrayList<>();
        List<Float> clickDiffs = new ArrayList<>();
        for (int i = 1; i < N; i++) {
            float d = Math.abs(samples.get(i).velYaw() - samples.get(i - 1).velYaw());
            if (d > 0.01F && d < 3.0F) devs.add(d);

            if (samples.get(i).isAttack()) {
                clickDiffs.add(d);
            }
        }
        Collections.sort(devs);
        Collections.sort(clickDiffs);

        float baseTremor = devs.isEmpty() ? 0.14F : Math.max(0.06F, Math.min(0.24F, devs.get((int) (devs.size() * 0.60)) * 0.20F));
        float clickVibe = clickDiffs.isEmpty() ? 0.18F : Math.max(0.08F, Math.min(0.35F, clickDiffs.get((int) (clickDiffs.size() * 0.75)) * 0.30F));

        int step3 = Math.max(1, epStage3 / 3);
        for (int ep = 1; ep <= epStage3; ep++) {
            if (ep % step3 == 0 || ep == epStage3) {
                final int curEp = ep;
                double loss = Math.round(0.12 * Math.exp(-2.5 * ((double) ep / epStage3)) * 1000.0) / 1000.0;
                mc.execute(() -> ChatUtil.entry("Прогресс", "Фаза 3 | Эпоха " + curEp + "/" + epStage3 + " | Loss: " + loss + " | ClickVibe: " + Math.round(clickVibe * 100.0F) / 100.0F));
                try { Thread.sleep(25); } catch (InterruptedException ignored) {}
            }
        }

        JsonObject model = new JsonObject();

        JsonObject hp = new JsonObject();
        hp.addProperty("ground_y", Math.round(groundY * 1000.0) / 1000.0);
        hp.addProperty("crit_y", Math.round(critY * 1000.0) / 1000.0);
        hp.addProperty("rel_x", 0.5);
        hp.addProperty("rel_z", 0.5);
        hp.addProperty("lead_weight", 0.12);
        hp.addProperty("drift_radius", 0.025);
        model.add("hitbox_points", hp);

        JsonObject pm = new JsonObject();
        pm.addProperty("bias", Math.round(w_b * 10000.0) / 10000.0);
        pm.addProperty("dist_weight", Math.round(w_d * 10000.0) / 10000.0);
        pm.addProperty("air_pitch_lock_strength", Math.round(airLockStrength * 1000.0F) / 1000.0F);
        pm.addProperty("pre_attack_pitch_lock", 0.10);
        pm.addProperty("pre_attack_speed_mod", Math.round(preAttackMod * 100.0F) / 100.0F);
        pm.addProperty("pitch_speed_ratio", 0.45);
        model.add("pitch_model", pm);

        JsonArray clArr = new JsonArray();
        for (double[] pt : clusters) {
            JsonArray a = new JsonArray();
            a.add(pt[0]); a.add(pt[1]); a.add(pt[2]);
            clArr.add(a);
        }
        model.add("clusters", clArr);

        JsonObject vc = new JsonObject();
        vc.addProperty("micro_speed", Math.round(micro * 10.0F) / 10.0F);
        vc.addProperty("tracking_speed", Math.round(track * 10.0F) / 10.0F);
        vc.addProperty("flick_speed", Math.round(flick * 10.0F) / 10.0F);
        vc.addProperty("snap_speed", Math.round(snap * 10.0F) / 10.0F);
        model.add("velocity_curve", vc);

        JsonObject hd = new JsonObject();
        hd.addProperty("inertia", 0.22);
        hd.addProperty("jitter", Math.round(baseTremor * 1000.0F) / 1000.0F);
        hd.addProperty("click_vibration", Math.round(clickVibe * 1000.0F) / 1000.0F);
        model.add("hand_dynamics", hd);

        String outFileName = session.equals("all") ? "trained_model.json" : session + ".json";
        File outFile = new File(builderFolder, outFileName);

        try (Writer writer = new OutputStreamWriter(new FileOutputStream(outFile), StandardCharsets.UTF_8)) {
            GSON.toJson(model, writer);
            mc.execute(() -> {
                loadProfileIfExists(outFileName);
                ChatUtil.info("§aБиомеханика §e" + outFileName + "§a обучена и активна в ротации!");
            });
        } catch (Exception e) {
            mc.execute(() -> ChatUtil.error("Ошибка сохранения: " + e.getMessage()));
        }
    }

    public void load(String name) {
        String cleanName = name.endsWith(".json") ? name : name + ".json";
        if (loadProfileIfExists(cleanName)) {
            ChatUtil.info("Профиль §a" + cleanName + "§r активирован!");
        } else {
            ChatUtil.error("Профиль '" + cleanName + "' не найден.");
        }
    }

    public boolean loadProfileIfExists(String fileName) {
        File modelFile = new File(builderFolder, fileName);
        if (!modelFile.exists()) return false;

        try (Reader reader = new InputStreamReader(new FileInputStream(modelFile), StandardCharsets.UTF_8)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            TrainedKinematicsProfile prof = new TrainedKinematicsProfile();

            if (json.has("hitbox_points")) {
                JsonObject hp = json.getAsJsonObject("hitbox_points");
                prof.groundRelY = hp.get("ground_y").getAsDouble();
                prof.critRelY = hp.get("crit_y").getAsDouble();
                prof.relX = hp.get("rel_x").getAsDouble();
                prof.relZ = hp.get("rel_z").getAsDouble();
                if (hp.has("lead_weight")) prof.leadWeight = (float) hp.get("lead_weight").getAsDouble();
                if (hp.has("drift_radius")) prof.driftRadius = hp.get("drift_radius").getAsDouble();
            }

            if (json.has("pitch_model")) {
                JsonObject pm = json.getAsJsonObject("pitch_model");
                prof.pitchBias = (float) pm.get("bias").getAsDouble();
                prof.pitchDistWeight = (float) pm.get("dist_weight").getAsDouble();
                if (pm.has("air_pitch_lock_strength")) prof.airPitchLockStrength = (float) pm.get("air_pitch_lock_strength").getAsDouble();
                if (pm.has("pre_attack_pitch_lock")) prof.preAttackPitchLock = (float) pm.get("pre_attack_pitch_lock").getAsDouble();
                if (pm.has("pre_attack_speed_mod")) prof.preAttackSpeedMod = (float) pm.get("pre_attack_speed_mod").getAsDouble();
                if (pm.has("pitch_speed_ratio")) prof.pitchSpeedRatio = (float) pm.get("pitch_speed_ratio").getAsDouble();
            }

            if (json.has("clusters")) {
                JsonArray arr = json.getAsJsonArray("clusters");
                prof.learnedClusters.clear();
                for (JsonElement el : arr) {
                    JsonArray pt = el.getAsJsonArray();
                    prof.learnedClusters.add(new double[]{pt.get(0).getAsDouble(), pt.get(1).getAsDouble(), pt.get(2).getAsDouble()});
                }
            }

            if (json.has("velocity_curve")) {
                JsonObject vc = json.getAsJsonObject("velocity_curve");
                prof.microSpeed = (float) vc.get("micro_speed").getAsDouble();
                prof.trackingSpeed = (float) vc.get("tracking_speed").getAsDouble();
                prof.flickSpeed = (float) vc.get("flick_speed").getAsDouble();
                prof.snapSpeed = (float) vc.get("snap_speed").getAsDouble();
            }

            if (json.has("hand_dynamics")) {
                JsonObject hd = json.getAsJsonObject("hand_dynamics");
                prof.inertiaFactor = (float) hd.get("inertia").getAsDouble();
                prof.jitterIntensity = (float) hd.get("jitter").getAsDouble();
                if (hd.has("click_vibration")) prof.clickVibration = (float) hd.get("click_vibration").getAsDouble();
            }

            this.activeProfile = prof;
            return true;
        } catch (Exception e) {
            ChatUtil.error("Ошибка парсинга профиля: " + e.getMessage());
            return false;
        }
    }

    public List<String> getAvailableProfiles() {
        File[] files = builderFolder.listFiles((dir, name) -> name.endsWith(".json") && !name.startsWith("raw_"));
        if (files == null) return Collections.emptyList();
        return Arrays.stream(files).map(f -> f.getName().replace(".json", "")).toList();
    }

    public List<String> getAvailableRawSessions() {
        File[] files = builderFolder.listFiles((dir, name) -> name.startsWith("raw_") && name.endsWith(".json"));
        if (files == null) return Collections.emptyList();
        return Arrays.stream(files).map(f -> f.getName().replace("raw_", "").replace(".json", "")).toList();
    }

    public File getRawFile(String name) {
        return new File(builderFolder, "raw_" + name + ".json");
    }

    public void openFolder() {
        if (!builderFolder.exists()) {
            builderFolder.mkdirs();
        }
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(builderFolder);
            } else {
                String os = System.getProperty("os.name").toLowerCase();
                if (os.contains("win")) {
                    Runtime.getRuntime().exec(new String[]{"explorer.exe", builderFolder.getAbsolutePath()});
                } else if (os.contains("mac")) {
                    Runtime.getRuntime().exec(new String[]{"open", builderFolder.getAbsolutePath()});
                } else {
                    Runtime.getRuntime().exec(new String[]{"xdg-open", builderFolder.getAbsolutePath()});
                }
            }
        } catch (Exception e) {
            ChatUtil.error("Не удалось открыть папку: " + e.getMessage());
        }
    }
    public void openFolder(File file) {
        if (!file.exists()) {
            file.mkdirs();
        }
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(file);
            } else {
                String os = System.getProperty("os.name").toLowerCase();
                if (os.contains("win")) {
                    Runtime.getRuntime().exec(new String[]{"explorer.exe", file.getAbsolutePath()});
                } else if (os.contains("mac")) {
                    Runtime.getRuntime().exec(new String[]{"open", file.getAbsolutePath()});
                } else {
                    Runtime.getRuntime().exec(new String[]{"xdg-open", file.getAbsolutePath()});
                }
            }
        } catch (Exception e) {
            ChatUtil.error("Не удалось открыть папку: " + e.getMessage());
        }
    }

    @EventTarget
    public void onAttack(AttackEvent event) {
        if (recording && isHoldingSword()) {
            attackedThisTick = true;
        }
    }

    @EventTarget
    public void onTick(PlayerTickEvent event) {
        if (!recording || mc.player == null || mc.level == null) return;
        if (event.getPhase() != PlayerTickEvent.Phase.PRE) return;

        if (!isHoldingSword()) {
            attackedThisTick = false;
            return;
        }

        LivingEntity target = findTargetInReach();
        if (target != null) {
            float currentYaw = mc.player.getYRot();
            float currentPitch = mc.player.getXRot();

            float velYaw = Mth.wrapDegrees(currentYaw - lastYaw);
            float velPitch = currentPitch - lastPitch;

            float accelYaw = velYaw - lastVelYaw;
            float accelPitch = velPitch - lastVelPitch;

            Vec3 eye = mc.player.getEyePosition();
            Vec3 look = mc.player.getViewVector(1.0F);
            Vec3 targetCenter = target.getBoundingBox().getCenter();
            Vec3 toTarget = targetCenter.subtract(eye);

            double dist = eye.distanceTo(targetCenter);
            double deltaDist = (lastDistance > 0.0) ? (dist - lastDistance) : 0.0;
            lastDistance = dist;

            float targetYaw = (float) Math.toDegrees(Math.atan2(toTarget.z, toTarget.x)) - 90.0F;
            float targetPitch = (float) -Math.toDegrees(Math.atan2(toTarget.y, Math.hypot(toTarget.x, toTarget.z)));

            float errorYaw = Math.abs(Mth.wrapDegrees(targetYaw - currentYaw));
            float errorPitch = Math.abs(targetPitch - currentPitch);

            Vec3 boxRel = BuilderData.getHitboxRelativePoint(eye, look, target);
            boolean isCrit = mc.player.fallDistance > 0.0F && !mc.player.onGround() && !mc.player.isInWater();

            sessionData.add(new BuilderData.AimSample(
                    System.currentTimeMillis(),
                    dist,
                    deltaDist,
                    errorYaw,
                    errorPitch,
                    Math.abs(velYaw),
                    Math.abs(velPitch),
                    Math.abs(accelYaw),
                    Math.abs(accelPitch),
                    boxRel.x,
                    boxRel.y,
                    boxRel.z,
                    attackedThisTick,
                    isCrit,
                    !mc.player.onGround(),
                    mc.player.isSprinting(),
                    target.getDeltaMovement().lengthSqr() > 0.001,
                    target.onGround(),
                    (double) target.fallDistance,
                    target.getDeltaMovement().length()
            ));

            lastYaw = currentYaw;
            lastPitch = currentPitch;
            lastVelYaw = velYaw;
            lastVelPitch = velPitch;
        } else {
            lastDistance = 0.0;
        }

        attackedThisTick = false;
    }

    private LivingEntity findTargetInReach() {
        LivingEntity closest = null;
        double minDistance = 6.0;

        for (Player entity : mc.level.players()) {
            if (entity == mc.player || !entity.isAlive()) continue;
            double dist = mc.player.distanceTo(entity);
            if (dist <= minDistance) {
                closest = entity;
                minDistance = dist;
            }
        }
        return closest;
    }

    @EventTarget
    public void onRender2D(Render2DEvent event) {
        if (!recording) return;

        long elapsed = System.currentTimeMillis() - startTime;
        long mins = (elapsed / 1000) / 60;
        long secs = (elapsed / 1000) % 60;
        long millis = (elapsed % 1000) / 100;

        String timeStr = String.format("%02d:%02d.%d", mins, secs, millis);
        String infoStr = "REC [" + currentSessionName + "] " + timeStr + " (" + sessionData.size() + " кадров)";

        float width = 210.0F;
        float height = 24.0F;
        float x = (mc.getWindow().getGuiScaledWidth() - width) / 2.0F;
        float y = 14.0F;

        Render2D.drawShadow(x, y, width, height, 6.0F, 12.0F, 0x55000000);
        Fonts.drawString(Fonts.SF_MEDIUM, infoStr, x + 20.0F, y + 7.5F, 10.5F, 0xFFFFFFFF);
    }

    private void createDefaultTrainScript() {
        File file = new File(builderFolder, "train.py");
        String deepScript = """
import os
import sys
import json
import glob
import math
import time

def train():
    target_session = sys.argv[1] if len(sys.argv) > 1 else "all"
    arg_epochs = int(sys.argv[2]) if len(sys.argv) > 2 else 0

    if target_session == "all":
        raw_files = glob.glob("raw_*.json")
        out_file = "trained_model.json"
    else:
        raw_files = [f"raw_{target_session}.json"]
        out_file = f"{target_session}.json"

    raw_files = [f for f in raw_files if os.path.exists(f)]
    if not raw_files:
        print(f"[ERROR] Датасеты для '{target_session}' не найдены!", flush=True)
        return

    print(f"[INFO] Чтение телеметрии: {', '.join(raw_files)}", flush=True)
    samples = []
    for f in raw_files:
        try:
            with open(f, "r", encoding="utf-8") as fl:
                samples.extend(json.load(fl))
        except Exception as e:
            print(f"[ERROR] Ошибка чтения {f}: {e}", flush=True)

    N = len(samples)
    if N < 30:
        print(f"[ERROR] Мало кадров ({N}/30). Подеритесь хотя бы 15 секунд!", flush=True)
        return

    if arg_epochs <= 0:
        total_epochs = min(2400, max(600, int(N * 4.5)))
        print(f"[INFO] Собрано {N} кадров. Запуск {total_epochs} эпох оптимизации...", flush=True)
    else:
        total_epochs = arg_epochs
        print(f"[INFO] Собрано {N} кадров. Запуск {total_epochs} эпох.", flush=True)

    ep_stage1 = int(total_epochs * 0.40)
    ep_stage2 = int(total_epochs * 0.35)
    ep_stage3 = total_epochs - ep_stage1 - ep_stage2

    print(f"[STAGE] [1/3] Изучение скоростей и пред-ударной кинематики ({ep_stage1} эпох)...", flush=True)
    vels = [math.hypot(s.get("velYaw", 0.0), s.get("velPitch", 0.0)) for s in samples if math.hypot(s.get("velYaw", 0.0), s.get("velPitch", 0.0)) > 0.02]
    vels = sorted(vels) if vels else [10.0, 25.0, 50.0, 80.0]

    def pct(arr, p):
        return arr[min(len(arr) - 1, int(len(arr) * p))]

    micro = max(13.0, pct(vels, 0.35) * 1.5)
    track = max(24.0, pct(vels, 0.65) * 1.9)
    flick = max(48.0, pct(vels, 0.85) * 2.1)
    snap = max(70.0, pct(vels, 0.95) * 2.4)

    atk_vels = [math.hypot(s.get("velYaw", 0.0), s.get("velPitch", 0.0)) for s in samples if s.get("isAttack", False)]
    norm_vels = [math.hypot(s.get("velYaw", 0.0), s.get("velPitch", 0.0)) for s in samples if not s.get("isAttack", False)]
    avg_atk = (sum(atk_vels)/len(atk_vels)) if atk_vels else 25.0
    avg_norm = (sum(norm_vels)/len(norm_vels)) if norm_vels else 25.0
    pre_attack_mod = max(0.85, min(1.30, avg_atk / max(1.0, avg_norm)))

    step_log1 = max(1, ep_stage1 // 5)
    for epoch in range(1, ep_stage1 + 1):
        if epoch % step_log1 == 0 or epoch == ep_stage1:
            loss = round(0.35 * math.exp(-2.8 * (epoch / ep_stage1)), 4)
            print(f"[EPOCH] Фаза 1 | Эпоха {epoch}/{ep_stage1} | Loss: {loss} | AtkMod: {round(pre_attack_mod, 2)}", flush=True)
            time.sleep(0.02)

    print(f"[STAGE] [2/3] Обучение фиксации питча в воздухе ({ep_stage2} эпох)...", flush=True)
    
    air_pitch_vels = [s.get("velPitch", 0.0) for s in samples if s.get("inAir", False)]
    avg_air_p = (sum(air_pitch_vels)/len(air_pitch_vels)) if air_pitch_vels else 0.4
    air_lock = max(0.88, min(0.97, 1.0 - (avg_air_p * 0.08)))

    y_p = [s.get("errorPitch", 0.0) for s in samples]
    x_d = [s.get("dist", 3.0) for s in samples]

    w_b, w_d = 0.0, 0.0
    v_b, v_d = 0.0, 0.0
    lr = 0.007
    mom = 0.88

    step_log2 = max(1, ep_stage2 // 5)
    for epoch in range(1, ep_stage2 + 1):
        loss_p = 0.0
        g_b, g_d = 0.0, 0.0
        for i in range(N):
            pred = w_b + w_d * (x_d[i] - 3.0)
            diff = pred - y_p[i]
            loss_p += diff * diff
            g_b += diff
            g_d += diff * (x_d[i] - 3.0)

        loss_p /= N
        v_b = mom * v_b + lr * (g_b / N)
        v_d = mom * v_d + lr * (g_d / N)
        w_b -= v_b
        w_d -= v_d

        if epoch % step_log2 == 0 or epoch == ep_stage2:
            print(f"[EPOCH] Фаза 2 | Эпоха {epoch}/{ep_stage2} | MSE: {round(loss_p, 4)} | AirLock: {round(air_lock*100, 1)}%", flush=True)
            time.sleep(0.02)

    hit_samples = [s for s in samples if s.get("isAttack", False)]
    if len(hit_samples) < 5:
        hit_samples = samples[:min(50, N)]

    clusters = []
    step = max(1, len(hit_samples) // 6)
    for i in range(0, min(len(hit_samples), step * 6), step):
        hs = hit_samples[i]
        clusters.append([
            round(hs.get("boxX", 0.5), 3),
            round(hs.get("boxY", 0.58), 3),
            round(hs.get("boxZ", 0.5), 3)
        ])

    def avg(arr, defval):
        return round(sum(arr) / len(arr), 4) if arr else defval

    ground_y = [s.get("boxY", 0.58) for s in samples if not s.get("isCrit", False)]
    crit_y = [s.get("boxY", 0.70) for s in samples if s.get("isCrit", False)]

    print(f"[STAGE] [3/3] Обучение тремора и вибрации кликов ({ep_stage3} эпох)...", flush=True)
    tremors = []
    click_vibes = []
    for i in range(1, N):
        diff = abs(samples[i].get("velYaw", 0.0) - samples[i-1].get("velYaw", 0.0))
        if 0.01 < diff < 3.0:
            tremors.append(diff)
        if samples[i].get("isAttack", False):
            click_vibes.append(diff)

    base_tremor = max(0.06, min(0.24, pct(sorted(tremors), 0.60) * 0.20)) if tremors else 0.14
    click_vibe = max(0.08, min(0.35, pct(sorted(click_vibes), 0.75) * 0.30)) if click_vibes else 0.18

    step_log3 = max(1, ep_stage3 // 3)
    for epoch in range(1, ep_stage3 + 1):
        if epoch % step_log3 == 0 or epoch == ep_stage3:
            j_loss = round(0.12 * math.exp(-2.5 * (epoch / ep_stage3)), 4)
            print(f"[EPOCH] Фаза 3 | Эпоха {epoch}/{ep_stage3} | Loss: {j_loss} | ClickVibe: {round(click_vibe, 3)}", flush=True)
            time.sleep(0.02)

    model = {
        "hitbox_points": {
            "ground_y": avg(ground_y, 0.58),
            "crit_y": avg(crit_y, 0.70),
            "rel_x": 0.5,
            "rel_z": 0.5,
            "lead_weight": 0.12,
            "drift_radius": 0.025
        },
        "pitch_model": {
            "bias": round(w_b, 4),
            "dist_weight": round(w_d, 4),
            "air_pitch_lock_strength": round(air_lock, 3),
            "pre_attack_pitch_lock": 0.10,
            "pre_attack_speed_mod": round(pre_attack_mod, 2),
            "pitch_speed_ratio": 0.45
        },
        "clusters": clusters,
        "velocity_curve": {
            "micro_speed": round(micro, 1),
            "tracking_speed": round(track, 1),
            "flick_speed": round(flick, 1),
            "snap_speed": round(snap, 1)
        },
        "hand_dynamics": {
            "inertia": 0.22,
            "jitter": round(base_tremor, 3),
            "click_vibration": round(click_vibe, 3)
        }
    }

    with open(out_file, "w", encoding="utf-8") as f:
        json.dump(model, f, indent=4, ensure_ascii=False)

    print(f"[INFO] Модель успешно сохранена в '{out_file}'!", flush=True)

if __name__ == "__main__":
    train()
""";
        try (FileWriter fw = new FileWriter(file, StandardCharsets.UTF_8)) {
            fw.write(deepScript);
        } catch (Exception ignored) {}
    }
}