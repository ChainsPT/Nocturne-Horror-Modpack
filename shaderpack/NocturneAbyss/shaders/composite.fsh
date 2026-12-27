#version 330 compatibility

#include "lib/settings.glsl"
#include "lib/nocturne_bridge.glsl"
#include "lib/atmosphere.glsl"

/*
const int colortex0Format = RGBA16F;
const int colortex3Format = RGBA16F;
const int colortex4Format = RGBA16F;
*/

uniform sampler2D colortex0;
uniform sampler2D depthtex0;

uniform mat4 gbufferProjectionInverse;
uniform mat4 gbufferModelViewInverse;
uniform vec3 cameraPosition;

uniform int heldItemId;
uniform int heldItemId2;
uniform float rainStrength;
uniform float playerMood;
uniform float frameTimeCounter;

in vec2 texCoord;

/* RENDERTARGETS: 0,3 */
layout(location = 0) out vec4 fragColor;
layout(location = 1) out vec4 bloomOut;

vec3 screenToViewPos(vec2 uv, float depth) {
    vec3 ndc = vec3(uv, depth) * 2.0 - 1.0;
    vec4 viewPos = gbufferProjectionInverse * vec4(ndc, 1.0);
    return viewPos.xyz / viewPos.w;
}

void main() {
    vec3 color = texture(colortex0, texCoord).rgb;

    float panic = clamp(playerMood, 0.0, 1.0);
    float flashPower = getNocturneFlashlightPower(heldItemId, heldItemId2, panic, frameTimeCounter);
    float flarePower = getNocturneFlarePower(heldItemId, heldItemId2, frameTimeCounter);

    #ifdef VOLUMETRIC_BEAM
    if (flashPower > 0.001 || flarePower > 0.001) {
        float depth = texture(depthtex0, texCoord).r;
        vec3 viewPos = screenToViewPos(texCoord, depth);
        float maxDist = (depth >= 0.9999) ? 24.0 : min(length(viewPos), 24.0);
        vec3 viewDir = normalize(viewPos);
        float mistStrength = (0.62 + 0.48 * rainStrength + 0.35 * panic) * FOG_DENSITY;

        // 6-step depth-aware volumetric raymarch through drifting Silent Hill fog
        if (flashPower > 0.001 && maxDist > 1.8) {
            float flashHand = getNocturneFlashlightHand(heldItemId, heldItemId2);
            bool  flashDead = isNocturneFlashlightDead(heldItemId, heldItemId2);
            vec3 flashOrigin = vec3(flashHand * 0.20, -0.15, -0.06);
            vec3 beamDir = normalize(vec3(-flashHand * 0.010, 0.003, -1.0));

            float jitter = nocturneHash12(gl_FragCoord.xy + fract(frameTimeCounter * 12.0) * 37.0);
            float volAccum = 0.0;
            float ashAccum = 0.0;

            for (int i = 0; i < 6; i++) {
                float frac = (float(i) + jitter) / 6.0;
                float marchDist = mix(1.6, maxDist, frac);
                vec3 sampleView = viewDir * marchDist;
                vec3 fromFlash = sampleView - flashOrigin;
                float fDist = length(fromFlash);
                float cosT = dot(fromFlash / max(fDist, 0.001), beamDir);

                float cone = smoothstep(0.84, 0.985, cosT);
                if (cone > 0.001) {
                    vec3 sampleWorld = (gbufferModelViewInverse * vec4(sampleView, 1.0)).xyz + cameraPosition;
                    float fogSwirl = 0.65 + 0.35 * sin(sampleWorld.x * 0.28 + frameTimeCounter * 0.45)
                                                 * cos(sampleWorld.z * 0.28 - frameTimeCounter * 0.35);
                    float stepAtten = (1.0 - marchDist / 26.0) / (1.0 + 0.045 * marchDist);
                    volAccum += cone * fogSwirl * stepAtten;

                    #ifdef ASH_MOTES
                    // Subtle floating Silent Hill ash specks catching the light beam
                    vec3 cell = floor((sampleWorld + vec3(frameTimeCounter * 0.12, frameTimeCounter * 0.28, -frameTimeCounter * 0.08)) * 3.8);
                    float speck = step(0.992, nocturneHash13(cell));
                    ashAccum += speck * cone * stepAtten * 0.45;
                    #endif
                }
            }

            vec3 volTint = getNocturneBeamColor(flashDead) * 0.32;
            float stepScale = (maxDist - 1.6) / 24.0;
            color += volTint * (volAccum * 0.0115 + ashAccum * 0.08) * stepScale * flashPower * FLASHLIGHT_POWER * mistStrength;
        }

        if (flarePower > 0.001) {
            float flareDepth = smoothstep(1.2, 16.0, maxDist);
            color += vec3(0.055, 0.006, 0.004) * flareDepth * flarePower * mistStrength;
        }
    }
    #endif

    // Soft-knee HDR bright-pass extraction for silky cinematic Bloom (lanterns, soul fire, flares, glowing eyes)
    float luma = dot(color, vec3(0.2126, 0.7152, 0.0722));
    float threshold = 0.78;
    float soft = clamp((luma - threshold + 0.25) / 0.50, 0.0, 1.0);
    float contrib = max(luma - threshold, 0.0) + soft * soft * 0.12;
    vec3 bright = (luma > 0.001) ? color * (contrib / luma) : vec3(0.0);
    // Clamp extreme fireflies so bloom stays velvety smooth
    bright = min(bright, vec3(3.5));

    fragColor = vec4(max(color, vec3(0.0)), 1.0);
    bloomOut  = vec4(max(bright, vec3(0.0)), 1.0);
}
