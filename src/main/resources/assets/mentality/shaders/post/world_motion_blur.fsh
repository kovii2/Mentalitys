#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D SceneSampler;
uniform sampler2D PrevSampler;

layout(std140) uniform MotionBlurUniforms {
    vec4 Params;   // x = blend strength
    vec4 Motion;   // xy = previous frame offset in UV
};

const int TAPS = 6;

void main() {
    vec3 scene = texture(SceneSampler, uv).rgb;
    vec2 motion = Motion.xy;
    float strength = clamp(Params.x, 0.0, 0.95);

    // Trail along the motion vector: samples from the previous position to the current one.
    vec3 trail = vec3(0.0);
    float weightSum = 0.0;
    for (int i = 0; i < TAPS; i++) {
        float t = float(i) / float(TAPS - 1);
        vec2 offset = motion * (1.0 - t);
        float weight = 1.0 - 0.32 * t;
        trail += texture(PrevSampler, clamp(uv + offset, vec2(0.0015), vec2(0.9985))).rgb * weight;
        weightSum += weight;
    }
    trail /= max(weightSum, 0.0001);

    vec3 result = mix(scene, trail, strength * 0.85);

    // Soft dithering to avoid banding on gradients.
    float noise = fract(sin(dot(uv * 1000.0, vec2(12.9898, 78.233))) * 43758.5453) / 255.0;
    finalColor = vec4(clamp(result + vec3(noise), 0.0, 1.0), 1.0);
}
