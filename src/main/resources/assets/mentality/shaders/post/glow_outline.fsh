#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D MaskSampler;

layout (std140) uniform GlowUniforms {
    vec4 GlowColor;   // rgb tint, a strength
    vec4 GlowParams;  // x radius, y intensity, z time, w softness
    vec4 GlowExtra;   // x fill, y style (0 default, 1 energy), z soft fill, w unused
};

const int SAMPLES = 32;
const int INNER_SAMPLES = 8;
const float GOLDEN_ANGLE = 2.39996323;

float cover(vec4 c) {
    return max(max(c.r, c.g), max(c.b, c.a));
}

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash(i);
    float b = hash(i + vec2(1.0, 0.0));
    float c = hash(i + vec2(0.0, 1.0));
    float d = hash(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(vec2 p) {
    float v = 0.0;
    float amp = 0.55;
    for (int i = 0; i < 3; i++) {
        v += amp * noise(p);
        p *= 2.07;
        amp *= 0.5;
    }
    return v;
}

void main() {
    ivec2 size = textureSize(MaskSampler, 0);
    vec2 texel = 1.0 / vec2(size);

    float radius = max(1.5, GlowParams.x) * max(0.65, float(size.y) / 1080.0);
    float intensity = max(0.1, GlowParams.y);
    float softness = clamp(GlowParams.w <= 0.0 ? 0.85 : GlowParams.w, 0.15, 1.5);
    float time = GlowParams.z;

    float fill = clamp(GlowExtra.x, 0.0, 1.0);
    float energy = step(0.5, GlowExtra.y);
    float softFill = step(0.5, GlowExtra.z);

    float center = cover(texture(MaskSampler, uv));

    float coreR = radius * 0.9;
    float haloR = radius * (2.0 + 1.6 * softness);

    float coreAcc = 0.0;
    float coreW = 0.0;
    float haloAcc = 0.0;
    float haloW = 0.0;
    vec3 haloCol = vec3(0.0);

    float spin = time * 0.12;

    for (int i = 0; i < SAMPLES; i++) {
        float t = (float(i) + 0.5) / float(SAMPLES);
        float r = sqrt(t);
        float a = float(i) * GOLDEN_ANGLE + spin;
        vec2 dir = vec2(cos(a), sin(a));

        vec4 cs = texture(MaskSampler, uv + dir * (r * coreR) * texel);
        float cm = cover(cs);
        float cw = exp(-2.8 * r * r);
        coreAcc += cm * cw;
        coreW += cw;

        vec4 hs = texture(MaskSampler, uv + dir * (r * haloR) * texel);
        float hm = cover(hs);
        float hw = exp(-2.0 * r * r);
        haloAcc += hm * hw;
        haloW += hw;
        haloCol += hs.rgb * hm * hw;
    }

    if (coreW > 0.0) {
        coreAcc /= coreW;
    }
    if (haloW > 0.0) {
        haloAcc /= haloW;
        haloCol /= haloW;
    }

    float mass = max(max(haloCol.r, haloCol.g), haloCol.b);
    vec3 tint = mass > 0.002 ? haloCol / mass : vec3(1.0);
    tint = mix(GlowColor.rgb, tint, 0.8);

    float pulse = 0.92 + 0.08 * sin(time * 2.2);

    float body = smoothstep(0.35, 0.9, center);
    float innerProx = 0.0;
    if (softFill > 0.5 && center > 0.35) {
        float innerR = radius * 2.4;
        float nearest = 1.0;
        for (int i = 0; i < INNER_SAMPLES; i++) {
            float a = float(i) * 0.7853981;
            vec2 dir = vec2(cos(a), sin(a));
            nearest = min(nearest, cover(texture(MaskSampler, uv + dir * (innerR * texel))));
        }
        innerProx = 1.0 - nearest;
    }
    float fillShape = body * mix(0.85, 0.25 + 0.75 * innerProx, softFill);
    float fillTerm = fillShape * fill * (0.55 + 0.45 * softFill);

    float rim = smoothstep(0.015, 0.45, coreAcc) * (1.0 - smoothstep(0.55, 1.0, center));
    float halo = smoothstep(0.0015, 0.5, haloAcc);
    halo = pow(halo, max(0.55, 1.25 - 0.5 * softness));

    vec3 rgb;
    float strength;

    if (energy > 0.5) {
        vec2 px = uv * vec2(size);
        float wobble = (fbm(px * 0.055 + vec2(time * 0.55, -time * 0.35)) - 0.5) * 0.46
                + (noise(px * 0.24 - vec2(time * 0.35, time * 0.18)) - 0.5) * 0.30;

        float edgeBand = 1.0 - smoothstep(0.25, 1.0, center);
        float arc = smoothstep(0.22, 0.62, coreAcc + wobble * 0.55) * edgeBand;
        float sparks = pow(clamp(haloAcc + wobble * 0.35, 0.0, 1.0), 2.4) * edgeBand;
        float white = clamp(arc * 0.85 + sparks * 0.75, 0.0, 1.0);

        strength = (arc * 1.45 + sparks * 1.05 + fillTerm) * intensity * pulse * GlowColor.a;
        vec3 lit = mix(tint * 0.85, vec3(1.0), clamp(0.40 + white * 0.55, 0.0, 0.95)) * min(strength, 2.6);
        rgb = lit / (1.0 + max(max(lit.r, lit.g), lit.b) * 0.35);
    } else {
        strength = (rim * 0.85 + halo * (0.9 + 0.7 * softness) + fillTerm)
                * intensity * pulse * GlowColor.a;
        vec3 lit = mix(tint, vec3(1.0), clamp(rim * 0.30, 0.0, 0.45)) * min(strength, 2.2);
        rgb = lit / (1.0 + max(max(lit.r, lit.g), lit.b) * 0.35);
    }

    if (strength <= 0.004) {
        discard;
    }

    finalColor = vec4(rgb, 0.0);
}
