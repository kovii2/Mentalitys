#version 330 core

#moj_import <mentality:hands_item_color.glsl>

in vec2 uv;
out vec4 finalColor;

uniform sampler2D BloomSampler;
uniform sampler2D MaskSampler;

layout(std140) uniform HandGlowOutline {
    vec4 Params;       // x brightness, y itemColor, z unused, w unused
    vec4 GlowColor1;
    vec4 GlowColor2;
    vec4 OutlineColor;
    vec4 Effects;      // xy size, z outline thickness, w unused
};

float coverageAt(vec2 coord) {
    return texture(MaskSampler, coord).a;
}

void main() {
    vec2 texel = 1.0 / max(Effects.xy, vec2(1.0));
    vec2 low = texel * 0.5;
    vec2 high = vec2(1.0) - low;
    vec2 safeUv = clamp(uv, low, high);

    vec4 bloom = texture(BloomSampler, safeUv);
    float bloomMask = bloom.a;
    if (bloomMask < 0.002) discard;

    float coverage = coverageAt(safeUv);
    if (coverage >= 0.22) discard;

    if (coverage < 0.5 && bloomMask > 0.08) {
        float left = coverageAt(safeUv - vec2(texel.x, 0.0));
        float right = coverageAt(safeUv + vec2(texel.x, 0.0));
        float down = coverageAt(safeUv - vec2(0.0, texel.y));
        float up = coverageAt(safeUv + vec2(0.0, texel.y));
        coverage = max(coverage, max(min(left, right), min(down, up)));
        if (coverage < 0.5 && left + right + down + up > 1.5) coverage = 1.0;
    }
    float handMask = smoothstep(0.01, 0.22, coverage);
    float bloomAlpha = bloomMask * (1.0 - handMask);
    if (bloomAlpha < 0.002) discard;

    float intensity = bloomAlpha * Params.x;
    float core = pow(clamp(bloomAlpha, 0.0, 1.0), 0.55);
    vec3 baseColor = mix(GlowColor2.rgb, GlowColor1.rgb, core);
    if (Params.y > 0.5) baseColor = handsBloomColor(bloom);
    finalColor = vec4(max(baseColor, vec3(0.0)), clamp(intensity, 0.0, 1.0));
}
