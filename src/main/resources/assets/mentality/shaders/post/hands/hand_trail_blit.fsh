#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D TrailSampler;
uniform sampler2D MaskSampler;

void main() {
    float hand = smoothstep(0.10, 0.50, texture(MaskSampler, uv).a);
    finalColor = texture(TrailSampler, uv) * (1.0 - hand);
}
