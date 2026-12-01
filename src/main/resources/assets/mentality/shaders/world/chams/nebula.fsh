#version 330 core

in vec2 uv;
in vec3 localPos;

out vec4 finalColor;

layout(std140) uniform BlockHighLightStyle {
    vec4 Tint;     // rgb: цвет, a: альфа
    vec4 Params;   // x: cubeSize, y: cubeGap, z: time, w: intensity
};

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 345.45));
    p += dot(p, p + 34.345);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 cell = floor(p);
    vec2 local = fract(p);
    local = local * local * (3.0 - 2.0 * local);
    float a = hash(cell);
    float b = hash(cell + vec2(1.0, 0.0));
    float c = hash(cell + vec2(0.0, 1.0));
    float d = hash(cell + vec2(1.0));
    return mix(mix(a, b, local.x), mix(c, d, local.x), local.y);
}

void main() {
    if (Params.x > 0.5) {
        float size = Params.x;
        float gap = Params.y;
        float total = size + gap;
        vec2 cell = mod(gl_FragCoord.xy, total);
        if (cell.x >= size || cell.y >= size) {
            discard;
        }
    }

    vec3 dX = dFdx(localPos);
    vec3 dY = dFdy(localPos);
    vec3 norm = normalize(cross(dX, dY));
    vec3 viewDir = normalize(-localPos);
    float NdotV = clamp(abs(dot(norm, viewDir)), 0.0, 1.0);
    float fresnel = pow(1.0 - NdotV, 2.0);

    float time = Params.z;
    vec2 pos = (localPos.xy + vec2(localPos.z * 0.6, -localPos.z * 0.4)) * 1.6;

    float firstWarp = noise(pos * 0.6 + vec2(time * 0.45, -time * 0.6));
    float secondWarp = noise(pos * 1.3 + firstWarp * 2.2 + vec2(-time * 0.35, time * 0.5));
    float val = noise(pos + secondWarp * 2.4 + vec2(time * 0.2, -time * 0.7));
    float energy = smoothstep(0.15, 0.95, val);
    float vein = pow(energy, 2.5);

    vec3 color = mix(Tint.rgb * 0.3, Tint.rgb * 1.9, energy);
    color += mix(Tint.rgb, vec3(1.0), 0.7) * vein * 0.9;

    color += mix(Tint.rgb, vec3(1.0), 0.5) * fresnel * 1.4;
    color *= Params.w;

    float finalAlpha = clamp(Tint.a * (0.8 + fresnel * 0.5), 0.0, 1.0);
    finalColor = vec4(clamp(color, 0.0, 1.0), finalAlpha);
}