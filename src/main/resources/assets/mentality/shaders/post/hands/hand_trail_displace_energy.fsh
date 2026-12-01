#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D TrailSampler;

layout(std140) uniform TrailDisplace {
    vec2 Offset;
    vec2 TextureSize;
    vec4 Params;
    vec4 Motion;
};

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

vec4 historyAt(vec2 coord) {
    if (any(lessThan(coord, vec2(0.0))) || any(greaterThan(coord, vec2(1.0)))) return vec4(0.0);
    return texture(TrailSampler, coord);
}

void main() {
    vec2 pixel = 1.0 / max(TextureSize, vec2(1.0));
    float time = Params.y;
    float delta = Params.z;

    float waveA = sin(uv.y * 23.0 - time * 3.2);
    float waveB = sin(uv.y * 47.0 + uv.x * 13.0 + time * 2.1);
    float grain = hash(floor(uv * TextureSize * 0.12) + floor(time * 12.0));
    float electricFlow = (waveA * 0.65 + waveB * 0.25 + (grain - 0.5) * 0.18) * Params.w;
    vec2 flow = Offset + vec2(electricFlow * pixel.x * 2.2, Offset.y * uv.y);
    vec2 source = uv - flow;

    vec4 history = historyAt(source) * 0.38;
    history += historyAt(source + vec2(pixel.x * 1.4, 0.0)) * 0.17;
    history += historyAt(source - vec2(pixel.x * 1.4, 0.0)) * 0.17;
    history += historyAt(source + vec2(0.0, pixel.y * 1.2)) * 0.12;
    history += historyAt(source - vec2(0.0, pixel.y * 1.2)) * 0.12;
    history += historyAt(source + vec2(pixel.x, pixel.y)) * 0.02;
    history += historyAt(source - vec2(pixel.x, pixel.y)) * 0.02;

    float frameScale = clamp(delta * 60.0, 0.0, 6.0);
    float retention = pow(clamp(1.0 - Params.x, 0.70, 0.999), frameScale);
    float oldAlpha = history.a;
    float newAlpha = oldAlpha * retention;
    float alphaScale = oldAlpha > 0.0001 ? newAlpha / oldAlpha : 0.0;

    vec2 chroma = vec2(pixel.x * (0.7 + abs(waveA) * 0.8), 0.0);
    float red = historyAt(source + chroma).r;
    float blue = historyAt(source - chroma).b;
    vec3 spectral = mix(history.rgb, vec3(red, history.g, blue), 0.16);

    float pulse = 0.965 + 0.035 * sin(time * 7.0 + uv.y * 31.0);
    finalColor = vec4(spectral * alphaScale * pulse, newAlpha);
}