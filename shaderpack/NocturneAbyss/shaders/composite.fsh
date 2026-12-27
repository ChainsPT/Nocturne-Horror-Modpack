#version 330 compatibility

#include "lib/settings.glsl"
#include "lib/nocturne_bridge.glsl"
#include "lib/atmosphere.glsl"

/*
const int colortex0Format = RGBA16F;
*/

uniform sampler2D colortex0;
uniform sampler2D depthtex0;

uniform mat4 gbufferProjectionInverse;

uniform int heldItemId;
uniform int heldItemId2;
uniform float rainStrength;
uniform float playerMood;
uniform float frameTimeCounter;

in vec2 texCoord;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 fragColor;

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
        float dist = (depth >= 0.9999) ? 26.0 : min(length(viewPos), 26.0);
        vec3 viewDir = normalize(viewPos);
        float mistStrength = (0.65 + 0.45 * rainStrength + 0.35 * panic) * FOG_DENSITY;

        if (flashPower > 0.001) {
            float flashHand = getNocturneFlashlightHand(heldItemId, heldItemId2);
            bool  flashDead = isNocturneFlashlightDead(heldItemId, heldItemId2);

            vec3 beamDir = normalize(vec3(-flashHand * 0.012, 0.002, -1.0));
            float coneDot = max(dot(viewDir, beamDir), 0.0);

            float scatterDepth = smoothstep(2.0, 22.0, dist);
            float softCone = pow(coneDot, 16.0) * 0.036 + pow(coneDot, 5.5) * 0.012;
            vec3 volTint = getNocturneBeamColor(flashDead) * 0.35;

            color += volTint * softCone * scatterDepth * flashPower * FLASHLIGHT_POWER * mistStrength;
        }

        if (flarePower > 0.001) {
            float flareDepth = smoothstep(1.5, 16.0, dist);
            color += vec3(0.050, 0.006, 0.004) * flareDepth * flarePower * mistStrength;
        }
    }
    #endif

    fragColor = vec4(max(color, vec3(0.0)), 1.0);
}
