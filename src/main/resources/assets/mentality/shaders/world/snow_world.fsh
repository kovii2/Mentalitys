#version 330 core

in vec2 vWorldXZ;
in vec4 vColor;
in vec3 vLocalPos;

out vec4 fragColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float common_noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash12(i + vec2(0.0, 0.0)), hash12(i + vec2(1.0, 0.0)), u.x),
               mix(hash12(i + vec2(0.0, 1.0)), hash12(i + vec2(1.0, 1.0)), u.x), u.y);
}

float fbm(vec2 x) {
    float v = 0.0;
    float a = 0.5;
    vec2 shift = vec2(100.0);
    mat2 rot = mat2(cos(0.5), sin(0.5), -sin(0.5), cos(0.5));
    for (int i = 0; i < 4; ++i) {
        v += a * common_noise(x);
        x = rot * x * 2.0 + shift;
        a *= 0.5;
    }
    return v;
}

float snowHeight(vec2 pos) {
    return fbm(pos * 0.36) * 0.74 + common_noise(pos * 1.55) * 0.26;
}

vec3 applyLighting(vec3 albedo, float shade, float light) {
    vec3 nightTint = vec3(0.64, 0.72, 0.96);
    vec3 dayTint = vec3(1.0, 1.0, 1.0);
    vec3 snowTint = mix(nightTint, dayTint, light);
    float effLight = mix(0.08, 1.0, pow(clamp(light, 0.0, 1.0), 1.10));
    return clamp(albedo * shade * snowTint * effLight, 0.0, 1.0);
}

bool inFootprintBox(vec2 uv) {
    vec2 q = floor(uv * vec2(8.0, 10.0)) / vec2(8.0, 10.0) + vec2(0.0625, 0.05);
    return q.x >= 0.14 && q.x <= 0.86 && q.y >= 0.10 && q.y <= 0.90;
}

void main() {
    float progress = clamp(vColor.g, 0.0, 1.0);
    if (progress <= 0.001) discard;

    float alpha = vColor.a;
    if (alpha <= 0.008) discard;

    float light = clamp(vColor.r, 0.0, 1.0);
    int matCode = int(vColor.b * 255.0 + 0.5);
    float camDist = length(vLocalPos);
    vec3 viewDir = camDist > 0.001 ? (-vLocalPos / camDist) : vec3(0.0, 1.0, 0.0);

    if (matCode >= 120 && matCode < 175) {
        vec2 uv = clamp(vWorldXZ, 0.0, 1.0);

        float fpYaw = clamp((float(matCode) - 120.0) / 54.0, 0.0, 1.0) * 6.2831853;
        vec2 fwd = vec2(-sin(fpYaw), cos(fpYaw));
        vec2 side = vec2(-fwd.y, fwd.x);
        vec2 viewTS = vec2(dot(viewDir.xz, side), -dot(viewDir.xz, fwd));

        vec2 bottomUV = uv - (viewTS / max(abs(viewDir.y), 0.42)) * 0.048;

        vec2 shaped = (bottomUV - 0.5) * vec2(1.0, 1.14);
        float d = length(shaped);
        if (d > 0.50) discard;

        float core = 1.0 - smoothstep(0.16, 0.50, d);
        vec3 trodden = mix(vec3(0.50, 0.57, 0.71), vec3(0.83, 0.88, 0.97), core);
        float shade = 0.90 + 0.12 * core;
        fragColor = vec4(applyLighting(trodden, shade, light), alpha * (0.60 + 0.32 * core));
        return;
    }

    if (matCode >= 175 && matCode < 245) {
        if (progress < 0.18) discard;
        float t = clamp(vWorldXZ.y, 0.0, 1.0);
        float edgeMask = 1.0;
        if (progress < 0.85) {
            float edgeField = fbm(vec2(vWorldXZ.x * 0.30, 0.37));
            float edgeDepth = progress * 1.42 - (1.0 - edgeField) * 0.88;
            if (edgeDepth <= 0.0) discard;
            edgeMask = smoothstep(0.0, 0.28, edgeDepth);
        }

        float shade = mix(1.0, 0.88, smoothstep(0.05, 0.85, t));
        float wave = common_noise(vec2(vWorldXZ.x * 1.6, 3.7)) * 0.10;
        float softFade = 1.0 - smoothstep(0.76 + wave, 1.0, t);
        if (softFade <= 0.015) discard;

        float fluff = 0.97 + 0.03 * common_noise(vec2(vWorldXZ.x * 2.0, t * 2.5));
        vec3 snowCol = mix(vec3(0.96, 0.975, 1.0), vec3(0.985, 0.992, 1.0), 1.0 - smoothstep(0.0, 0.45, t)) * fluff;
        fragColor = vec4(applyLighting(snowCol, shade, light), alpha * softFade * edgeMask);
        return;
    }

    if (matCode == 247) {
        vec2 pix = floor(vWorldXZ * 16.0);
        float macro = fbm(pix * 0.085 + vec2(4.3, 9.1));
        float mid = common_noise(pix * 0.24 + vec2(17.2, 3.8));
        float speck = hash12(pix + 31.7);
        float organic = macro * 0.48 + mid * 0.32 + speck * 0.20;
        float threshold = 1.04 - progress * 1.18;
        if (organic < threshold) discard;

        float shade = 0.94 + 0.06 * mid;
        vec3 snowPix = mix(vec3(0.93, 0.96, 1.0), vec3(1.0, 1.0, 1.0), speck * 0.55 + 0.35);
        fragColor = vec4(applyLighting(snowPix, shade, light), alpha);
        return;
    }

    bool isLeafTop = (matCode == 246);
    bool useParallax = matCode >= 252;
    vec2 sampleXZ = vWorldXZ;
    float heightVal = 0.5;
    float reliefShade = 1.0;

    if (camDist < 36.0) {
        heightVal = snowHeight(vWorldXZ);
        if (useParallax && progress > 0.16) {
            float nearMask = 1.0 - smoothstep(14.0, 36.0, camDist);
            vec2 pShift = (viewDir.xz / max(abs(viewDir.y), 0.34)) * ((1.0 - heightVal) * 0.075 * progress * nearMask);
            sampleXZ += pShift;
            heightVal = snowHeight(sampleXZ);
        }
        if (camDist < 26.0) {
            float eps = 0.16;
            float hx = snowHeight(sampleXZ + vec2(eps, 0.0)) - snowHeight(sampleXZ - vec2(eps, 0.0));
            float hz = snowHeight(sampleXZ + vec2(0.0, eps)) - snowHeight(sampleXZ - vec2(0.0, eps));
            float slope = clamp(hx * 0.60 + hz * 0.45, -0.28, 0.28);
            float nearMask = 1.0 - smoothstep(12.0, 26.0, camDist);
            reliefShade = 1.0 + slope * 0.28 * progress * nearMask;
        }
    }

    float field = fbm(sampleXZ * (isLeafTop ? 0.85 : 0.30));
    float microFluff = common_noise(sampleXZ * 2.1);
    float depth = progress * 1.42 - (1.0 - field) * (isLeafTop ? 1.15 : 0.88) + (microFluff - 0.5) * 0.14;

    if (depth <= 0.0) discard;

    float edgeSoftness = 1.0;
    if (progress < 0.85 || isLeafTop) {
        edgeSoftness = smoothstep(0.0, isLeafTop ? 0.36 : 0.28, depth);
        if (edgeSoftness <= 0.02) discard;
    }

    vec3 snowBase = mix(vec3(0.94, 0.965, 1.0), vec3(1.0, 1.0, 1.0), smoothstep(0.18, 0.78, heightVal));
    snowBase *= (0.975 + 0.025 * microFluff);

    fragColor = vec4(applyLighting(snowBase, clamp(reliefShade, 0.90, 1.08), light), alpha * edgeSoftness);
}
