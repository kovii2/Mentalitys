#version 330 core

// Vulkan требует, чтобы все не-сэмплерные uniform'ы лежали в блоке (std140).
layout(std140) uniform MenuBackgroundUniforms {
    vec4 ColorA;
    vec4 ColorB;
    vec4 ThemeAccent;
    vec2 Resolution;
    float Time;
    float Transition;
    float Shade;
    float PreviousStyle;
    float Style;
};

in vec2 texCoord;
out vec4 fragColor;

float hash12(vec2 p) {
    uvec2 cell = uvec2(ivec2(p));
    uint hash = cell.x * 1597334677u ^ cell.y * 3812015801u;
    hash = (hash ^ (hash >> 16u)) * 2246822519u;
    hash = (hash ^ (hash >> 13u)) * 3266489917u;
    hash ^= hash >> 16u;
    return float(hash & 0x00ffffffu) / 16777216.0;
}

float noise2(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    float a = hash12(i);
    float b = hash12(i + vec2(1.0, 0.0));
    float c = hash12(i + vec2(0.0, 1.0));
    float d = hash12(i + vec2(1.0, 1.0));
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float fbm(vec2 p) {
    float sum = 0.0;
    float amp = 0.5;
    mat2 m = mat2(1.7, -1.2, 1.2, 1.7);
    for (int i = 0; i < 4; i++) {
        sum += amp * noise2(p);
        p = m * p + vec2(13.1, 7.7);
        amp *= 0.5;
    }
    return sum;
}

vec3 drawSmoothRibbon(vec2 uv, float time, float speed, float freq, float ampPx, float baseFrac, float slope, float phase, float intensity) {
    float nx = uv.x;
    float base = baseFrac + (nx - 0.5) * slope;
    float a1 = nx * (freq * 3.14159265) + time * speed + phase;
    float a2 = nx * (freq * 0.60 * 3.14159265) - time * (speed * 0.65) + (phase * 0.40);

    float ampUv = ampPx / max(Resolution.y, 1.0);
    float ribbonY = base + sin(a1) * ampUv + cos(a2) * (ampUv * 0.28);

    float distPx = abs(uv.y - ribbonY) * Resolution.y;

    float halo = exp(-distPx * 0.045) * 0.16;
    float threads = 0.90 + 0.10 * sin((uv.x * 80.0 + (uv.y - ribbonY) * 120.0) + time * 0.4);
    float glow = exp(-distPx * 0.18) * 0.45 * threads;
    float core = exp(-distPx * 0.70) * 0.95;

    vec3 accent = ColorB.rgb;
    vec3 coreCol = mix(accent, vec3(1.0), 0.85);

    return (accent * (halo + glow) + coreCol * core) * intensity;
}

vec3 getLiquidStyle(vec2 uv, vec2 p, float aspect) {
    float time = Time * 0.75;
    float flow = fbm(p * 0.88 + vec2(time * 0.055, -time * 0.04));
    float detail = fbm(p * 1.54 - vec2(time * 0.035, time * 0.022));
    float wave = 0.5 + 0.5 * sin((p.x * 2.64 + time * 0.26) + flow * 3.0 + detail * 1.8);

    vec3 low = ColorA.rgb * 0.28;
    vec3 mid = mix(ColorA.rgb, ColorB.rgb * 0.50, clamp(flow, 0.0, 1.0));
    vec3 high = ColorB.rgb * 0.85;

    vec3 liquid = mix(low, mid, clamp(flow * 1.15, 0.0, 1.0));
    liquid = mix(liquid, high, smoothstep(0.52, 1.0, wave) * 0.65);

    float ribTime = Time * 1.2;
    vec3 r1 = drawSmoothRibbon(uv, ribTime, 0.22, 1.15, 50.0, 0.32, 0.24, 0.0, 0.90);
    vec3 r2 = drawSmoothRibbon(uv, ribTime + 2.4, 0.18, 1.25, 58.0, 0.50, -0.26, 1.8, 1.00);
    vec3 r3 = drawSmoothRibbon(uv, ribTime + 4.8, 0.20, 1.05, 46.0, 0.68, 0.16, 3.4, 0.80);

    liquid += r1 + r2 + r3;
    float intersect = length(r1) * length(r2) * 1.2;
    liquid += mix(ColorB.rgb, vec3(1.0), 0.7) * clamp(intersect, 0.0, 0.35);

    return liquid;
}

vec3 getAuroraStyle(vec2 p) {
    float time = Time * 0.18;
    vec3 color = ColorA.rgb * 0.32;
    vec3 tint = mix(ColorB.rgb, ThemeAccent.rgb, 0.28);
    for (int i = 0; i < 3; i++) {
        float l = float(i);
        float x = p.x * (1.6 + l * 0.3) + time * (0.16 + l * 0.04);
        float edge = -0.08 + l * 0.16 + sin(x + l * 2.1) * 0.16;
        float d = p.y - edge;
        float curtain = exp(-abs(d) * 8.0) * smoothstep(-0.2, 0.04, d);
        color += tint * curtain * 0.5;
    }
    return color;
}

vec3 getWaveStyle(vec2 p) {
    float time = Time * 0.24;
    vec3 color = ColorA.rgb * 0.28;
    for (int i = 0; i < 5; i++) {
        float l = float(i);
        float line = (l - 2.0) * 0.12 - p.x * 0.28 + sin(p.x * 2.2 + time + l * 0.52) * 0.15;
        float d = abs(p.y - line);
        color += ColorB.rgb * (exp(-d * 200.0) * 0.6 + exp(-d * 35.0) * 0.2);
    }
    return color;
}

vec3 getStyleColor(int s, vec2 uv, vec2 p, float aspect) {
    if (s == 1) return getAuroraStyle(p);
    if (s == 2) return getWaveStyle(p);
    return getLiquidStyle(uv, p, aspect);
}

void main() {
    vec2 uv = gl_FragCoord.xy / max(Resolution, vec2(1.0));
    uv.y = 1.0 - uv.y;
    float aspect = max(Resolution.x / max(Resolution.y, 1.0), 0.0001);
    vec2 p = (uv - 0.5) * vec2(aspect, 1.0);

    int style = int(Style + 0.5);
    int previousStyle = int(PreviousStyle + 0.5);

    vec3 col = getStyleColor(style, uv, p, aspect);
    if (previousStyle != style && Transition < 1.0) {
        col = mix(getStyleColor(previousStyle, uv, p, aspect), col, clamp(Transition, 0.0, 1.0));
    }

    float vig = 1.0 - smoothstep(0.15, 1.25, length(p));
    col = clamp(col * (0.45 + vig * 0.55), 0.0, 1.0);
    col = mix(col, vec3(0.01, 0.02, 0.03), Shade);

    fragColor = vec4(col, 1.0);
}