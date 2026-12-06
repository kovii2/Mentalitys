#version 330 core

in vec2 uv;
out vec4 fragColor;

uniform sampler2D DepthSampler;

layout(std140) uniform WinterFogUniforms {
    mat4 uInvProj;
    mat4 uInvView;
    vec4 uCamera;
    vec4 uScreen;
    vec4 uWeather;
    vec4 uFog;
};

void main() {
    float density = uFog.w;
    if (density <= 0.0005) {
        discard;
    }

    float depth = texture(DepthSampler, uv).r;
    bool isSky = depth >= 0.99999;
    float time = uScreen.z;
    float reach = uWeather.z;
    float amount;

    if (isSky) {
        amount = 1.0 - exp(-density * reach * 0.28);
    } else {
        float ndcZ = (uCamera.w > 0.5) ? depth : (depth * 2.0 - 1.0);
        vec4 clipPos = vec4(uv * 2.0 - 1.0, ndcZ, 1.0);
        vec4 viewPos = uInvProj * clipPos;
        viewPos /= viewPos.w;

        vec3 worldRel = (uInvView * vec4(viewPos.xyz, 0.0)).xyz;
        vec3 toSurface = worldRel;
        float distanceToSurface = length(toSurface);
        vec3 dir = distanceToSurface > 0.001 ? toSurface / distanceToSurface : vec3(0.0, 0.0, 1.0);

        float drift = sin(dot(dir, vec3(3.1, 2.7, 4.3)) + time * 0.35);
        float drift2 = sin(dot(dir, vec3(-2.3, 4.9, 1.9)) - time * 0.27);
        float puff = 0.80 + 0.14 * drift + 0.06 * drift2;

        float span = min(distanceToSurface, reach);
        amount = 1.0 - exp(-density * span * puff);
    }

    amount = clamp(amount, 0.0, 1.0);
    if (amount <= 0.003) {
        discard;
    }

    fragColor = vec4(uFog.rgb * amount, amount);
}
