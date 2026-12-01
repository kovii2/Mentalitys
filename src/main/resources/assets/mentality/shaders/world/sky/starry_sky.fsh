#version 330 core

in vec2 uv;
out vec4 finalColor;

uniform sampler2D DepthSampler;
uniform sampler2D CloudSampler;

#moj_import <mentality:blocks_common.glsl>
#moj_import <mentality:world_sky_common.glsl>

void main() {
    if (texture(DepthSampler, uv).r > 0.000001) {
        discard;
    }
    vec3 direction = skyDirection(uv);
    float time = SkyParams.x * SkyParams.z;
    vec4 cloud = texture(CloudSampler, uv);
    int quality = int(SkyTexel.z + 0.5);

    // starGlow — 27 итераций на вызов, поэтому Low рисует один слой (в 2 раза дешевле).
    float stars = starGlow(direction, 300.0, 0.06, time);
    if (quality > 0) {
        stars += starGlow(direction * 1.8 + 5.0, 160.0, 0.03, time * 1.3) * 1.3;
    }
    if (quality > 1) {
        stars += starGlow(direction * 2.6 - 3.0, 420.0, 0.02, time * 0.7) * 0.6;
    }
    vec3 color = cloud.rgb + vec3(0.90, 0.93, 1.0) * stars * (0.7 + 0.9 * cloud.a);
    color *= SkyParams.y;
    color = color / (1.0 + color * 0.8);
    color = pow(color, vec3(0.88)) + ditherRgb(gl_FragCoord.xy);
    finalColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
