#version 330 core

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(std140) uniform SnowUniforms {
    mat4 uMVP;
};

out vec2 vWorldXZ;
out vec4 vColor;
out vec3 vLocalPos;

void main() {
    gl_Position = uMVP * vec4(Position, 1.0);
    vWorldXZ = UV0;
    vColor = Color;
    vLocalPos = Position;
}
