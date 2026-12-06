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
    int quality = int(SkyTexel.z + 0.5);

    vec3 color = texture(CloudSampler, uv).rgb;

    float stars = starGlow(direction, 280.0, 0.05, time) * 0.65;
    if (quality > 0) {
        stars += starGlow(direction * 1.8 + 5.0, 150.0, 0.03, time * 1.3) * 0.75;
    }
    color += vec3(0.86, 0.92, 1.0) * stars;

    color *= SkyParams.y;
    color = color / (1.0 + color * 0.85);
    color = pow(color, vec3(0.90)) + ditherRgb(gl_FragCoord.xy);
    finalColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
