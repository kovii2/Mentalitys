#version 150

#define mentality_Z_ZERO_TO_ONE 1
#moj_import <mentality:depth.glsl>

uniform sampler2D DepthSampler;

layout(std140) uniform PearlData {
    mat4 InvViewProj;
    vec4 CameraPos;
    vec4 Center;
    vec4 Color;
    vec4 Params;
};

in vec2 texCoord;
out vec4 fragColor;

void main() {
    float d = texture(DepthSampler, texCoord).r;
    if (d <= 0.000001 || d >= 0.999999) discard;
    vec4 ndc = vec4(texCoord * 2.0 - 1.0, mentalityDepthToNdc(d), 1.0);
    vec4 wp = InvViewProj * ndc;
    vec3 camRel = wp.xyz / wp.w;
    vec3 world = camRel + CameraPos.xyz;
    float radius = Center.w;
    float band = max(Params.x, 0.5);
    float fade = clamp(Params.y, 0.0, 1.0);
    float lineWidth = max(Params.z, 1.0);
    float fillAlpha = Params.w;
    float dist = length(world - Center.xyz);
    float delta = abs(dist - radius);
    if (delta > band * 1.5) discard;
    float wave = 1.0 - smoothstep(0.0, band, delta);
    wave = pow(wave, 1.4);
    vec3 dx = dFdx(world);
    vec3 dy = dFdy(world);
    vec3 N = normalize(cross(dx, dy));
    vec3 absN = abs(N);
    vec3 fractPos = fract(world);
    vec3 distToEdge = min(fractPos, 1.0 - fractPos);
    vec3 fw = max(fwidth(world), vec3(0.001));
    vec3 lines = 1.0 - clamp(distToEdge / (fw * lineWidth), 0.0, 1.0);
    float grid = 0.0;
    if (absN.y > 0.6) {
        grid = max(lines.x, lines.z);
    } else if (absN.x > 0.6) {
        grid = max(lines.y, lines.z);
    } else {
        grid = max(lines.x, lines.y);
    }
    float finalAlpha = (grid * 1.25 + fillAlpha * 0.12) * wave * fade * Color.a;
    if (finalAlpha <= 0.003) discard;
    vec3 finalColor = mix(Color.rgb, vec3(1.0), grid * 0.55);
    fragColor = vec4(finalColor * finalAlpha, finalAlpha);
}