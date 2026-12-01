#version 330 core

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;

out vec2 texCoord;

void main() {
    texCoord = UV0;
    gl_Position = vec4(Position.xy, 0.0, 1.0);
}