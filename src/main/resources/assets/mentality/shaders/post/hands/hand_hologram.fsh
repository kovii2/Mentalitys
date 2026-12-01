#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D MaskSampler;

layout(std140) uniform HandFillUniforms {
    vec4 FillColor;
    vec4 FillParams;
};

float ribbon(vec2 p, vec2 dir, float freq, float speed, float width, float time) {
    vec2 d = normalize(dir);
    vec2 perp = vec2(-d.y, d.x);

    float along = dot(p, d);
    float across = dot(p, perp);

    float wave = sin(along * 2.8 + time * speed) * 0.35
               + cos(along * 4.5 - time * speed * 0.6) * 0.15;

    float pos = across + wave + time * speed * 0.25;

    float line = abs(sin(pos * freq));
    return pow(clamp(1.0 - line, 0.0, 1.0), width);
}

void main() {
    float mask = texture(MaskSampler, uv).a;
    if (mask < 0.01) {
        discard;
    }

    float time = FillParams.x * 0.8;

    vec2 p = uv * 3.0;
    float r1 = ribbon(p, vec2(1.0, 0.7), 2.2, 0.9, 14.0, time);
    float r2 = ribbon(p, vec2(0.8, -1.0), 2.5, 0.7, 16.0, time + 2.5);
    float r3 = ribbon(p, vec2(-1.0, 0.5), 1.8, 0.8, 12.0, time + 5.0);
    float r4 = ribbon(p, vec2(-0.3, 1.0), 3.0, 0.6, 18.0, time + 1.2);

    float lines = r1 + r2 * 0.9 + r3 * 0.8 + r4 * 0.7;

    vec3 lineColor = FillColor.rgb * 1.5;
    vec3 coreColor = mix(lineColor, vec3(1.0), 0.7);
    vec3 finalRgb = mix(lineColor, coreColor, clamp(lines * 0.5, 0.0, 1.0));

    float bgAlpha = 0.07;
    float lineAlpha = smoothstep(0.05, 0.9, lines) * 0.9;
    float finalAlpha = clamp(bgAlpha + lineAlpha, 0.0, 1.0) * FillColor.a * mask;

    finalColor = vec4(clamp(finalRgb, 0.0, 1.0), finalAlpha);
}