#version 330 compatibility

#include "lib/settings.glsl"
#include "lib/nocturne_bridge.glsl"
#include "lib/atmosphere.glsl"

uniform sampler2D gtexture;
uniform vec3 shadowLightPosition;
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
in vec2 lmCoord;
in vec4 vertColor;
in vec3 viewNormal;
in vec3 viewPosOut;
in vec3 worldPosRel;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 fragColor;

void main() {
    vec4 albedoSample = texture(gtexture, texCoord) * vertColor;
    if (albedoSample.a < 0.05) discard;

    float dayFactor = getNocturneDayFactor(worldTime);
    float panic     = clamp(playerMood, 0.0, 1.0);
    float lightning = getNocturneLightning(thunderStrength, rainStrength, frameTimeCounter);

    float flashPower = getNocturneFlashlightPower(heldItemId, heldItemId2, panic, frameTimeCounter);
    float flashHand  = getNocturneFlashlightHand(heldItemId, heldItemId2);
    bool  flashDead  = isNocturneFlashlightDead(heldItemId, heldItemId2);
    float flarePower = getNocturneFlarePower(heldItemId, heldItemId2, frameTimeCounter);

    vec3 worldPos = worldPosRel + cameraPosition;
    float dist = length(viewPosOut);
    vec3 viewDir = normalize(viewPosOut);

    // 3-octave animated dark lake ripples (intensify slightly during storms)
    float stormAmp = 1.0 + rainStrength * 0.65;
    float w1 = sin(worldPos.x * 2.4 + frameTimeCounter * 1.7) * cos(worldPos.z * 2.2 - frameTimeCounter * 1.3);
    float w2 = sin((worldPos.x + worldPos.z) * 4.9 - frameTimeCounter * 2.6);
    float w3 = cos((worldPos.x * 1.3 - worldPos.z * 1.7) * 7.2 + frameTimeCounter * 3.4);
    vec3 n = normalize(viewNormal + vec3((w1 * 0.042 + w2 * 0.022) * stormAmp, 0.0, (w2 * 0.036 + w3 * 0.020) * stormAmp));

    vec3 linAlbedo = pow(max(albedoSample.rgb, vec3(0.001)), vec3(2.2));
    linAlbedo = mix(linAlbedo, vec3(0.009, 0.018, 0.022), 0.72);

    float blockLight = clamp(lmCoord.x, 0.0, 1.0);
    float skyLight   = clamp(lmCoord.y, 0.0, 1.0);
    float skyCurve   = pow(skyLight, 1.75);
    float darkScale  = 1.0 / HORROR_DARKNESS;

    vec3 fogCol = getNocturneFogColor(dayFactor, rainStrength, panic, lightning, isEyeInWater);
    vec3 ambient = fogCol * 0.52 * skyCurve * darkScale + vec3(0.002, 0.003, 0.004);
    vec3 torch = vec3(2.05, 1.00, 0.38) * pow(blockLight, 2.35) * 1.45;

    // Schlick Fresnel reflection of brooding overcast sky & lightning flashes
    float ndv = max(dot(n, -viewDir), 0.0);
    float fresnel = 0.04 + 0.96 * pow(1.0 - ndv, 4.0);
    vec3 skyReflect = (fogCol * 1.15 + vec3(0.32, 0.42, 0.55) * lightning * 0.85) * fresnel * skyCurve;

    vec3 flashLit = evalNocturneFlashlight(
        viewPosOut, viewDir, n, linAlbedo,
        flashPower, flashHand, flashDead, 1.10, 56.0
    );
    vec3 flareLit = evalNocturneFlareLight(
        viewPosOut, viewDir, n, linAlbedo,
        flarePower, 1.05, 42.0
    );

    vec3 color = linAlbedo * (ambient + torch) + skyReflect * 0.65 + flashLit + flareLit;

    float fogFactor = getNocturneFogFactor(dist, worldPos, dayFactor, rainStrength, panic, blindness, frameTimeCounter, isEyeInWater);
    color = mix(color, fogCol, fogFactor);

    float outAlpha = clamp(mix(albedoSample.a * 0.80, 1.0, max(fresnel * 0.65, fogFactor)), 0.34, 1.0);
    fragColor = vec4(max(color, vec3(0.0)), outAlpha);
}
