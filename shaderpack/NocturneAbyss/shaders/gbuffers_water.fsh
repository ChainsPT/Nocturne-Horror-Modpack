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

    float w1 = sin(worldPos.x * 2.6 + frameTimeCounter * 1.8) * cos(worldPos.z * 2.4 - frameTimeCounter * 1.3);
    float w2 = sin((worldPos.x + worldPos.z) * 4.8 - frameTimeCounter * 2.5);
    vec3 n = normalize(viewNormal + vec3(w1 * 0.045, 0.0, w2 * 0.045));

    vec3 linAlbedo = pow(max(albedoSample.rgb, vec3(0.001)), vec3(2.2));
    linAlbedo = mix(linAlbedo, vec3(0.012, 0.022, 0.026), 0.65);

    float blockLight = clamp(lmCoord.x, 0.0, 1.0);
    float skyLight   = clamp(lmCoord.y, 0.0, 1.0);
    float skyCurve   = pow(skyLight, 1.75);
    float darkScale  = 1.0 / HORROR_DARKNESS;

    vec3 fogCol = getNocturneFogColor(dayFactor, rainStrength, panic, lightning, isEyeInWater);
    vec3 ambient = fogCol * 0.55 * skyCurve * darkScale + vec3(0.002, 0.003, 0.004);
    vec3 torch = vec3(1.85, 0.95, 0.36) * pow(blockLight, 2.45) * 1.35;

    float fresnel = pow(1.0 - max(dot(n, -viewDir), 0.0), 3.0);
    vec3 skyReflect = fogCol * (0.45 + 0.55 * fresnel) * skyCurve;

    vec3 flashLit = evalNocturneFlashlight(
        viewPosOut, viewDir, n, linAlbedo,
        flashPower, flashHand, flashDead, 0.85, 44.0
    );
    vec3 flareLit = evalNocturneFlareLight(
        viewPosOut, viewDir, n, linAlbedo,
        flarePower, 0.85, 36.0
    );

    vec3 color = linAlbedo * (ambient + torch) + skyReflect * 0.45 + flashLit + flareLit;

    float fogFactor = getNocturneFogFactor(dist, worldPos, dayFactor, rainStrength, panic, blindness, frameTimeCounter, isEyeInWater);
    color = mix(color, fogCol, fogFactor);

    float outAlpha = clamp(mix(albedoSample.a * 0.78, 1.0, max(fresnel * 0.55, fogFactor)), 0.30, 1.0);
    fragColor = vec4(max(color, vec3(0.0)), outAlpha);
}
