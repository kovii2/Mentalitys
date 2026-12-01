#ifndef mentality_DEPTH_GLSL
#define mentality_DEPTH_GLSL

// В 1.21+ Blaze3D всегда использует [0, 1] clip-space глубину
float mentalityDepthToNdc(float depth) {
#if defined(mentality_Z_ZERO_TO_ONE) && !mentality_Z_ZERO_TO_ONE
    return depth * 2.0 - 1.0;
#else
    return depth;
#endif
}

float mentalityNdcToDepth(float depth) {
#if defined(mentality_Z_ZERO_TO_ONE) && !mentality_Z_ZERO_TO_ONE
    return depth * 0.5 + 0.5;
#else
    return depth;
#endif
}

#endif