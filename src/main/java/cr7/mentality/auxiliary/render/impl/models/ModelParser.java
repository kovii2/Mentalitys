package cr7.mentality.auxiliary.render.impl.models;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class ModelParser {
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);

    public static class Model {
        public int textureWidth = 64;
        public int textureHeight = 64;
        public Vector3f cameraPivot = null;
        public final Map<String, Bone> bones = new HashMap<>();
        public final List<Bone> rootBones = new ArrayList<>();
        public final Set<String> hiddenBones = new HashSet<>();

        public void hideBone(String name) {
            hiddenBones.add(name);
        }

        public Matrix4f boneWorld(String boneName, Animation anim, float animTime, Matrix4f dest) {
            dest.identity();
            Bone bone = bones.get(boneName);
            if (bone == null) return dest;

            List<Bone> chain = new ArrayList<>();
            for (Bone b = bone; b != null; b = b.parent) chain.add(0, b);

            Matrix4f local = new Matrix4f();
            for (Bone b : chain) {
                localMatrix(local, b, anim, animTime);
                dest.mul(local);
            }
            return dest;
        }

        private void localMatrix(Matrix4f dest, Bone bone, Animation anim, float animTime) {
            float px = bone.pivot.x;
            float py = bone.pivot.y;
            float pz = bone.pivot.z;
            if (bone.parent != null) {
                px -= bone.parent.pivot.x;
                py -= bone.parent.pivot.y;
                pz -= bone.parent.pivot.z;
            }
            dest.identity().translate(px / 16.0F, py / 16.0F, pz / 16.0F);

            if (anim != null) {
                Vector3f aPos = anim.samplePosition(bone.name, animTime);
                if (aPos != null) {
                    dest.translate(-aPos.x / 16.0F, aPos.y / 16.0F, aPos.z / 16.0F);
                }
            }

            float rx = bone.rotation.x;
            float ry = bone.rotation.y;
            float rz = bone.rotation.z;
            if (anim != null) {
                Vector3f aRot = anim.sampleRotation(bone.name, animTime);
                if (aRot != null) {
                    rx -= aRot.x;
                    ry -= aRot.y;
                    rz += aRot.z;
                }
            }
            dest.rotate(new Quaternionf()
                    .rotationZ(rz * DEG_TO_RAD)
                    .rotateY(ry * DEG_TO_RAD)
                    .rotateX(rx * DEG_TO_RAD));

            if (anim != null) {
                Vector3f aScale = anim.sampleScale(bone.name, animTime);
                if (aScale != null) {
                    dest.scale(aScale.x, aScale.y, aScale.z);
                }
            }
        }

        public void render(PoseStack poseStack, Animation anim, float animTime, VertexConsumer consumer, int light) {
            this.render(poseStack, anim, animTime, consumer, light, false);
        }

        public void render(PoseStack poseStack, Animation anim, float animTime, VertexConsumer consumer, int light, boolean flipWinding) {
            for (Bone root : rootBones) {
                renderBone(poseStack, root, anim, animTime, consumer, light, flipWinding);
            }
        }

        private void renderBone(PoseStack poseStack, Bone bone, Animation anim, float animTime, VertexConsumer consumer, int light, boolean flipWinding) {
            poseStack.pushPose();

            float px = bone.pivot.x;
            float py = bone.pivot.y;
            float pz = bone.pivot.z;

            if (bone.parent != null) {
                px -= bone.parent.pivot.x;
                py -= bone.parent.pivot.y;
                pz -= bone.parent.pivot.z;
            }

            poseStack.translate(px / 16.0F, py / 16.0F, pz / 16.0F);

            if (anim != null) {
                Vector3f aPos = anim.samplePosition(bone.name, animTime);
                if (aPos != null) {
                    poseStack.translate(-aPos.x / 16.0F, aPos.y / 16.0F, aPos.z / 16.0F);
                }
            }

            float rx = bone.rotation.x;
            float ry = bone.rotation.y;
            float rz = bone.rotation.z;

            if (anim != null) {
                Vector3f aRot = anim.sampleRotation(bone.name, animTime);
                if (aRot != null) {
                    rx -= aRot.x;
                    ry -= aRot.y;
                    rz += aRot.z;
                }
            }

            if (rz != 0.0F) poseStack.mulPose(Axis.ZP.rotationDegrees(rz));
            if (ry != 0.0F) poseStack.mulPose(Axis.YP.rotationDegrees(ry));
            if (rx != 0.0F) poseStack.mulPose(Axis.XP.rotationDegrees(rx));

            if (anim != null) {
                Vector3f aScale = anim.sampleScale(bone.name, animTime);
                if (aScale != null) {
                    poseStack.scale(aScale.x, aScale.y, aScale.z);
                }
            }

            if (!hiddenBones.contains(bone.name)) {
                for (Cube cube : bone.cubes) {
                    renderCube(poseStack, cube, bone, consumer, light, flipWinding);
                }
            }

            for (Bone child : bone.children) {
                renderBone(poseStack, child, anim, animTime, consumer, light, flipWinding);
            }

            poseStack.popPose();
        }

        private void renderCube(PoseStack poseStack, Cube cube, Bone bone, VertexConsumer consumer, int light, boolean flipWinding) {
            poseStack.pushPose();

            if (cube.pivot != null && cube.rotation != null && (cube.rotation.x != 0 || cube.rotation.y != 0 || cube.rotation.z != 0)) {
                float cpx = (cube.pivot.x - bone.pivot.x) / 16.0F;
                float cpy = (cube.pivot.y - bone.pivot.y) / 16.0F;
                float cpz = (cube.pivot.z - bone.pivot.z) / 16.0F;
                poseStack.translate(cpx, cpy, cpz);
                if (cube.rotation.z != 0.0F) poseStack.mulPose(Axis.ZP.rotationDegrees(cube.rotation.z));
                if (cube.rotation.y != 0.0F) poseStack.mulPose(Axis.YP.rotationDegrees(cube.rotation.y));
                if (cube.rotation.x != 0.0F) poseStack.mulPose(Axis.XP.rotationDegrees(cube.rotation.x));
                poseStack.translate(-cpx, -cpy, -cpz);
            }

            float minX = (cube.origin.x - bone.pivot.x) / 16.0F - cube.inflate / 16.0F;
            float minY = (cube.origin.y - bone.pivot.y) / 16.0F - cube.inflate / 16.0F;
            float minZ = (cube.origin.z - bone.pivot.z) / 16.0F - cube.inflate / 16.0F;
            float maxX = minX + (cube.size.x + 2 * cube.inflate) / 16.0F;
            float maxY = minY + (cube.size.y + 2 * cube.inflate) / 16.0F;
            float maxZ = minZ + (cube.size.z + 2 * cube.inflate) / 16.0F;

            PoseStack.Pose pose = poseStack.last();

            if (cube.faces[0] != null) renderQuad(consumer, pose, maxX, maxY, minZ, minX, maxY, minZ, minX, minY, minZ, maxX, minY, minZ, cube.faces[0], 0, 0, -1, light, flipWinding);
            if (cube.faces[1] != null) renderQuad(consumer, pose, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, minY, maxZ, minX, minY, maxZ, cube.faces[1], 0, 0, 1, light, flipWinding);
            if (cube.faces[2] != null) renderQuad(consumer, pose, maxX, maxY, maxZ, maxX, maxY, minZ, maxX, minY, minZ, maxX, minY, maxZ, cube.faces[2], 1, 0, 0, light, flipWinding);
            if (cube.faces[3] != null) renderQuad(consumer, pose, minX, maxY, minZ, minX, maxY, maxZ, minX, minY, maxZ, minX, minY, minZ, cube.faces[3], -1, 0, 0, light, flipWinding);
            if (cube.faces[4] != null) renderQuad(consumer, pose, maxX, maxY, maxZ, minX, maxY, maxZ, minX, maxY, minZ, maxX, maxY, minZ, cube.faces[4], 0, 1, 0, light, flipWinding);
            if (cube.faces[5] != null) renderQuad(consumer, pose, maxX, minY, minZ, minX, minY, minZ, minX, minY, maxZ, maxX, minY, maxZ, cube.faces[5], 0, -1, 0, light, flipWinding);

            poseStack.popPose();
        }

        private void renderQuad(VertexConsumer consumer, PoseStack.Pose pose,
                                float x1, float y1, float z1, float x2, float y2, float z2,
                                float x3, float y3, float z3, float x4, float y4, float z4,
                                FaceUV uv, float nx, float ny, float nz, int light, boolean flipWinding) {
            if (flipWinding) {
                addVertex(consumer, pose, x1, y1, z1, uv.u2, uv.v1, -nx, ny, nz, light);
                addVertex(consumer, pose, x2, y2, z2, uv.u1, uv.v1, -nx, ny, nz, light);
                addVertex(consumer, pose, x3, y3, z3, uv.u1, uv.v2, -nx, ny, nz, light);
                addVertex(consumer, pose, x4, y4, z4, uv.u2, uv.v2, -nx, ny, nz, light);
                return;
            }
            addVertex(consumer, pose, x4, y4, z4, uv.u2, uv.v2, -nx, ny, nz, light);
            addVertex(consumer, pose, x3, y3, z3, uv.u1, uv.v2, -nx, ny, nz, light);
            addVertex(consumer, pose, x2, y2, z2, uv.u1, uv.v1, -nx, ny, nz, light);
            addVertex(consumer, pose, x1, y1, z1, uv.u2, uv.v1, -nx, ny, nz, light);
        }

        private void addVertex(VertexConsumer consumer, PoseStack.Pose pose,
                               float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, int light) {
            consumer.addVertex(pose, x, y, z)
                    .setColor(255, 255, 255, 255)
                    .setUv(u, v)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, nx, ny, nz);
        }
    }

    public static class Bone {
        public String name;
        public String parentName;
        public Vector3f pivot = new Vector3f();
        public Vector3f rotation = new Vector3f();
        public Bone parent;
        public final List<Bone> children = new ArrayList<>();
        public final List<Cube> cubes = new ArrayList<>();
    }

    public static class Cube {
        public Vector3f origin = new Vector3f();
        public Vector3f size = new Vector3f();
        public Vector3f pivot = null;
        public Vector3f rotation = null;
        public float inflate = 0.0F;
        public FaceUV[] faces = new FaceUV[6];
    }

    public static class FaceUV {
        public float u1, v1, u2, v2;
        public FaceUV(float u1, float v1, float u2, float v2) {
            this.u1 = u1; this.v1 = v1; this.u2 = u2; this.v2 = v2;
        }
    }

    public static class Animation {
        public String name;
        public float length = 1.0F;
        public boolean loop = false;
        public final Map<String, BoneTimeline> timelines = new HashMap<>();

        public Vector3f sampleRotation(String bone, float time) {
            BoneTimeline bt = timelines.get(bone);
            return bt != null ? bt.rotations.sample(time, null) : null;
        }

        public Vector3f samplePosition(String bone, float time) {
            BoneTimeline bt = timelines.get(bone);
            return bt != null ? bt.positions.sample(time, null) : null;
        }

        public Vector3f sampleScale(String bone, float time) {
            BoneTimeline bt = timelines.get(bone);
            return bt != null ? bt.scales.sample(time, null) : null;
        }
    }

    public static class BoneTimeline {
        public final KeyframeTrack rotations = new KeyframeTrack();
        public final KeyframeTrack positions = new KeyframeTrack();
        public final KeyframeTrack scales = new KeyframeTrack();
    }

    public static class KeyframeTrack {
        public static class Keyframe {
            public float time;
            public Vector3f value;
            public Keyframe(float time, Vector3f value) {
                this.time = time;
                this.value = value;
            }
        }

        private final List<Keyframe> keyframes = new ArrayList<>();

        public void add(float time, Vector3f val) {
            keyframes.add(new Keyframe(time, val));
        }

        public void sort() {
            keyframes.sort(Comparator.comparingDouble(k -> k.time));
        }

        public Vector3f sample(float time, Vector3f def) {
            if (keyframes.isEmpty()) return def;
            if (keyframes.size() == 1) return keyframes.get(0).value;
            if (time <= keyframes.get(0).time) return keyframes.get(0).value;
            if (time >= keyframes.get(keyframes.size() - 1).time) return keyframes.get(keyframes.size() - 1).value;

            for (int i = 0; i < keyframes.size() - 1; i++) {
                Keyframe k1 = keyframes.get(i);
                Keyframe k2 = keyframes.get(i + 1);
                if (time >= k1.time && time <= k2.time) {
                    float dt = k2.time - k1.time;
                    float progress = dt > 0.00001F ? (time - k1.time) / dt : 0.0F;
                    return new Vector3f(
                            k1.value.x + (k2.value.x - k1.value.x) * progress,
                            k1.value.y + (k2.value.y - k1.value.y) * progress,
                            k1.value.z + (k2.value.z - k1.value.z) * progress
                    );
                }
            }
            return def;
        }
    }

    public static Model parseGeo(InputStream is) {
        try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            Model model = new Model();

            JsonObject geomObj = null;
            if (root.has("minecraft:geometry")) {
                JsonElement ge = root.get("minecraft:geometry");
                geomObj = ge.isJsonArray() ? ge.getAsJsonArray().get(0).getAsJsonObject() : ge.getAsJsonObject();
            } else {
                for (String k : root.keySet()) {
                    if (k.startsWith("geometry.")) {
                        geomObj = root.getAsJsonObject(k);
                        break;
                    }
                }
            }
            if (geomObj == null) return null;

            if (geomObj.has("description")) {
                JsonObject desc = geomObj.getAsJsonObject("description");
                if (desc.has("texture_width")) model.textureWidth = desc.get("texture_width").getAsInt();
                if (desc.has("texture_height")) model.textureHeight = desc.get("texture_height").getAsInt();
            }

            float tw = model.textureWidth;
            float th = model.textureHeight;

            if (geomObj.has("bones")) {
                for (JsonElement be : geomObj.getAsJsonArray("bones")) {
                    JsonObject bo = be.getAsJsonObject();
                    Bone bone = new Bone();
                    bone.name = bo.get("name").getAsString();
                    if (bo.has("parent")) bone.parentName = bo.get("parent").getAsString();
                    bone.pivot = parseVec3(bo.get("pivot"), 0, 0, 0);
                    bone.pivot.x = -bone.pivot.x;
                    bone.rotation = parseVec3(bo.get("rotation"), 0, 0, 0);
                    bone.rotation.x = -bone.rotation.x;
                    bone.rotation.y = -bone.rotation.y;

                    if (bo.has("cubes")) {
                        for (JsonElement ce : bo.getAsJsonArray("cubes")) {
                            JsonObject co = ce.getAsJsonObject();
                            Cube cube = new Cube();
                            cube.size = parseVec3(co.get("size"), 1, 1, 1);
                            cube.origin = parseVec3(co.get("origin"), 0, 0, 0);
                            cube.origin.x = -(cube.origin.x + cube.size.x);
                            if (co.has("pivot")) {
                                cube.pivot = parseVec3(co.get("pivot"), 0, 0, 0);
                                cube.pivot.x = -cube.pivot.x;
                            }
                            if (co.has("rotation")) {
                                cube.rotation = parseVec3(co.get("rotation"), 0, 0, 0);
                                cube.rotation.x = -cube.rotation.x;
                                cube.rotation.y = -cube.rotation.y;
                            }
                            if (co.has("inflate")) cube.inflate = co.get("inflate").getAsFloat();

                            if (co.has("uv")) {
                                JsonElement uve = co.get("uv");
                                if (uve.isJsonObject()) {
                                    JsonObject uvo = uve.getAsJsonObject();
                                    cube.faces[0] = parseFaceUV(uvo.getAsJsonObject("north"), tw, th);
                                    cube.faces[1] = parseFaceUV(uvo.getAsJsonObject("south"), tw, th);
                                    cube.faces[2] = parseFaceUV(uvo.getAsJsonObject("east"), tw, th);
                                    cube.faces[3] = parseFaceUV(uvo.getAsJsonObject("west"), tw, th);
                                    cube.faces[4] = parseFaceUV(uvo.getAsJsonObject("up"), tw, th);
                                    cube.faces[5] = parseFaceUV(uvo.getAsJsonObject("down"), tw, th);
                                } else if (uve.isJsonArray()) {
                                    float u = uve.getAsJsonArray().get(0).getAsFloat();
                                    float v = uve.getAsJsonArray().get(1).getAsFloat();
                                    float w = cube.size.x, h = cube.size.y, d = cube.size.z;
                                    cube.faces[4] = new FaceUV((u + d) / tw, v / th, (u + d + w) / tw, (v + d) / th);
                                    cube.faces[5] = new FaceUV((u + d + w) / tw, v / th, (u + d + 2 * w) / tw, (v + d) / th);
                                    cube.faces[2] = new FaceUV(u / tw, (v + d) / th, (u + d) / tw, (v + d + h) / th);
                                    cube.faces[0] = new FaceUV((u + d) / tw, (v + d) / th, (u + d + w) / tw, (v + d + h) / th);
                                    cube.faces[3] = new FaceUV((u + d + w) / tw, (v + d) / th, (u + 2 * d + w) / tw, (v + d) / th);
                                    cube.faces[1] = new FaceUV((u + 2 * d + w) / tw, (v + d) / th, (u + 2 * d + 2 * w) / tw, (v + d) / th);
                                }
                            }
                            bone.cubes.add(cube);
                        }
                    }
                    model.bones.put(bone.name, bone);
                }
            }

            for (Bone b : model.bones.values()) {
                if (b.parentName != null && model.bones.containsKey(b.parentName)) {
                    b.parent = model.bones.get(b.parentName);
                    b.parent.children.add(b);
                } else {
                    model.rootBones.add(b);
                }
                if (b.name.equalsIgnoreCase("camera")) {
                    model.cameraPivot = new Vector3f(b.pivot);
                }
            }
            return model;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private static FaceUV parseFaceUV(JsonObject fo, float tw, float th) {
        if (fo == null || !fo.has("uv") || !fo.has("uv_size")) return null;
        JsonArray uv = fo.getAsJsonArray("uv");
        JsonArray sz = fo.getAsJsonArray("uv_size");
        float u1 = uv.get(0).getAsFloat() / tw;
        float v1 = uv.get(1).getAsFloat() / th;
        float u2 = (uv.get(0).getAsFloat() + sz.get(0).getAsFloat()) / tw;
        float v2 = (uv.get(1).getAsFloat() + sz.get(1).getAsFloat()) / th;
        return new FaceUV(u1, v1, u2, v2);
    }

    public static Map<String, Animation> parseAnims(InputStream is) {
        Map<String, Animation> map = new HashMap<>();
        try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            if (!root.has("animations")) return map;

            JsonObject animsObj = root.getAsJsonObject("animations");
            for (Map.Entry<String, JsonElement> entry : animsObj.entrySet()) {
                String fullKey = entry.getKey();
                JsonObject ao = entry.getValue().getAsJsonObject();
                Animation a = new Animation();
                a.name = fullKey;
                a.length = ao.has("animation_length") ? ao.get("animation_length").getAsFloat() : 1.0F;
                if (ao.has("loop")) {
                    JsonElement le = ao.get("loop");
                    a.loop = le.isJsonPrimitive() && (le.getAsJsonPrimitive().isBoolean() ? le.getAsBoolean() : le.getAsString().equalsIgnoreCase("true"));
                }

                if (ao.has("bones")) {
                    JsonObject bonesObj = ao.getAsJsonObject("bones");
                    for (Map.Entry<String, JsonElement> boEntry : bonesObj.entrySet()) {
                        String boneName = boEntry.getKey();
                        JsonObject bo = boEntry.getValue().getAsJsonObject();
                        BoneTimeline bt = new BoneTimeline();
                        if (bo.has("rotation")) parseTrack(bo.get("rotation"), bt.rotations);
                        if (bo.has("position")) parseTrack(bo.get("position"), bt.positions);
                        if (bo.has("scale")) parseTrack(bo.get("scale"), bt.scales);
                        a.timelines.put(boneName, bt);
                    }
                }
                map.put(fullKey, a);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return map;
    }

    private static void parseTrack(JsonElement el, KeyframeTrack track) {
        if (el == null) return;
        if (el.isJsonArray()) {
            track.add(0.0F, parseVec3(el, 0, 0, 0));
        } else if (el.isJsonObject()) {
            for (Map.Entry<String, JsonElement> kf : el.getAsJsonObject().entrySet()) {
                try {
                    float t = Float.parseFloat(kf.getKey());
                    JsonElement val = kf.getValue();
                    Vector3f v;
                    if (val.isJsonArray()) {
                        v = parseVec3(val, 0, 0, 0);
                    } else if (val.isJsonObject()) {
                        JsonObject vo = val.getAsJsonObject();
                        if (vo.has("vector")) v = parseVec3(vo.get("vector"), 0, 0, 0);
                        else if (vo.has("post")) v = parseVec3(vo.get("post"), 0, 0, 0);
                        else v = new Vector3f();
                    } else {
                        v = new Vector3f();
                    }
                    track.add(t, v);
                } catch (NumberFormatException ignored) {}
            }
            track.sort();
        }
    }

    private static Vector3f parseVec3(JsonElement el, float dx, float dy, float dz) {
        if (el != null && el.isJsonArray()) {
            JsonArray a = el.getAsJsonArray();
            return new Vector3f(
                    a.size() > 0 ? a.get(0).getAsFloat() : dx,
                    a.size() > 1 ? a.get(1).getAsFloat() : dy,
                    a.size() > 2 ? a.get(2).getAsFloat() : dz
            );
        }
        return new Vector3f(dx, dy, dz);
    }
}