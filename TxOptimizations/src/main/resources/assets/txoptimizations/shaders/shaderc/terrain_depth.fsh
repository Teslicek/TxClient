#version 330
#extension GL_ARB_separate_shader_objects : require
#extension GL_ARB_gpu_shader5 : require

uniform sampler2D Depth;

layout(location = 0) out float farthest;

const float NEAREST = 0.05 / NEAREST_BLOCKS;

void main() {
    vec2 texel = 1.0 / vec2(textureSize(Depth, 0));
    vec2 start = floor(gl_FragCoord.xy) * float(CELL);
    vec4 first = textureGather(Depth, (start + vec2(1.0, 1.0)) * texel, 0);
    vec4 second = textureGather(Depth, (start + vec2(3.0, 1.0)) * texel, 0);
    vec4 third = textureGather(Depth, (start + vec2(1.0, 3.0)) * texel, 0);
    vec4 fourth = textureGather(Depth, (start + vec2(3.0, 3.0)) * texel, 0);
    vec4 low = min(min(first, second), min(third, fourth));
    vec4 high = max(max(first, second), max(third, fourth));

    farthest = max(max(high.x, high.y), max(high.z, high.w)) > NEAREST ? 0.0 : min(min(low.x, low.y), min(low.z, low.w));
}
