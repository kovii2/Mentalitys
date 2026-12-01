#version 330 core

#moj_import <mentality:hands_item_color.glsl>

in vec2 uv;
out vec4 finalColor;

uniform sampler2D BloomSampler;
uniform sampler2D MaskSampler;

layout(std140) uniform TrailEnergy {
    vec4 Params;
    vec4 EnergyParams;
    vec4 GlowColor1;
    vec4 GlowColor2;
};

void main() {
    // Шлейф живёт только у руки: внутри ладони его нет (это контур, как у огня),
    // а по всему экрану он не расходится, потому что запирается по чёткой маске.
    float hand = texture(MaskSampler, uv).a;
    if (hand < 0.015) discard;
    if (hand > 0.92) discard;

    vec4 bloom = texture(BloomSampler, uv);
    float coverage = bloom.a;
    float mask = coverage * smoothstep(0.015, 0.45, hand);
    if (mask < 0.001) discard;

    float time = EnergyParams.x;
    float strength = EnergyParams.y;
    float pulseStrength = EnergyParams.z;
    float itemColor = EnergyParams.w;

    float exposure = Params.x * strength;
    float halo = smoothstep(0.002, 0.24, mask);
    float body = smoothstep(0.10, 0.58, mask);
    float core = smoothstep(0.38, 0.92, mask * exposure);

    float gradient = smoothstep(0.18, 0.92, uv.y);
    vec3 bloomTint = handsBloomColor(bloom);
    vec3 color1 = itemColor > 0.5 ? bloomTint : GlowColor1.rgb;
    vec3 color2 = itemColor > 0.5 ? color1 : GlowColor2.rgb;
    vec3 baseColor = mix(color1, color2, gradient);
    vec3 outerColor = mix(color2, baseColor, 0.35);

    float filamentA = 0.5 + 0.5 * sin(
            uv.y * 92.0 + sin(uv.x * 31.0 - time * 1.7) * 2.2 - time * 8.0
    );
    float filamentB = 0.5 + 0.5 * sin(
            uv.x * 67.0 - uv.y * 29.0 + time * 5.3
    );
    float filament = pow(max(filamentA, filamentB * 0.82), 7.0) * halo * pulseStrength;
    float pulse = 1.0 + 0.12 * pulseStrength
            * sin(time * (3.5 + pulseStrength * 2.0) + uv.y * 18.0);

    vec3 color = mix(outerColor * 0.68, baseColor * 1.18, body);
    color = mix(color, min(baseColor * 1.22, vec3(1.0)), core * 0.72);
    color += mix(baseColor, color1, 0.55) * filament * 0.42;

    // Контур: гасим всё, что приходится на саму руку, оставляя ореол снаружи.
    float outside = 1.0 - smoothstep(0.30, 0.80, hand);

    float sourceAlpha = clamp(
            (halo * 0.22 + body * 0.38 + core * 0.34 + filament * 0.12)
                    * exposure * pulse * outside,
            0.0, 0.94
    );
    float frameScale = clamp(Params.w * 60.0, 0.0, 6.0);
    float alpha = 1.0 - pow(1.0 - sourceAlpha, frameScale);
    float lightBoost = 1.20 + core * 0.48 + filament * 0.20;

    finalColor = vec4(color * alpha * lightBoost, alpha);
}
