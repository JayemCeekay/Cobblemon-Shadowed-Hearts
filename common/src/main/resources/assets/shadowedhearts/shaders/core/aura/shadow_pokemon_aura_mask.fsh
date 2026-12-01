#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform float FogStart;
uniform float FogEnd;
uniform float HazeGui;
uniform float HazeStrength;
uniform float HazeTime;
uniform float HazeDepthSign;
uniform float HazeDepthFootprint;

in vec3 modelPosition;
in float vertexDistance;
in float vertexAlpha;
in vec2 texCoord0;
out vec4 fragColor;

float hash(vec2 p) {
    p = mod(p, 8.0);
    vec3 h = fract(p.xyx * vec3(0.1031, 0.1030, 0.0973));
    h += dot(h, h.yzx + 33.33);
    return fract((h.x + h.y) * h.z);
}

float noise(vec2 p) {
    vec2 cell = floor(p);
    vec2 f = fract(p);
    vec2 w = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(cell), hash(cell + vec2(1, 0)), w.x),
               mix(hash(cell + vec2(0, 1)), hash(cell + vec2(1, 1)), w.x), w.y);
}

void main() {
    // The scene depth was sampled at a slightly different location when reduced to aura resolution.
    float depthBias = min(HazeDepthFootprint * fwidth(gl_FragCoord.z), 0.002) + 0.00000024;
    gl_FragDepth = clamp(gl_FragCoord.z - HazeDepthSign * depthBias, 0.0, 1.0);
    float alpha = texture(Sampler0, texCoord0).a * vertexAlpha;
    if (alpha < 0.1) discard;
    float fog = HazeGui > 0.5 ? 1.0 : linear_fog_fade(vertexDistance, FogStart, FogEnd);
    float strength = alpha * HazeStrength * fog;
    if (strength < 0.001) discard;

    vec3 p = modelPosition;
    vec2 flow = vec2(p.x + 0.48 * p.z, p.y + 0.31 * p.z);
    // Both fields travel a whole number of tiles per animation-clock cycle.
    float cycle = HazeTime / 1200.0;
    float billow = noise(flow * 1.15 + vec2(8.0, 32.0) * cycle);
    vec2 detail = vec2(p.z - 0.32 * p.x, p.y + 0.63 * p.x);
    float curl = noise(detail * 2.1 + vec2(billow, -billow) + vec2(-8.0, 48.0) * cycle);
    float haze = smoothstep(0.22, 0.82, 0.67 * billow + 0.33 * curl);
    // Every visible body sample gets the base haze. Noise adds moving smoke above it.
    vec4 bodyDensity = vec4(0.30, 0.0, 0.045, 0.38);
    vec4 billowDetail = vec4(0.07, 0.0, 0.05, 0.0);
    // During send-out and recall, let the base cross the composite's visibility cutoff together.
    float detailFade = smoothstep(0.15, 0.35, strength);
    fragColor = strength * (bodyDensity + (detailFade * haze) * billowDetail);
}
