#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform float RimRadius;
uniform float RimDepthSign;

in vec2 texCoord0;
out vec4 fragColor;

void main() {
    ivec2 size = textureSize(Sampler0, 0);
    ivec2 pixel = clamp(ivec2(texCoord0 * vec2(size)), ivec2(0), size - 1);
    vec4 body = texelFetch(Sampler0, pixel, 0);
    if (body.a > 0.0) {
        fragColor = body;
        return;
    }

    int radius = int(ceil(RimRadius));
    float depth = texelFetch(Sampler1, pixel, 0).r;
    vec4 rim = vec4(0.0);
    // The linearly filtered density target lets one tap reject four empty texels.
    // For occupied tiles, use a donor's exact color and depth to respect foreground geometry.
    for (int y = -radius; y <= radius; y += 2) {
        for (int x = -radius; x <= radius; x += 2) {
            ivec2 tile = ivec2(x, y);
            vec2 tileUV = (vec2(pixel + tile) + 1.0) / vec2(size);
            if (textureLod(Sampler0, tileUV, 0.0).a <= 0.0) continue;
            for (int j = 0; j < 2; ++j) {
                for (int i = 0; i < 2; ++i) {
                    ivec2 offset = tile + ivec2(i, j);
                    float distanceSquared = dot(vec2(offset), vec2(offset));
                    if (distanceSquared > RimRadius * RimRadius) continue;
                    ivec2 donor = clamp(pixel + offset, ivec2(0), size - 1);
                    vec4 density = texelFetch(Sampler0, donor, 0);
                    if (density.a <= 0.0) continue;
                    float donorDepth = texelFetch(Sampler1, donor, 0).r;
                    if ((donorDepth - depth) * RimDepthSign > 0.00000024) continue;
                    float fade = 1.0 - smoothstep(0.5, RimRadius + 1.0, sqrt(distanceSquared));
                    rim = max(rim, density * (0.80 * fade));
                }
            }
        }
    }
    fragColor = rim;
}
