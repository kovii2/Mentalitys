#version 330

// Chams «Flat» look for the ElytraPredict prediction model: the skin is used
// only as an alpha-cutout silhouette (same 0.1 cutout as the chams mask),
// the fill is one flat tint drawn additively.
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

uniform sampler2D Sampler0;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

void main() {
    float coverage = texture(Sampler0, texCoord0).a * vertexColor.a;
    if (coverage < 0.1) discard;
    fragColor = vec4(vertexColor.rgb, coverage) * ColorModulator;
}
