#version 150

#define mentality_Z_ZERO_TO_ONE 1
#moj_import <mentality:depth.glsl>

uniform sampler2D DepthSampler;

layout(std140) uniform ScanData {
    mat4 InvViewProj;
    vec4 Center;
    vec4 OuterColor;
    vec4 MidColor;
    vec4 InnerColor;
    vec4 ScanlineColor;
    vec4 Params;
};

in vec2 texCoord;
out vec4 fragColor;

void main() {
    float d = texture(DepthSampler, texCoord).r;
    if (d <= 0.000001 || d >= 0.999999) discard;
    vec4 ndc = vec4(texCoord * 2.0 - 1.0, mentalityDepthToNdc(d), 1.0);
    vec4 wp = InvViewProj * ndc;
    vec3 world = wp.xyz / wp.w;

    float radius = Center.w;
    float band = max(Params.x, 0.5);
    float fade = clamp(Params.y, 0.0, 1.0);
    float t = Params.z;

    float dist = length(world - Center.xyz);
    float delta = dist - radius;
    float absD = abs(delta);

    float outer = 1.0 - smoothstep(0.0, band * 1.35, absD);
    float mid   = 1.0 - smoothstep(0.0, band * 0.75, absD);
    float inner = 1.0 - smoothstep(0.0, band * 0.28, absD);

    float line  = 1.0 - smoothstep(0.0, band * 0.12, abs(delta - band * 0.15));
    line = pow(line, 2.2);

    float shimmerWave = 0.85 + 0.15 * sin(world.y * 3.5 + t * 6.0 + dist * 0.08);
    float shimmer = mix(1.0, shimmerWave, clamp(Params.w, 0.0, 1.0));

    vec3 rgb = OuterColor.rgb * outer * OuterColor.a
             + MidColor.rgb   * mid   * MidColor.a
             + InnerColor.rgb * inner * InnerColor.a
             + ScanlineColor.rgb * line * ScanlineColor.a;

    float a = (outer * OuterColor.a + mid * MidColor.a + inner * InnerColor.a + line * ScanlineColor.a)
            * fade * shimmer;

    if (a <= 0.004) discard;
    fragColor = vec4(rgb, clamp(a, 0.0, 1.0));
}