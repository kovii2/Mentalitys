package cr7.mentality.auxiliary.builder;

import com.google.gson.annotations.SerializedName;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;


public class BuilderData {

    public record AimSample(
            @SerializedName("time") long timestamp,
            @SerializedName("dist") double distance,
            @SerializedName("deltaDist") double deltaDist,
            @SerializedName("errorYaw") float errorYaw,
            @SerializedName("errorPitch") float errorPitch,
            @SerializedName("velYaw") float velYaw,
            @SerializedName("velPitch") float velPitch,
            @SerializedName("accelYaw") float accelYaw,
            @SerializedName("accelPitch") float accelPitch,
            @SerializedName("boxX") double boxRelX,
            @SerializedName("boxY") double boxRelY,
            @SerializedName("boxZ") double boxRelZ,
            @SerializedName("isAttack") boolean isAttack,
            @SerializedName("isCrit") boolean isCrit,
            @SerializedName("inAir") boolean inAir,
            @SerializedName("playerSprinting") boolean playerSprinting,
            @SerializedName("targetMoving") boolean targetMoving,
            @SerializedName("targetOnGround") boolean targetOnGround,
            @SerializedName("targetFallDist") double targetFallDist,
            @SerializedName("targetRelSpeed") double targetRelSpeed
    ) {}

    public static Vec3 getHitboxRelativePoint(Vec3 eyePos, Vec3 lookVec, LivingEntity target) {
        AABB box = target.getBoundingBox();
        Vec3 end = eyePos.add(lookVec.scale(6.0));
        var clip = box.clip(eyePos, end);
        Vec3 point = clip.orElse(getClosestPointOnAABB(eyePos, box));

        double relX = (box.maxX - box.minX > 0.001) ? (point.x - box.minX) / (box.maxX - box.minX) : 0.5;
        double relY = (box.maxY - box.minY > 0.001) ? (point.y - box.minY) / (box.maxY - box.minY) : 0.5;
        double relZ = (box.maxZ - box.minZ > 0.001) ? (point.z - box.minZ) / (box.maxZ - box.minZ) : 0.5;

        return new Vec3(
                Mth.clamp((float) relX, 0.0F, 1.0F),
                Mth.clamp((float) relY, 0.0F, 1.0F),
                Mth.clamp((float) relZ, 0.0F, 1.0F)
        );
    }

    private static Vec3 getClosestPointOnAABB(Vec3 from, AABB box) {
        return new Vec3(
                Mth.clamp(from.x, box.minX, box.maxX),
                Mth.clamp(from.y, box.minY, box.maxY),
                Mth.clamp(from.z, box.minZ, box.maxZ)
        );
    }
}