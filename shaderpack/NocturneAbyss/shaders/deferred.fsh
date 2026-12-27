#version 330 compatibility

#include "lib/settings.glsl"
#include "lib/nocturne_bridge.glsl"
#include "lib/atmosphere.glsl"

/*
const int colortex0Format = RGBA16F;
*/

uniform sampler2D colortex0;
uniform sampler2D colortex1;
uniform sampler2D colortex2;
uniform sampler2D depthtex0;

uniform mat4 gbufferProjectionInverse;
uniform mat4 gbufferModelViewInverse;

uniform vec3 shadowLightPosition;
uniform vec3 cameraPosition;

uniform int worldTime;
uniform int isEyeInWater;
uniform int heldItemId;
uniform int heldItemId2;

uniform float rainStrength;
uniform float thunderStrength;
uniform float wetness;
uniform float playerMood;
uniform float frameTimeCounter;
uniform float nightVision;
uniform float blindness;

in vec2 texCoord;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 fragColor;

vec3 screenToViewPos(vec2 uv, float depth) {
    vec3 ndc = vec3(uv, depth) * 2.0 - 1.0;
    vec4 viewPos = gbufferProjectionInverse * vec4(ndc, 1.0);
    return viewPos.xyz / viewPos.w;
}

void main() {
    vec4 albedoSample = texture(colortex0, texCoord);
    vec4 normalSample = texture(colortex1, texCoord);
    vec4 lightSample  = texture(colortex2, texCoord);
    float depth       = texture(depthtex0, texCoord).r;

    vec3 albedo = albedoSample.rgb;
    float matFlag = normalSample.a;

    float dayFactor = getNocturneDayFactor(worldTime);
    float panic     = clamp(playerMood, 0.0, 1.0);
    float lightning = getNocturneLightning(thunderStrength, rainStrength, frameTimeCounter);

    vec3 viewPos = screenToViewPos(texCoord, depth);
    vec3 viewDir = normalize(viewPos);
    vec3 worldDir = normalize((gbufferModelViewInverse * vec4(viewDir, 0.0)).xyz);

    // 1. Seamless procedural sky
    if (depth >= 0.9999 || matFlag < 0.10) {
        vec3 skyColor = evalNocturneSky(worldDir, dayFactor, rainStrength, panic, lightning, frameTimeCounter, isEyeInWater);
        float aboveHorizon = smoothstep(0.06, 0.25, clamp(worldDir.y, 0.0, 1.0));
        skyColor += albedo * aboveHorizon;
        fragColor = vec4(max(skyColor, vec3(0.0)), 1.0);
        return;
    }

    // Glowing monster eyes
    if (matFlag > 0.85) {
        vec3 eyeGlow = pow(max(albedo, vec3(0.001)), vec3(2.2)) * 2.4;
        fragColor = vec4(eyeGlow, 1.0);
        return;
    }

    float flashPower = getNocturneFlashlightPower(heldItemId, heldItemId2, panic, frameTimeCounter);
    float flashHand  = getNocturneFlashlightHand(heldItemId, heldItemId2);
    bool  flashDead  = isNocturneFlashlightDead(heldItemId, heldItemId2);
    float flarePower = getNocturneFlarePower(heldItemId, heldItemId2, frameTimeCounter);

    float dist = length(viewPos);
    vec3 worldPos = (gbufferModelViewInverse * vec4(viewPos, 1.0)).xyz + cameraPosition;

    bool isHand     = (matFlag > 0.15 && matFlag < 0.35);
    bool isParticle = (matFlag > 0.58 && matFlag < 0.72);

    vec3 viewNormal = normalize(normalSample.rgb * 2.0 - 1.0);
    float blockLight = lightSample.r;
    float skyLight   = lightSample.g;
    float ao         = mix(0.42, 1.0, lightSample.b);

    vec3 linAlbedo = pow(max(albedo, vec3(0.0001)), vec3(2.2));
    vec3 fogCol = getNocturneFogColor(dayFactor, rainStrength, panic, lightning, isEyeInWater);
    float fogFactor = getNocturneFogFactor(dist, worldPos, dayFactor, rainStrength, panic, blindness, frameTimeCounter, isEyeInWater);

    // 2. Particles
    if (isParticle) {
        float maxC = max(albedo.r, max(albedo.g, albedo.b));
        float minC = min(albedo.r, min(albedo.g, albedo.b));
        float sat = (maxC - minC) / max(maxC, 0.001);
        bool isWarmFlame = (albedo.r > 0.65 && sat > 0.35 && blockLight > 0.75);

        vec3 pColor;
        if (isWarmFlame) {
            pColor = linAlbedo * vec3(2.4, 1.5, 0.9);
        } else {
            vec3 softLight = max(fogCol * 0.90, vec3(0.018))
                + vec3(1.55, 0.85, 0.38) * pow(blockLight, 1.9) * 1.15;

            vec3 flashP = evalNocturneFlashlight(
                viewPos, viewDir, -viewDir, linAlbedo,
                flashPower, flashHand, flashDead, 0.05, 8.0
            ) * 0.55;
            vec3 flareP = evalNocturneFlareLight(
                viewPos, viewDir, -viewDir, linAlbedo,
                flarePower, 0.05, 8.0
            ) * 0.65;

            pColor = linAlbedo * softLight + flashP + flareP;
            pColor = mix(pColor, fogCol * 1.15, 0.30);
        }

        pColor = mix(pColor, fogCol, fogFactor);
        fragColor = vec4(max(pColor, vec3(0.0)), 1.0);
        return;
    }

    // 3. World & held hand lighting
    vec3 lightDir = normalize(shadowLightPosition);
    float ndl = max(dot(viewNormal, lightDir), 0.0);

    float skyCurve = pow(skyLight, 1.75);
    float darkScale = 1.0 / HORROR_DARKNESS;

    vec3 daySkyTint   = vec3(0.28, 0.30, 0.32) * mix(1.0, 0.50, OVERCAST_INTENSITY);
    vec3 nightSkyTint = vec3(0.014, 0.018, 0.025);
    vec3 skyAmb = mix(nightSkyTint, daySkyTint, dayFactor) * mix(1.0, 0.55, rainStrength);

    vec3 sunDirect = mix(vec3(0.025, 0.035, 0.055), vec3(0.30, 0.32, 0.34), dayFactor);
    sunDirect *= mix(1.0, 0.28, OVERCAST_INTENSITY) * (1.0 - rainStrength * 0.78);

    vec3 lightningLight = vec3(0.90, 1.08, 1.35) * lightning * skyCurve * (0.35 + 0.65 * ndl);

    vec3 caveAmbient = vec3(0.0024, 0.0028, 0.0036) * darkScale;
    if (nightVision > 0.01) {
        caveAmbient += vec3(0.12, 0.15, 0.13) * nightVision;
    }

    float torchFlicker = 0.94 + 0.06 * sin(frameTimeCounter * 6.5 + worldPos.x * 1.7 + worldPos.z * 1.3);
    float blCurve = pow(blockLight, 2.45);
    vec3 torchLight = vec3(1.85, 0.95, 0.36) * blCurve * 1.45 * torchFlicker;

    vec3 totalLight = caveAmbient
        + (skyAmb * (0.65 + 0.35 * ndl) + sunDirect * ndl) * skyCurve * darkScale
        + lightningLight
        + torchLight;

    if (isHand) {
        totalLight = max(totalLight, vec3(0.085, 0.092, 0.100));
        if (flashPower > 0.01) {
            vec3 bounceTint = flashDead ? vec3(0.32, 0.14, 0.04) : vec3(0.26, 0.24, 0.19);
            totalLight += bounceTint * flashPower;
        }
        if (flarePower > 0.01) {
            float isFlameTip = smoothstep(0.55, 0.90, albedo.r) * smoothstep(0.10, 0.60, albedo.g);
            vec3 casingBounce = vec3(1.10, 0.18, 0.12);
            vec3 flameEmissive = vec3(2.80, 1.45, 0.95);
            totalLight += mix(casingBounce, flameEmissive, isFlameTip) * flarePower;
        }
        fragColor = vec4(linAlbedo * totalLight, 1.0);
        return;
    }

    float gloss = wetness * skyCurve * 0.50 + 0.06;
    vec3 flashlightLit = evalNocturneFlashlight(
        viewPos, viewDir, viewNormal, linAlbedo,
        flashPower, flashHand, flashDead, gloss, 22.0
    );
    vec3 flareLit = evalNocturneFlareLight(
        viewPos, viewDir, viewNormal, linAlbedo,
        flarePower, gloss, 18.0
    );

    vec3 wetSpec = vec3(0.0);
    if (wetness > 0.05) {
        vec3 hSky = normalize(lightDir - viewDir);
        float s = pow(max(dot(viewNormal, hSky), 0.0), 26.0);
        wetSpec = (skyAmb * 1.3 + lightningLight * 0.65) * s * (wetness * skyCurve * 0.38);
    }

    vec3 color = (linAlbedo * totalLight * ao) + flashlightLit + flareLit + wetSpec;
    color = mix(color, fogCol, fogFactor);
    fragColor = vec4(max(color, vec3(0.0)), 1.0);
}
