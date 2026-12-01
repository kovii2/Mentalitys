#version 150
#moj_import <mentality:hands_item_color.glsl>

uniform sampler2D BloomSampler;
uniform sampler2D HandsSampler;
uniform sampler2D TrailSampler;

layout(std140) uniform HandsSettings {
    vec4 HandsColor;
    vec4 HandsColor2;
    vec4 HandsParams;
};

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec4 bloom = texture(BloomSampler, texCoord);
    float mask = texture(HandsSampler, texCoord).a;
    float softBloom = clamp(bloom.a, 0.0, 1.0);
    float a = clamp(softBloom * (1.0 - mask) * HandsColor.w, 0.0, 1.0);
    vec3 grad = mix(HandsColor.rgb, HandsColor2.rgb, texCoord.y);
    vec3 glowColor = grad;
    float itemMix = clamp(HandsColor2.w, 0.0, 1.0);
    if (itemMix > 0.001) {
        vec3 itemColor = bloom.a > 0.001 ? handsBloomColor(bloom) : grad;
        glowColor = mix(grad, itemColor, itemMix);
    }
    vec3 add = glowColor * a;

    if (HandsParams.x > 0.5) {
        vec4 trail = texture(TrailSampler, texCoord);
        add += trail.rgb * (1.0 - mask);
    }

    if (dot(add, add) <= 1.0e-6) {
        discard;
    }
    fragColor = vec4(add, 0.0);
}
