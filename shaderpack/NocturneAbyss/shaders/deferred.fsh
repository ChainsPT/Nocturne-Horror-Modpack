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

uniform float viewWidth;
uniform float viewHeight;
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

// Fast 8-tap rotated screen-space contact ambient occlusion (grounding every ruin corner & stone seam)
float computeNocturneSSAO(vec2 uv, vec3 viewPos, vec3 viewNormal, float dist) {
    #ifndef SSAO_ENABLED
    return 1.0;
    #else
    if (dist > 34.0 || dist < 0.35) {
        return 1.0;
    }

    float aspect = viewWidth / max(viewHeight, 1.0);
    float screenRadius = clamp(0.028 / max(dist * 0.22, 0.35), 0.004, 0.036);
    float randAngle = nocturneHash12(gl_FragCoord.xy) * 6.2831853;
    float cA = cos(randAngle);
    float sA = sin(randAngle);
    mat2 rot = mat2(cA, -sA, sA, cA);

    const vec2 KERNEL[8] = vec2[8](
        vec2( 0.35,  0.15), vec2(-0.30,  0.32),
        vec2(-0.42, -0.18), vec2( 0.18, -0.45),
        vec2( 0.72,  0.42), vec2(-0.62,  0.65),
        vec2(-0.78, -0.35), vec2( 0.45, -0.78)
    );

    float occ = 0.0;
    for (int i = 0; i < 8; i++) {
        vec2 off = rot * KERNEL[i] * screenRadius;
        off.x /= aspect;
        vec2 sampleUV = uv + off;
        if (sampleUV.x < 0.002 || sampleUV.x > 0.998 || sampleUV.y < 0.002 || sampleUV.y > 0.998) {
            continue;
        }
        float sDepth = texture(depthtex0, sampleUV).r;
        if (sDepth >= 0.9999) {
            continue;
        }
        vec3 sPos = screenToViewPos(sampleUV, sDepth);
        vec3 diff = sPos - viewPos;
        float dLen = length(diff);
        if (dLen > 0.02 && dLen < 1.35) {
            float ndot = dot(viewNormal, diff / dLen);
            float rangeFalloff = 1.0 - smoothstep(0.15, 1.35, dLen);
            occ += max(ndot - 0.12, 0.0) * rangeFalloff;
        }
    }

    float fade = 1.0 - smoothstep(22.0, 34.0, dist);
    return clamp(1.0 - (occ / 8.0) * 1.65 * fade, 0.28, 1.0);
    #endif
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

    // 1. Seamless procedural overcast sky
    if (depth >= 0.9999 || matFlag < 0.10) {
        vec3 skyColor = evalNocturneSky(worldDir, dayFactor, rainStrength, panic, lightning, frameTimeCounter, isEyeInWater);
        float aboveHorizon = smoothstep(0.06, 0.25, clamp(worldDir.y, 0.0, 1.0));
        skyColor += albedo * aboveHorizon;
        fragColor = vec4(max(skyColor, vec3(0.0)), 1.0);
        return;
    }

    // 2. Glowing monster eyes (spidereyes) — pierces fog & triggers bloom!
    if (matFlag > 0.85) {
        vec3 eyeGlow = pow(max(albedo, vec3(0.001)), vec3(2.2)) * 3.8;
        fragColor = vec4(eyeGlow, 1.0);
        return;
    }

    float flashPower = getNocturneFlashlightPower(heldItemId, heldItemId2, panic, frameTimeCounter);
    float flashHand  = getNocturneFlashlightHand(heldItemId, heldItemId2);
    bool  flashDead  = isNocturneFlashlightDead(heldItemId, heldItemId2);
    float flarePower = getNocturneFlarePower(heldItemId, heldItemId2, frameTimeCounter);

    float dist = length(viewPos);
    vec3 worldPos = (gbufferModelViewInverse * vec4(viewPos, 1.0)).xyz + cameraPosition;

    bool isHand     = (matFlag > 0.15 && matFlag < 0.32);
    bool isEntity   = (matFlag >= 0.34 && matFlag <= 0.45);
    bool isParticle = (matFlag > 0.58 && matFlag < 0.72);
    bool isEmissive = (matFlag >= 0.73 && matFlag <= 0.83);

    vec3 viewNormal = normalize(normalSample.rgb * 2.0 - 1.0);
    float blockLight = lightSample.r;
    float skyLight   = lightSample.g;
    float vanillaAO  = mix(0.42, 1.0, lightSample.b);
    float extraData  = lightSample.a;

    vec3 linAlbedo = pow(max(albedo, vec3(0.0001)), vec3(2.2));
    vec3 fogCol = getNocturneFogColor(dayFactor, rainStrength, panic, lightning, isEyeInWater);
    float fogFactor = getNocturneFogFactor(dist, worldPos, dayFactor, rainStrength, panic, blindness, frameTimeCounter, isEyeInWater);

    // 3. True Emissive Light Sources (Lanterns, Torches, Soul Fire, Campfires -> rich HDR Bloom!)
    if (isEmissive) {
        float flicker = 0.92 + 0.08 * sin(frameTimeCounter * 7.5 + worldPos.x * 2.3 + worldPos.z * 1.9);
        vec3 emitTint = (extraData > 0.75)
            ? vec3(0.75, 2.25, 2.55)  // Ghostly cyan-teal Soul Lantern / Soul Fire
            : vec3(2.85, 1.55, 0.65); // Warm burning amber Lantern / Torch / Fire
        vec3 emissiveColor = linAlbedo * emitTint * flicker * 1.45;
        // Emissive lights pierce through fog slightly better than dark blocks
        emissiveColor = mix(emissiveColor, fogCol, fogFactor * 0.78);
        fragColor = vec4(max(emissiveColor, vec3(0.0)), 1.0);
        return;
    }

    // 4. Particles (clean flames + atmospheric smoke/splashes)
    if (isParticle) {
        float maxC = max(albedo.r, max(albedo.g, albedo.b));
        float minC = min(albedo.r, min(albedo.g, albedo.b));
        float sat = (maxC - minC) / max(maxC, 0.001);
        bool isWarmFlame = (albedo.r > 0.65 && sat > 0.35 && blockLight > 0.75);

        vec3 pColor;
        if (isWarmFlame) {
            pColor = linAlbedo * vec3(3.0, 1.65, 0.85);
        } else {
            vec3 softLight = max(fogCol * 0.92, vec3(0.018))
                + vec3(1.60, 0.88, 0.38) * pow(blockLight, 1.9) * 1.20;

            vec3 flashP = evalNocturneFlashlight(
                viewPos, viewDir, -viewDir, linAlbedo,
                flashPower, flashHand, flashDead, 0.05, 8.0
            ) * 0.55;
            vec3 flareP = evalNocturneFlareLight(
                viewPos, viewDir, -viewDir, linAlbedo,
                flarePower, 0.05, 8.0
            ) * 0.65;

            pColor = linAlbedo * softLight + flashP + flareP;
            pColor = mix(pColor, fogCol * 1.15, 0.28);
        }

        pColor = mix(pColor, fogCol, fogFactor);
        fragColor = vec4(max(pColor, vec3(0.0)), 1.0);
        return;
    }

    // 5. Standard World, Entities & Held Hand Lighting
    vec3 lightDir = normalize(shadowLightPosition);
    float ndl = max(dot(viewNormal, lightDir), 0.0);

    float skyCurve = pow(skyLight, 1.75);
    float darkScale = 1.0 / HORROR_DARKNESS;

    vec3 daySkyTint   = vec3(0.29, 0.31, 0.34) * mix(1.0, 0.48, OVERCAST_INTENSITY);
    vec3 nightSkyTint = vec3(0.013, 0.018, 0.026);
    vec3 skyAmb = mix(nightSkyTint, daySkyTint, dayFactor) * mix(1.0, 0.55, rainStrength);

    vec3 sunDirect = mix(vec3(0.022, 0.032, 0.052), vec3(0.32, 0.34, 0.36), dayFactor);
    sunDirect *= mix(1.0, 0.26, OVERCAST_INTENSITY) * (1.0 - rainStrength * 0.78);

    vec3 lightningLight = vec3(0.95, 1.15, 1.45) * lightning * skyCurve * (0.35 + 0.65 * ndl);

    vec3 caveAmbient = vec3(0.0022, 0.0027, 0.0036) * darkScale;
    if (nightVision > 0.01) {
        caveAmbient += vec3(0.12, 0.15, 0.13) * nightVision;
    }

    // Rich Amnesia warm flickering torch/lantern pools
    float torchFlicker = 0.93 + 0.07 * sin(frameTimeCounter * 6.8 + worldPos.x * 1.6 + worldPos.z * 1.3);
    float blCurve = pow(blockLight, 2.35);
    vec3 torchLight = vec3(2.05, 1.02, 0.38) * blCurve * 1.50 * torchFlicker;

    if (isHand) {
        vec3 handLight = caveAmbient + (skyAmb * 0.8 + sunDirect * 0.5) * skyCurve * darkScale + lightningLight + torchLight;
        handLight = max(handLight, vec3(0.090, 0.098, 0.106));
        if (flashPower > 0.01) {
            vec3 bounceTint = flashDead ? vec3(0.32, 0.14, 0.04) : vec3(0.28, 0.25, 0.20);
            handLight += bounceTint * flashPower;
        }
        if (flarePower > 0.01) {
            float isFlameTip = smoothstep(0.55, 0.90, albedo.r) * smoothstep(0.10, 0.60, albedo.g);
            vec3 casingBounce = vec3(1.15, 0.18, 0.12);
            vec3 flameEmissive = vec3(3.20, 1.55, 0.95);
            handLight += mix(casingBounce, flameEmissive, isFlameTip) * flarePower;
        }
        fragColor = vec4(linAlbedo * handLight, 1.0);
        return;
    }

    // Compute SSAO contact shadows (applied to ambient/sky light so crevices & corners feel deeply grounded!)
    float ssao = isEntity ? 1.0 : computeNocturneSSAO(texCoord, viewPos, viewNormal, dist);
    float combinedAO = vanillaAO * ssao;

    // Procedural damp micro-roughness variation on world blocks
    float microTex = 0.70 + 0.30 * sin(worldPos.x * 9.5 + worldPos.z * 7.3) * cos(worldPos.y * 8.1);
    #ifdef WET_REFLECTIONS
    float rainPuddle = wetness * skyCurve * clamp(microTex, 0.35, 1.0);
    float gloss = isEntity ? (0.14 + rainPuddle * 0.22) : (0.08 + rainPuddle * 0.62);
    float specPower = isEntity ? 18.0 : mix(22.0, 44.0, rainPuddle);
    #else
    float rainPuddle = 0.0;
    float gloss = 0.07;
    float specPower = 20.0;
    #endif

    vec3 ambientBlock = (caveAmbient + (skyAmb * (0.62 + 0.38 * ndl) + sunDirect * ndl) * skyCurve * darkScale) * combinedAO;
    vec3 directBlock  = (lightningLight + torchLight) * mix(0.65, 1.0, combinedAO);

    vec3 flashlightLit = evalNocturneFlashlight(
        viewPos, viewDir, viewNormal, linAlbedo,
        flashPower, flashHand, flashDead, gloss, specPower
    );
    vec3 flareLit = evalNocturneFlareLight(
        viewPos, viewDir, viewNormal, linAlbedo,
        flarePower, gloss, 20.0
    );

    // Rain-soaked specular glints from sky, lightning & nearby warm lanterns
    vec3 wetSpec = vec3(0.0);
    #ifdef WET_REFLECTIONS
    if (rainPuddle > 0.04 || blCurve > 0.15) {
        vec3 hSky = normalize(lightDir - viewDir);
        float sSky = pow(max(dot(viewNormal, hSky), 0.0), specPower);
        wetSpec += (skyAmb * 1.45 + lightningLight * 0.85) * sSky * (rainPuddle * 0.55);
        // Subtle damp sheen from nearby torches/lanterns
        float fresnelWet = pow(1.0 - max(dot(viewNormal, -viewDir), 0.0), 3.0);
        wetSpec += torchLight * fresnelWet * (0.06 + rainPuddle * 0.22);
    }
    #endif

    vec3 color = linAlbedo * (ambientBlock + directBlock) + flashlightLit + flareLit + wetSpec;

    // 6. ALL-MOB HORROR SILHOUETTE RIM & PREDATORY EYE-SHINE
    if (isEntity) {
        float rim = pow(1.0 - max(dot(viewNormal, -viewDir), 0.0), 2.8);
        #ifdef HORROR_MOBS
        // Eerie ghostly rim silhouette against the fog so every mob feels haunting in the mist
        vec3 rimCol = mix(vec3(0.05, 0.065, 0.075), fogCol * 1.85, 0.65);
        color += rimCol * rim * (0.45 + 0.55 * (1.0 - dayFactor));
        #endif

        #ifdef MOB_EYE_GLINT
        // Unsettling tapetum-lucidum eye glint in dark eye sockets when swept by flashlight or close in darkness
        if (extraData > 0.35 && dist < 24.0) {
            vec3 beamDir = normalize(vec3(-flashHand * 0.010, 0.004, -1.0));
            float inBeam = (flashPower > 0.05) ? smoothstep(0.86, 0.98, dot(viewDir, beamDir)) * flashPower : 0.0;
            float darkGlint = (1.0 - smoothstep(0.15, 0.55, max(skyLight * dayFactor, blockLight))) * 0.25;
            float glintStrength = (inBeam * 1.45 + darkGlint) * (1.0 - smoothstep(14.0, 24.0, dist));
            // Pale sickly amber-white predatory shine
            color += vec3(1.55, 1.32, 0.88) * extraData * glintStrength;
        }
        #endif
    }

    color = mix(color, fogCol, fogFactor);
    fragColor = vec4(max(color, vec3(0.0)), 1.0);
}
