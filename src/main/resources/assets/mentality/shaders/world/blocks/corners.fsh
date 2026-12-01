#version 330 core

in vec2 uv;
in vec3 localPos;

out vec4 finalColor;

layout(std140) uniform BlockHighLightStyle {
    vec4 Tint;
    vec4 Params;
    vec4 BoxMin;
    vec4 BoxMax;
};

void main() {
    if (!gl_FrontFacing) {
        discard;
    }

    int mode = int(Params.x + 0.5);
    float time = Params.z;
    float intensity = Params.w;
    bool isMultiBox = BoxMin.w < 0.0;
    vec3 boxSpan = max(BoxMax.xyz - BoxMin.xyz, vec3(0.001));
    vec3 p = clamp((localPos - BoxMin.xyz) / boxSpan, 0.0, 1.0);

    if (isMultiBox) {
        p.y = fract(p.y * 2.0);
    }

    vec3 dX = dFdx(localPos);
    vec3 dY = dFdy(localPos);
    vec3 norm = normalize(cross(dX, dY));
    vec3 absN = abs(norm);
    vec2 faceUv;
    if (absN.x > absN.y && absN.x > absN.z) {
        faceUv = p.zy;
    } else if (absN.y > absN.x && absN.y > absN.z) {
        faceUv = p.xz;
    } else {
        faceUv = p.xy;
    }

    vec2 d = min(faceUv, 1.0 - faceUv);
    vec3 finalRgb = vec3(0.0);
    float finalAlpha = 0.0;
    float baseFill = 0.35 * intensity;
    if (mode == 0) {
        float cornerSize = 0.28;
        float cornerDist = d.x + d.y;
        float tri = smoothstep(cornerSize + 0.005, cornerSize - 0.005, cornerDist);
        float diagBorder = smoothstep(0.020, 0.0, abs(cornerDist - cornerSize));
        float outerEdges = smoothstep(0.018, 0.0, min(d.x, d.y)) * smoothstep(cornerSize + 0.01, cornerSize, cornerDist);
        float tip = pow(clamp(1.0 - (cornerDist / cornerSize), 0.0, 1.0), 2.2);
        float whiteTip = smoothstep(0.09, 0.0, length(d));
        vec3 cColor = mix(Tint.rgb, vec3(1.0), tip * 0.7 + whiteTip * 0.95);
        float cAlpha = tri * 0.65 + diagBorder * 1.6 + outerEdges * 1.35;
        float aura = exp(-max(0.0, cornerDist - cornerSize) * 7.5) * 0.45;
        finalRgb = Tint.rgb * (baseFill + aura) + cColor * cAlpha * intensity * 1.3;
        finalAlpha = clamp((baseFill * 1.1 + aura * 0.5 + cAlpha * 0.95) * Tint.a, 0.0, 1.0);
    }
    else if (mode == 1) {
        float edgeDist = min(d.x, d.y);
        float cornerDist = length(d);
        float edgeGlow = exp(-edgeDist * 11.0);
        float cornerGlow = exp(-cornerDist * 4.8);
        float whiteTip = exp(-cornerDist * 14.0);
        float pulse = 0.95 + 0.05 * sin(time * 2.5);
        float totalGlow = (edgeGlow * 0.75 + cornerGlow * 0.65) * pulse * intensity;
        vec3 glowColor = mix(Tint.rgb, vec3(1.0), whiteTip * 0.85);
        finalRgb = Tint.rgb * baseFill + glowColor * (totalGlow + whiteTip * 0.5);
        finalAlpha = clamp((baseFill * 1.05 + totalGlow * 0.85 + whiteTip * 0.4) * Tint.a, 0.0, 1.0);
    }
    else {
        float armLen = 0.28;
        float armWidth = 0.022;
        float distToArmX = length(vec2(max(0.0, d.x - armLen), d.y));
        float distToArmY = length(vec2(d.x, max(0.0, d.y - armLen)));
        float distToBracket = min(distToArmX, distToArmY);
        float bracketLine = smoothstep(armWidth, 0.0, distToBracket);
        float core = smoothstep(armWidth * 0.4, 0.0, distToBracket);
        float halo = exp(-distToBracket * 13.5) * 0.75;
        vec3 bracketColor = mix(Tint.rgb, vec3(1.0), core * 0.95);
        float bracketGlow = (bracketLine * 1.5 + core * 0.7 + halo) * intensity * 1.2;
        finalRgb = Tint.rgb * baseFill + bracketColor * bracketGlow;
        finalAlpha = clamp((baseFill * 1.05 + bracketGlow * 0.85) * Tint.a, 0.0, 1.0);
    }

    finalColor = vec4(clamp(finalRgb, 0.0, 1.0), clamp(finalAlpha, 0.0, 1.0));
}