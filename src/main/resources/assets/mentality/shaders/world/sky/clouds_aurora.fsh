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
    int octaves = quality <= 0 ? 3 : (quality >= 2 ? 7 : 5);

    float azimuth = atan(direction.z, direction.x);
    float elevation = asin(clamp(direction.y, -1.0, 1.0));

    float warp = fbmOctaves(vec3(azimuth * 1.6 + time * 0.02, elevation * 0.8, time * 0.015), octaves);
    float curtainHeight = 0.26 + 0.60 * warp;
    float band = (elevation - curtainHeight) / 0.27;
    float ribbon = exp(-band * band);

    float rays = fbmOctaves(vec3(azimuth * 24.0 + time * 0.06, elevation * 3.0 - time * 0.025, 1.7), octaves);
    rays = 0.30 + 0.95 * smoothstep(0.28, 0.82, rays);

    float streak = smoothstep(0.70, 1.0, fbmOctaves(vec3(azimuth * 3.4 - time * 0.03, elevation * 2.2, 4.2), octaves));

    float mask = ribbon * rays
            * smoothstep(-0.03, 0.16, elevation)
            * (1.0 - smoothstep(0.74, 1.0, elevation));

    vec3 green = vec3(0.18, 1.0, 0.54);
    vec3 teal = vec3(0.20, 0.76, 1.0);
    vec3 violet = vec3(0.66, 0.34, 1.0);
    vec3 aurora = mix(green, teal, smoothstep(0.10, 0.46, elevation));
    aurora = mix(aurora, violet, smoothstep(0.50, 0.95, elevation));
    aurora *= 1.0 + streak * 1.9;

    vec3 tint = mix(PrimaryColor.rgb, SecondaryColor.rgb, 0.5 + 0.5 * sin(azimuth * 0.8 + time * 0.04));
    aurora = mix(aurora, aurora * (0.45 + tint * 2.0), 0.55);

    float horizon = smoothstep(-0.15, 0.35, elevation);
    vec3 sky = mix(vec3(0.008, 0.013, 0.030), vec3(0.011, 0.019, 0.044), horizon);
    sky += vec3(0.015, 0.045, 0.095) * pow(max(1.0 - abs(elevation) * 2.4, 0.0), 3.0);

    finalColor = vec4(sky + aurora * mask * 2.2, 0.0);
}
