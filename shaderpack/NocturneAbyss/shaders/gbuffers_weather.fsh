#version 330 compatibility

#include "lib/settings.glsl"
#include "lib/nocturne_bridge.glsl"
#include "lib/atmosphere.glsl"

uniform sampler2D gtexture;
uniform vec3 cameraPosition;
uniform int worldTime;
uniform int isEyeInWater;
uniform int heldItemId;
uniform int heldItemId2;
uniform float rainStrength;
uniform float thunderStrength;
uniform float playerMood;
uniform float frameTimeCounter;
uniform float blindness;

in vec2 texCoord;
in vec4 vertColor;
in vec3 viewPosOut;
in vec3 worldPosRel;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 fragColor;

void main() {
    vec4 tex = texture(gtexture, texCoord);
    if (tex.a < 0.12) discard;

    float dist = length(viewPosOut);
    float distFade = (1.0 - smoothstep(6.0, 20.0, dist)) * smoothstep(0.8, 2.4, dist);
    if (distFade < 0.01) discard;

    float dayFactor = getNocturneDayFactor(worldTime);
    float panic     = clamp(playerMood, 0.0, 1.0);
    float lightning = getNocturneLightning(thunderStrength, rainStrength, frameTimeCounter);

    float flashPower = getNocturneFlashlightPower(heldItemId, heldItemId2, panic, frameTimeCounter);
    float flashHand  = getNocturneFlashlightHand(heldItemId, heldItemId2);
    bool  flashDead  = isNocturneFlashlightDead(heldItemId, heldItemId2);
    float flarePower = getNocturneFlarePower(heldItemId, heldItemId2, frameTimeCounter);

    #if WEATHER_STYLE == 0
        vec3 baseTint = mix(vec3(0.032, 0.033, 0.035), vec3(0.14, 0.145, 0.15), dayFactor);
    #else
        vec3 baseTint = mix(vec3(0.022, 0.028, 0.038), vec3(0.11, 0.13, 0.16), dayFactor);
    #endif

    vec3 glint = vec3(0.0);
    if (flashPower > 0.01) {
        vec3 viewDir = normalize(viewPosOut);
        vec3 beamDir = normalize(vec3(-flashHand * 0.010, 0.004, -1.0));
        float inCone = smoothstep(0.84, 0.97, dot(viewDir, beamDir));
        float nearBoost = 1.0 - smoothstep(2.0, 15.0, dist);
        glint += getNocturneBeamColor(flashDead) * inCone * nearBoost * flashPower * 0.18;
    }
    if (flarePower > 0.01) {
        float nearFlare = 1.0 - smoothstep(1.0, 11.0, dist);
        glint += vec3(0.45, 0.06, 0.04) * nearFlare * flarePower;
    }

    vec3 streakColor = baseTint + vec3(0.14, 0.18, 0.24) * lightning + glint;
    float alpha = clamp(tex.a * 0.19 * distFade, 0.0, 0.24);

    fragColor = vec4(streakColor, alpha);
}
