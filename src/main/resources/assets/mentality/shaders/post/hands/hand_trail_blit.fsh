#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D TrailSampler;

void main() {
    finalColor = texture(TrailSampler, uv);
}
