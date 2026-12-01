#version 330 core

in vec2 uv;
in vec3 localPos;

out vec4 finalColor;

layout(std140) uniform BlockHighLightStyle {
    vec4 Tint;     // rgb: цвет, a: альфа
    vec4 Params;   // x: cubeSize, y: cubeGap, z: time, w: intensity
};

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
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

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p *= 2.05;
        a *= 0.5;
    }
    return v;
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

    float fresnel = pow(1.0 - NdotV, 2.2);

    float time = Params.z;
    vec2 bodyCoords = (localPos.xy + vec2(localPos.z * 0.7, localPos.y * 0.3)) * 1.8;

    float q = fbm(bodyCoords + time * 0.25);
    float r = fbm(bodyCoords + q * 1.6 - time * 0.2);

    vec3 basePlasma = mix(Tint.rgb * 0.4, vec3(1.0), clamp(r * 1.4, 0.0, 1.0));
    vec3 glowOutline = mix(Tint.rgb, vec3(1.0), 0.6) * fresnel * 1.5;

    vec3 finalRgb = (basePlasma + glowOutline) * Params.w;
    float finalAlpha = clamp(Tint.a * (0.75 + fresnel * 0.6), 0.0, 1.0);

    finalColor = vec4(clamp(finalRgb, 0.0, 1.0), finalAlpha);
}