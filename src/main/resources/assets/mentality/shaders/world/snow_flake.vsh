#version 330 core

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(std140) uniform SnowUniforms {
    mat4 uMVP;
};

out vec2 vUv;
out vec4 vColor;

void main() {
    gl_Position = uMVP * vec4(Position, 1.0);
    vUv = UV0;
    vColor = Color;
}
