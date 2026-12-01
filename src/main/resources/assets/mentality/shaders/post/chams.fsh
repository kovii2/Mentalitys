#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D SceneSampler;
uniform sampler2D MaskSampler;
uniform sampler2D DepthSampler;

layout(std140) uniform ChamsUniforms {
    vec4 FillColor;
    vec4 FillColor2;
    vec4 FillParams;
    vec4 FillParams2;
    vec4 CubesParams;
    vec4 ScreenParams;
};

float hash21(vec2 value) {
    value = fract(value * vec2(123.34, 345.45));
    value += dot(value, value + 34.345);
    return fract(value.x * value.y);
}

float noise(vec2 value) {
    vec2 cell = floor(value);
    vec2 local = fract(value);
    local = local * local * (3.0 - 2.0 * local);
    float a = hash21(cell);
    float b = hash21(cell + vec2(1.0, 0.0));
    float c = hash21(cell + vec2(0.0, 1.0));
    float d = hash21(cell + vec2(1.0));
    return mix(mix(a, b, local.x), mix(c, d, local.x), local.y);
}

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p *= 2.05;
        a *= 0.5;
    }
    return v;
}

vec3 calcPlasma(vec2 pos, float time) {
    float firstWarp = noise(pos * 0.6 + vec2(time * 0.45, -time * 0.6));
    float secondWarp = noise(pos * 1.3 + firstWarp * 2.2 + vec2(-time * 0.35, time * 0.5));
    float val = noise(pos + secondWarp * 2.4 + vec2(time * 0.2, -time * 0.7));
    float energy = smoothstep(0.15, 0.95, val);
    float vein = pow(energy, 2.5);
    vec3 color = mix(FillColor.rgb * 0.3, FillColor.rgb * 1.7, energy);
    color += FillColor2.rgb * vein * 0.9;
    return color;
}

vec3 calcNebula(vec2 p, float time) {
    float q = fbm(p * 0.7 + time * 0.25);
    float r = fbm(p * 0.7 + q * 1.6 - time * 0.2);
    return mix(FillColor.rgb * 0.4, FillColor2.rgb * 1.6, clamp(r * 1.4, 0.0, 1.0));
}

void main() {
    vec4 sceneColor = texture(SceneSampler, uv);
    float mask = texture(MaskSampler, uv).r;

    bool hasDirectSkin = (sceneColor.a > 0.05 && sceneColor.a < 0.992);
    bool isBehindWall = (mask > 0.1 && !hasDirectSkin);

    if (!hasDirectSkin && !isBehindWall) {
        finalColor = sceneColor;
        return;
    }

    if (FillParams2.w > 0.5 && !isBehindWall) {
        finalColor = sceneColor;
        return;
    }

    vec2 processUv = uv;

    if (CubesParams.x > 0.5) {
        float size = CubesParams.y;
        float gap = CubesParams.z;
        float total = size + gap;
        vec2 pixelCoord = uv * ScreenParams.zw;
        vec2 m = mod(pixelCoord, total);

        if (m.x >= size || m.y >= size) {
            finalColor = vec4(sceneColor.rgb * 0.35, sceneColor.a);
            return;
        }

        processUv = (floor(pixelCoord / total) * total + size * 0.5) * ScreenParams.xy;
    }

    float time = FillParams.x * FillParams.y;
    vec2 pos = processUv * vec2(ScreenParams.z / ScreenParams.w * 6.0, 10.0) * FillParams.z;
    int mode = int(FillParams2.x + 0.5);

    vec3 shaderColor = (mode == 1) ? calcNebula(pos, time) : calcPlasma(pos, time);
    shaderColor *= FillParams.w;

    if (FillParams2.y > 0.5) {
        vec2 off = ScreenParams.xy * 2.0;
        float mU = texture(MaskSampler, uv + vec2(0.0, off.y)).r;
        float mD = texture(MaskSampler, uv - vec2(0.0, off.y)).r;
        float mL = texture(MaskSampler, uv - vec2(off.x, 0.0)).r;
        float mR = texture(MaskSampler, uv + vec2(off.x, 0.0)).r;
        float edge = clamp(4.0 * mask - (mU + mD + mL + mR), 0.0, 1.0);
        shaderColor += FillColor2.rgb * (edge * 2.2);
    }

    float finalAlpha = isBehindWall ? 1.0 : FillColor.a;
    vec3 baseRgb = isBehindWall ? vec3(0.0) : sceneColor.rgb;

    finalColor = vec4(mix(baseRgb, shaderColor, finalAlpha), sceneColor.a);
}