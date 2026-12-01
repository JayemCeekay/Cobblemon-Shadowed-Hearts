// Shared density material used by the world and GUI Shadow Pokemon aura programs.
#moj_import <shadowedhearts:shadow_pokemon_aura_performance.glsl>

float shadowAuraHash31(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float shadowAuraNoise3(vec3 p, float periodZ) {
    vec3 i = floor(p), f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);
    vec3 upper = i + vec3(0, 0, 1);
#ifdef SHADOW_AURA_GUI_NOISE_LOOP
    i.z = mod(i.z, periodZ);
    upper.z = i.z + 1.0 < periodZ ? i.z + 1.0 : 0.0;
#endif
    float n000 = shadowAuraHash31(i + vec3(0, 0, 0));
    float n100 = shadowAuraHash31(i + vec3(1, 0, 0));
    float n010 = shadowAuraHash31(i + vec3(0, 1, 0));
    float n110 = shadowAuraHash31(i + vec3(1, 1, 0));
    float n001 = shadowAuraHash31(upper);
    float n101 = shadowAuraHash31(upper + vec3(1, 0, 0));
    float n011 = shadowAuraHash31(upper + vec3(0, 1, 0));
    float n111 = shadowAuraHash31(upper + vec3(1, 1, 0));
    float nx00 = mix(n000, n100, u.x);
    float nx10 = mix(n010, n110, u.x);
    float nx01 = mix(n001, n101, u.x);
    float nx11 = mix(n011, n111, u.x);
    float nxy0 = mix(nx00, nx10, u.y);
    float nxy1 = mix(nx01, nx11, u.y);
    return mix(nxy0, nxy1, u.z);
}

// Classic materials also use the ordinary, unbounded noise field.
#ifndef SHADOW_AURA_GUI_NOISE_LOOP
float shadowAuraNoise3(vec3 p) {
    return shadowAuraNoise3(p, 0.0);
}
#endif

float shadowAuraFbm3(vec3 p, float periodZ) {
#ifdef SHADOW_AURA_GUI_NOISE_LOOP
    // Integer temporal frequency keeps every octave on the same clock seam.
    const vec3 frequency = vec3(2.03, 2.03, 2.0);
#else
    const vec3 frequency = vec3(2.03);
#endif
    if (AuraPerformance > 0.5) {
        float a = 0.5, f = 0.0;
        for (int i = 0; i < 2; ++i) {
            f += a * shadowAuraNoise3(p, periodZ);
            p = p * frequency + vec3(29.1, 43.7, 17.9);
            periodZ *= 2.0;
            a *= 0.5;
        }
        // Keep the four-octave amplitude sum (.9375), so less detail does not
        // unintentionally weaken the authored coverage/breakup thresholds.
        return f * 1.25;
    }
    float a = 0.5, f = 0.0;
    for (int i = 0; i < 4; ++i) {
        f += a * shadowAuraNoise3(p, periodZ);
        p = p * frequency + vec3(29.1, 43.7, 17.9);
        periodZ *= 2.0;
        a *= 0.5;
    }
    return f;
}

vec4 shadowPokemonAuraDensity(
        vec4 texColor,
        vec4 particleColor,
        vec3 samplePosition,
        float gameTime,
        float noiseScale,
        float maskFalloff
) {
    float mask = texColor.a;
    // Meet the fragment shell's 0.01 discard continuously instead of jumping
    // from zero to a visible density skirt at the first surviving texel.
    float maskGate = smoothstep(0.01, 0.10, mask);
    float falloff = exp(-maskFalloff * (1.0 - mask) * (1.0 - mask)) * maskGate;

    float densityStrength = particleColor.a;
    float broadWeight = clamp(particleColor.r, 0.0, 1.0);
    float sparkWeight = clamp(particleColor.g, 0.0, 1.0);
    float wispWeight = clamp(particleColor.b, 0.0, 1.0);

    // Number of lattice cells travelled per 1200 ticks by the body, warp and fine fields.
    const vec3 travel = vec3(0.052, 0.036, 0.13) * 1200.0;
#ifdef SHADOW_AURA_GUI_NOISE_LOOP
    const vec3 periods = floor(travel + 0.5);
    vec3 noiseTime = gameTime * periods;
#else
    const vec3 periods = vec3(0.0);
    vec3 noiseTime = (gameTime * 1200.0) * vec3(0.052, 0.036, 0.13);
#endif
    vec3 noisePosition = samplePosition * noiseScale;
    vec2 noiseUV = noisePosition.xz * 0.75 + noisePosition.yy * vec2(0.20, 0.48);
    vec3 p = vec3(noiseUV * 3.2, noiseTime.x);
    float warp = shadowAuraFbm3(vec3(noiseUV * 2.4, noiseTime.y), periods.y);
    p.xy += (warp - 0.5) * 0.72;
    float n = shadowAuraFbm3(p, periods.x);
    float shaped = pow(clamp((n - 0.13) / 0.87, 0.0, 1.0), 1.38);
    float fine = shadowAuraNoise3(vec3(noiseUV * 12.0, noiseTime.z), periods.z) * 0.20;
    float breakup = smoothstep(0.18, 0.68, shaped + fine);

    float broadNoise = mix(0.48, 1.08, shaped + fine);
    float wispNoise = mix(0.28, 1.46, shaped + fine);
    float sparkNoise = mix(0.38, 1.22, shaped + fine);

    float coverageBase = falloff * densityStrength;
    float broadDensity = coverageBase * broadWeight * broadNoise * mix(0.56, 1.0, breakup);
    float wispDensity = coverageBase * wispWeight * wispNoise * smoothstep(0.14, 0.66, shaped + fine);
    float sparkDensity = falloff * falloff * densityStrength * sparkWeight * sparkNoise * breakup;
    float coverage = coverageBase * clamp(broadWeight * 0.76 + wispWeight * 0.86 + sparkWeight * 0.42, 0.0, 1.15);

    return vec4(broadDensity, sparkDensity, wispDensity, coverage);
}
