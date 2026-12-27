#version 330 compatibility

#include "lib/settings.glsl"
#include "lib/nocturne_bridge.glsl"

uniform sampler2D colortex0;
uniform sampler2D colortex3;
uniform float viewWidth;
uniform float viewHeight;
uniform float playerMood;
uniform float frameTimeCounter;

in vec2 texCoord;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 fragColor;

vec3 acesToneMap(vec3 x) {
    const float a = 2.51;
    const float b = 0.03;
    const float c = 2.43;
    const float d = 0.59;
    const float e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

void main() {
    float panic = clamp(playerMood, 0.0, 1.0);
    vec2 texel = vec2(1.0 / max(viewWidth, 1.0), 1.0 / max(viewHeight, 1.0));
    vec2 uv = texCoord;
    vec2 centered = uv - 0.5;
    float edgeDist = length(centered);

    // 1. Amnesia Sanity Edge Warp & Chromatic Aberration
    #ifdef SANITY_DISTORTION
    float sanityStress = smoothstep(0.30, 1.0, panic);
    if (sanityStress > 0.001) {
        float edgeMask = smoothstep(0.12, 0.70, edgeDist);
        vec2 wave = vec2(
            sin(uv.y * 11.0 + frameTimeCounter * 2.4),
            cos(uv.x * 9.5 - frameTimeCounter * 2.1)
        ) * (0.0032 * sanityStress * edgeMask);
        float breathe = sin(frameTimeCounter * 1.9) * 0.008 * sanityStress;
        uv = clamp(uv + wave - centered * breathe, vec2(0.002), vec2(0.998));
        centered = uv - 0.5;
        edgeDist = length(centered);
    }

    float caAmount = (0.0004 + panic * panic * 0.0048) * smoothstep(0.18, 0.72, edgeDist);
    vec2 caOffset = centered * caAmount;
    vec3 col;
    col.r = texture(colortex0, clamp(uv + caOffset, vec2(0.001), vec2(0.999))).r;
    col.g = texture(colortex0, uv).g;
    col.b = texture(colortex0, clamp(uv - caOffset, vec2(0.001), vec2(0.999))).b;
    #else
    vec3 col = texture(colortex0, uv).rgb;
    #endif

    // 2. Texture Clarity Sharpening (keeps wet stone, rust, and wood razor sharp)
    if (SHARPEN_STRENGTH > 0.01) {
        vec3 n1 = texture(colortex0, uv + vec2(texel.x, 0.0)).rgb;
        vec3 n2 = texture(colortex0, uv - vec2(texel.x, 0.0)).rgb;
        vec3 n3 = texture(colortex0, uv + vec2(0.0, texel.y)).rgb;
        vec3 n4 = texture(colortex0, uv - vec2(0.0, texel.y)).rgb;
        vec3 blur = (n1 + n2 + n3 + n4) * 0.25;
        col = max(col + (col - blur) * SHARPEN_STRENGTH, vec3(0.0));
    }

    // 3. Cinema Atmospheric Bloom Halation (lanterns, soul fire, flares, glowing eyes)
    if (BLOOM_STRENGTH > 0.01) {
        vec3 bloom = texture(colortex3, uv).rgb;
        col += bloom * (0.42 * BLOOM_STRENGTH);
    }

    // 4. Exposure & ACES Filmic Tone Mapping
    col *= 1.14;
    col = acesToneMap(col);

    // 5. Silent Hill x Amnesia Cinematic Color Grade
    float luma = dot(col, vec3(0.2126, 0.7152, 0.0722));
    float desat = mix(0.30, 0.56, panic);
    col = mix(col, vec3(luma), desat);

    vec3 shadowTint    = vec3(0.90, 0.95, 0.97);
    vec3 highlightTint = vec3(1.05, 1.00, 0.92);
    col *= mix(shadowTint, highlightTint, smoothstep(0.05, 0.55, luma));

    #ifdef OTHERWORLD_SHIFT
    float ow = smoothstep(0.60, 1.0, panic);
    vec3 rustGrade = vec3(1.09, 0.89, 0.78);
    col *= mix(vec3(1.0), rustGrade, ow * 0.58);
    #endif

    col = pow(max(col, vec3(0.0)), vec3(1.0 / 2.2));
    col = mix(col, col * col * (3.0 - 2.0 * col), 0.14);

    // 6. Reactive Heartbeat & Tunnel-Vision Vignette
    float baseVig = smoothstep(0.30, 0.92, edgeDist) * 0.42;
    #ifdef SANITY_DISTORTION
    float bpm = mix(1.10, 2.35, panic);
    float hbPhase = fract(frameTimeCounter * bpm);
    float heartbeat = exp(-pow((hbPhase - 0.14) * 14.0, 2.0))
                    + 0.65 * exp(-pow((hbPhase - 0.29) * 16.0, 2.0));
    float panicVig = smoothstep(0.16, 0.78, edgeDist) * panic * (0.50 + 0.20 * heartbeat);
    float vig = clamp(baseVig + panicVig, 0.0, 0.94);

    vec3 vigColor = mix(vec3(0.0), vec3(0.055, 0.005, 0.004), smoothstep(0.62, 1.0, panic) * heartbeat);
    col = mix(col, vigColor, vig);
    #else
    col *= (1.0 - baseVig);
    #endif

    // 7. 35mm Analog Film Grain
    if (FILM_GRAIN > 0.01) {
        float grain = nocturneHash12(gl_FragCoord.xy + fract(frameTimeCounter * 48.0) * 100.0) - 0.5;
        float grainAmp = (0.022 + panic * 0.045) * FILM_GRAIN;
        col += vec3(grain * grainAmp);
    }

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
