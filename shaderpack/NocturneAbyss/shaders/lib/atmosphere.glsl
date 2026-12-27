// Nocturne Abyss v3.0 — Shared Silent Hill x Amnesia Atmosphere, Lighting & Specular Math

float getNocturneDayFactor(int wTime) {
    float sunAngle = float(wTime) / 24000.0 * 6.2831853;
    return smoothstep(-0.18, 0.28, sin(sunAngle));
}

vec3 getNocturneFogColor(float dayFactor, float rainStr, float panic, float lightning, int inWater) {
    if (inWater == 1) {
        return vec3(0.004, 0.011, 0.015);
    }

    vec3 dayFog   = vec3(0.118, 0.125, 0.132) * mix(1.0, 0.62, rainStr);
    vec3 nightFog = vec3(0.011, 0.013, 0.018) * mix(1.0, 0.72, rainStr);

    vec3 fog = mix(nightFog, dayFog, dayFactor * (1.0 - OVERCAST_INTENSITY * 0.35));

    #ifdef OTHERWORLD_SHIFT
    float ow = smoothstep(0.50, 1.0, panic);
    vec3 otherworldTint = mix(vec3(0.025, 0.010, 0.008), vec3(0.098, 0.054, 0.040), dayFactor * 0.48);
    fog = mix(fog, otherworldTint, ow * 0.48);
    #endif

    fog += vec3(0.26, 0.32, 0.42) * lightning * 0.72;
    return fog;
}

vec3 evalNocturneSky(vec3 worldDir, float dayFactor, float rainStr, float panic, float lightning, float timeSec, int inWater) {
    vec3 horizon = getNocturneFogColor(dayFactor, rainStr, panic, lightning, inWater);
    if (inWater == 1) {
        return horizon;
    }

    vec3 zenith = horizon * mix(0.32, 0.48, dayFactor);
    float up = clamp(worldDir.y, 0.0, 1.0);
    float skyGrad = smoothstep(0.03, 0.74, up);

    // Multi-layered oppressive drifting storm cloud canopy
    vec2 cloudUV = worldDir.xz / (up + 0.28);
    float c1 = sin(cloudUV.x * 1.4 + timeSec * 0.030) * cos(cloudUV.y * 1.3 - timeSec * 0.022);
    float c2 = sin((cloudUV.x - cloudUV.y) * 2.7 + timeSec * 0.018);
    float c3 = cos((cloudUV.x + cloudUV.y * 1.5) * 4.5 - timeSec * 0.025);
    float overcast = 0.84 + 0.09 * c1 + 0.05 * c2 + 0.02 * c3;

    vec3 sky = mix(horizon, zenith * overcast, skyGrad);
    // Faint backlit lightning glow bleeding through cloud seams
    float cloudGap = smoothstep(0.86, 1.0, overcast);
    sky += vec3(0.28, 0.36, 0.48) * lightning * (0.35 + 0.65 * cloudGap) * (1.0 - skyGrad * 0.45);
    return sky;
}

float getNocturneFogFactor(float dist, vec3 worldPos, float dayFactor, float rainStr, float panic, float blind, float timeSec, int inWater) {
    if (inWater == 1) {
        return clamp(1.0 - exp(-dist * 0.105), 0.0, 0.992);
    }

    float baseDensity = mix(0.031, 0.020, dayFactor) * FOG_DENSITY;
    baseDensity *= (1.0 + rainStr * 0.42 + panic * 0.65 + blind * 3.0);

    float distFog = 1.0 - exp(-pow(dist * baseDensity, 1.65));

    float mistFog = 0.0;
    #ifdef GROUND_MIST
    float heightBand = exp(-max(worldPos.y - 64.0, 0.0) * 0.088);
    float drift1 = sin(worldPos.x * 0.11 + timeSec * 0.24) * cos(worldPos.z * 0.11 - timeSec * 0.18);
    float drift2 = sin((worldPos.x - worldPos.z) * 0.065 + timeSec * 0.14);
    float mistNoise = clamp(0.60 + 0.26 * drift1 + 0.14 * drift2, 0.22, 1.0);
    float mistReach = 1.0 - exp(-dist * 0.032 * FOG_DENSITY);
    mistFog = mistReach * heightBand * mistNoise * (0.30 + 0.36 * (1.0 - dayFactor) + 0.30 * rainStr);
    #endif

    return clamp(max(distFog, mistFog), 0.0, 1.0);
}

vec3 getNocturneBeamColor(bool flashDead) {
    if (flashDead) {
        return vec3(2.20, 0.96, 0.32);
    }
    #if FLASHLIGHT_TINT == 1
        return vec3(2.30, 1.74, 1.04);
    #elif FLASHLIGHT_TINT == 2
        return vec3(1.88, 2.08, 2.30);
    #else
        return vec3(2.18, 2.00, 1.70);
    #endif
}

// Upgraded 3D Dual-Cone Tactical Flashlight with PBR-style micro-specular response
vec3 evalNocturneFlashlight(
    vec3 viewPos,
    vec3 viewDir,
    vec3 viewNormal,
    vec3 linAlbedo,
    float flashPower,
    float flashHand,
    bool flashDead,
    float gloss,
    float specPow
) {
    if (flashPower <= 0.001) {
        return vec3(0.0);
    }

    vec3 flashOrigin = vec3(flashHand * 0.20, -0.15, -0.06);
    vec3 toFrag = viewPos - flashOrigin;
    float fDist = length(toFrag);
    vec3 fDir = toFrag / max(fDist, 0.0001);

    vec3 beamDir = normalize(vec3(-flashHand * 0.010, 0.004, -1.0));
    float cosTheta = dot(fDir, beamDir);

    // Focused core hotspot + wide atmospheric spill + subtle authentic optics halo
    float innerSpot  = smoothstep(0.922, 0.985, cosTheta);
    float outerSpill = smoothstep(0.76, 0.94, cosTheta) * 0.36;
    float lensRing   = exp(-pow((cosTheta - 0.900) * 28.0, 2.0)) * 0.11;
    float beamProfile = innerSpot + outerSpill + lensRing;

    float rangeNorm = clamp(1.0 - (fDist / FLASHLIGHT_RANGE), 0.0, 1.0);
    float smoothDist = max(fDist, 2.1);
    float atten = (rangeNorm * rangeNorm) / (0.80 + 0.021 * smoothDist * smoothDist);

    float spotNdl = clamp(dot(viewNormal, -fDir), 0.0, 1.0);
    float diffuseTerm = 0.22 + 0.78 * spotNdl;

    vec3 halfVec = normalize(-fDir - viewDir);
    float ndh = max(dot(viewNormal, halfVec), 0.0);
    float spec = pow(ndh, specPow) * gloss * (0.4 + 0.6 * spotNdl);

    vec3 beamColor = getNocturneBeamColor(flashDead);
    float intensity = beamProfile * atten * flashPower * FLASHLIGHT_POWER * 1.85;

    return (linAlbedo * diffuseTerm + vec3(spec * 0.72)) * beamColor * intensity;
}

vec3 evalNocturneFlareLight(
    vec3 viewPos,
    vec3 viewDir,
    vec3 viewNormal,
    vec3 linAlbedo,
    float flarePower,
    float gloss,
    float specPow
) {
    if (flarePower <= 0.001) {
        return vec3(0.0);
    }

    vec3 flareOrigin = vec3(0.16, -0.10, -0.25);
    vec3 toFrag = viewPos - flareOrigin;
    float fDist = length(toFrag);
    vec3 fDir = toFrag / max(fDist, 0.0001);

    float rangeNorm = clamp(1.0 - (fDist / 20.0), 0.0, 1.0);
    float smoothDist = max(fDist, 1.6);
    float atten = (rangeNorm * rangeNorm) / (0.62 + 0.088 * smoothDist * smoothDist);

    float ndl = 0.32 + 0.68 * clamp(dot(viewNormal, -fDir), 0.0, 1.0);
    vec3 halfVec = normalize(-fDir - viewDir);
    float spec = pow(max(dot(viewNormal, halfVec), 0.0), specPow) * gloss;

    vec3 crimsonColor = vec3(2.80, 0.28, 0.18);
    return (linAlbedo * ndl + vec3(spec * 0.65)) * crimsonColor * atten * flarePower * 1.65;
}
