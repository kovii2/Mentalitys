#version 330 core

in vec2 vUv;
in vec4 vColor;
out vec4 fragColor;

void main() {
    vec2 centered = vUv * 2.0 - 1.0;
    float radiusSq = dot(centered, centered);
    if (radiusSq > 1.0 || vColor.a <= 0.004) {
        discard;
    }
    float softness = 1.0 - smoothstep(0.30, 1.0, radiusSq);
    fragColor = vec4(vColor.rgb, vColor.a * softness);
}
