#version 150

#define SHADOW_AURA_GUI_NOISE_LOOP
#moj_import <shadowedhearts:shadow_pokemon_aura_density.glsl>

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float AuraTime;
uniform float AuraNoiseScale;
uniform float AuraNoiseDepthScale = 1.0;
uniform float AuraMaskFalloff;

in vec4 vertexColor;
in vec2 texCoord0;
in vec3 worldPos;

out vec4 fragColor;

void main() {
    vec4 texColor = texture(Sampler0, texCoord0);
    if (texColor.a < 0.01) discard;

    fragColor = shadowPokemonAuraDensity(
            texColor,
            vertexColor * ColorModulator,
            vec3(worldPos.xy, worldPos.z * AuraNoiseDepthScale),
            AuraTime,
            AuraNoiseScale,
            AuraMaskFalloff
    );
}
