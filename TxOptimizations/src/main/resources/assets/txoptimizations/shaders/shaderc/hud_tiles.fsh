#version 330
#extension GL_ARB_separate_shader_objects : require
#extension GL_ARB_gpu_shader5 : require

uniform sampler2D Hud;

layout(location = 0) out vec4 fragColor;

const int TILE = 16;

void main() {
    ivec2 size = textureSize(Hud, 0);
    vec2 texel = 1.0 / vec2(size);
    ivec2 start = ivec2(gl_FragCoord.xy) * TILE;
    ivec2 end = min(start + TILE, size);

    for (int y = start.y; y < end.y; y += 2) {
        for (int x = start.x; x < end.x; x += 2) {
            if (any(notEqual(textureGather(Hud, vec2(x + 1, y + 1) * texel, 3), vec4(0.0)))) {
                fragColor = vec4(1.0);
                return;
            }
        }
    }

    fragColor = vec4(0.0);
}
