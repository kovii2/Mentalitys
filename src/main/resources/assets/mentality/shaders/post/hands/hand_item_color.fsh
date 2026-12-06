#version 330 core

#moj_import <mentality:hands_item_color.glsl>

in vec2 uv;
out vec4 finalColor;

uniform sampler2D MaskSampler;

vec4 itemSample(vec2 coord) {
    vec4 mask = texture(MaskSampler, coord);
    if (mask.a <= 0.0) return vec4(0.0);
    return vec4(handsItemColor(vec4(mask.rgb, 1.0)) * mask.a, mask.a);
}

void main() {
    vec2 offset = 0.5 / vec2(textureSize(MaskSampler, 0));
    finalColor = (itemSample(uv - offset)
            + itemSample(uv + offset)
            + itemSample(uv + vec2(offset.x, -offset.y))
            + itemSample(uv + vec2(-offset.x, offset.y))) * 0.25;
}
