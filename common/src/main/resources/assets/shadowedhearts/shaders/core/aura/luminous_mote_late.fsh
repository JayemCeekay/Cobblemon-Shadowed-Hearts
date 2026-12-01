#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform vec4 ColorModulator;
uniform vec2 ScreenSize;
uniform float SceneDepthSign;

in vec4 vertexColor;
in vec2 texCoord0;
out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
    if (color.a < 0.1) discard;

    // Iris retains opaque world depth at the pack's resolution through its final pass.
    if (SceneDepthSign != 0.0) {
        ivec2 extent = textureSize(Sampler1, 0);
        ivec2 pixel = clamp(ivec2(gl_FragCoord.xy / ScreenSize * vec2(extent)), ivec2(0), extent - 1);
        float sceneDepth = texelFetch(Sampler1, pixel, 0).r;
        if (SceneDepthSign * (gl_FragCoord.z - sceneDepth) > 0.00000012) discard;
    }

    color.rgb *= color.a;
    color.rgb *= 1.5;
    fragColor = color;
}
