#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D DepthSampler;

#moj_import <mentality:blocks_common.glsl>
#moj_import <mentality:world_sky_common.glsl>

void main() {
    if (!skyNearby(DepthSampler, uv)) {
        finalColor = vec4(0.0);
        return;
    }
    vec3 direction = skyDirection(uv);
    float time = SkyParams.x * SkyParams.z;
    int quality = int(SkyTexel.z + 0.5);
    // Каждый fbm — 6 октав value-noise; на Low урезаем и октавы, и число вызовов
    // (у туманности их 6, поэтому именно она тяжелее остальных режимов).
    int octaves = quality <= 0 ? 3 : (quality >= 2 ? 8 : 6);
    vec3 position = direction * 2.2;
    vec3 warp = vec3(
        fbmOctaves(position * 0.7 + vec3(time * 0.02, 0.0, 0.0), octaves),
        fbmOctaves(position * 0.7 + vec3(5.2, time * 0.018, 1.3), octaves),
        quality <= 0 ? 0.5 : fbmOctaves(position * 0.7 + vec3(1.7, 9.2, -time * 0.015), octaves)
    );
    position += (warp - 0.5) * 2.0;
    float firstNoise = fbmOctaves(position * 1.1, octaves);
    float secondNoise = fbmOctaves(position * 2.4 + 4.0, octaves);
    float density = pow(
        smoothstep(0.32, 0.95, firstNoise * 0.7 + secondNoise * 0.3),
        1.4
    );
    float hue = fbmOctaves(position * 0.6 + 9.0, octaves);
    vec3 nebula = mix(
        PrimaryColor.rgb,
        SecondaryColor.rgb,
        smoothstep(0.18, 0.85, hue)
    );
    nebula = mix(nebula, nebula * 1.7 + 0.25, density);
    vec3 cloud = vec3(0.010, 0.013, 0.024);
    cloud += nebula * density * 1.35;
    cloud += mix(PrimaryColor.rgb, SecondaryColor.rgb, 0.5)
            * pow(firstNoise, 2.0) * 0.12;
    finalColor = vec4(cloud, 0.0);
}
