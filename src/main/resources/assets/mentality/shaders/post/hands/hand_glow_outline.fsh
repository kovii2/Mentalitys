#version 330 core

#moj_import <mentality:hands_item_color.glsl>

in vec2 uv;
out vec4 finalColor;

uniform sampler2D BloomSampler;
uniform sampler2D MaskSampler;
uniform sampler2D HandSampler;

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

vec3 itemTintAt(vec2 coord) {
    vec4 sampleColor = texture(HandSampler, clamp(coord, vec2(0.0), vec2(1.0)));
    float weight = smoothstep(0.001, 0.08, sampleColor.a);
    return handsItemColor(vec4(sampleColor.rgb, 1.0)) * weight;
}

vec3 outlineItemColor(vec2 safeUv, vec2 texel, float thickness, vec3 fallback) {
    vec2 offset = texel * max(thickness, 1.0);
    vec2 diagonal = offset * 0.7071;
    vec3 color = itemTintAt(safeUv - vec2(offset.x, 0.0))
            + itemTintAt(safeUv + vec2(offset.x, 0.0))
            + itemTintAt(safeUv - vec2(0.0, offset.y))
            + itemTintAt(safeUv + vec2(0.0, offset.y))
            + itemTintAt(safeUv - diagonal)
            + itemTintAt(safeUv + diagonal)
            + itemTintAt(safeUv + vec2(-diagonal.x, diagonal.y))
            + itemTintAt(safeUv + vec2(diagonal.x, -diagonal.y));
    float mass = max(max(color.r, color.g), color.b);
    return mass > 0.02 ? color / mass : fallback;
}

void main() {
    vec2 texel = 1.0 / max(Effects.xy, vec2(1.0));
    vec2 safeUv = clamp(uv, texel * 0.5, vec2(1.0) - texel * 0.5);

    vec4 bloom = texture(BloomSampler, safeUv);
    float bloomMask = bloom.a;
    if (bloomMask < 0.0005) discard;

    float center = coverageAt(safeUv);
    float handMask = smoothstep(0.01, 0.22, center);

    float thickness = Effects.z;
    float outlineAlpha = 0.0;
    vec3 outlineColor = OutlineColor.rgb;
    if (thickness > 0.001) {
        vec2 step8 = texel * max(thickness, 1.0);
        float neighbor = max(max(coverageAt(safeUv + vec2(step8.x, 0.0)),
                                 coverageAt(safeUv - vec2(step8.x, 0.0))),
                             max(coverageAt(safeUv + vec2(0.0, step8.y)),
                                 coverageAt(safeUv - vec2(0.0, step8.y))));
        neighbor = max(neighbor, max(coverageAt(safeUv + step8 * 0.7071),
                                     coverageAt(safeUv - step8 * 0.7071)));
        neighbor = max(neighbor, max(coverageAt(safeUv + vec2(step8.x, -step8.y) * 0.7071),
                                     coverageAt(safeUv + vec2(-step8.x, step8.y) * 0.7071)));
        float outline = smoothstep(0.02, 0.28, neighbor) * (1.0 - handMask);
        outlineAlpha = outline * OutlineColor.a;
        if (Params.y > 0.5) {
            outlineColor = outlineItemColor(safeUv, texel, thickness, handsBloomColor(bloom));
        }
    }

    float glowAlpha = clamp(bloomMask * (1.0 - handMask) * Params.x, 0.0, 1.0);
    vec3 glowColor = vec3(0.0);
    if (glowAlpha >= 0.002) {
        float core = pow(clamp(bloomMask * (1.0 - handMask), 0.0, 1.0), 0.55);
        glowColor = Params.y > 0.5 ? handsBloomColor(bloom) : mix(GlowColor2.rgb, GlowColor1.rgb, core);
        glowColor *= glowAlpha;
    }

    float alpha = clamp(max(glowAlpha, outlineAlpha), 0.0, 1.0);
    if (alpha < 0.002) discard;

    finalColor = vec4(glowColor + outlineColor * outlineAlpha, alpha);
}
