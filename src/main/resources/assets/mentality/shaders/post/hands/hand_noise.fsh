#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D MaskSampler;

layout(std140) uniform HandFillUniforms {
    vec4 FillColor;
    vec4 FillParams;
};

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i + vec2(0.0, 0.0)), hash(i + vec2(1.0, 0.0)), u.x),
               mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
}

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    mat2 rot = mat2(0.8, 0.6, -0.6, 0.8);
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p = rot * p * 2.05 + vec2(1.4, 3.1);
        a *= 0.5;
    }
    return v;
}

void main() {
    float mask = texture(MaskSampler, uv).a;
    if (mask < 0.01) {
        discard;
    }

    float t = FillParams.x * 0.5;

    vec2 p = uv * 4.5;

    vec2 drift1 = vec2(t * 0.18, -t * 0.12);
    vec2 drift2 = vec2(-t * 0.14, t * 0.20);

    vec2 q = vec2(
        fbm(p + drift1),
        fbm(p + drift2 + vec2(4.1, 2.7))
    );

    vec2 r = vec2(
        fbm(p + 2.5 * q + drift1 * 0.5 + vec2(1.7, 8.2)),
        fbm(p + 2.5 * q + drift2 * 0.5 + vec2(6.3, 3.4))
    );

    float smoke = fbm(p + 2.0 * r);

    float wave1 = sin((smoke * 5.0 + r.x * 3.0) + t * 0.9) * 0.5 + 0.5;
    float wave2 = cos((smoke * 4.0 - r.y * 3.5) - t * 0.7) * 0.5 + 0.5;

    float pattern = mix(smoke, mix(wave1, wave2, 0.5), 0.55);

    vec3 colDeep  = FillColor.rgb * 0.45;
    vec3 colMid   = FillColor.rgb * 1.05;
    vec3 colLight = mix(FillColor.rgb * 1.25, vec3(1.0), 0.20);

    vec3 finalRgb = mix(colDeep, colMid, smoothstep(0.15, 0.60, pattern));
    finalRgb = mix(finalRgb, colLight, smoothstep(0.55, 0.92, pattern));

    float alpha = mask * FillColor.a * (0.60 + 0.40 * pattern);

    finalColor = vec4(clamp(finalRgb, 0.0, 1.0), clamp(alpha, 0.0, 1.0));
}