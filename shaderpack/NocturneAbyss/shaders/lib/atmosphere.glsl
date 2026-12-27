// Shared Silent Hill x Amnesia Atmosphere, Seamless Fog, Procedural Sky, Flashlight & Flare Math

float getNocturneDayFactor(int wTime) {
    float sunAngle = float(wTime) / 24000.0 * 6.2831853;
    return smoothstep(-0.18, 0.28, sin(sunAngle));
}

vec3 getNocturneFogColor(float dayFactor, float rainStr, float panic, float lightning, int inWater) {
    if (inWater == 1) {
        return vec3(0.005, 0.013, 0.017);
    }

    vec3 dayFog   = vec3(0.115, 0.122, 0.128) * mix(1.0, 0.62, rainStr);
    vec3 nightFog = vec3(0.012, 0.014, 0.018) * mix(1.0, 0.72, rainStr);

    vec3 fog = mix(nightFog, dayFog, dayFactor * (1.0 - OVERCAST_INTENSITY * 0.35));

    #ifdef OTHERWORLD_SHIFT
    float ow = smoothstep(0.50, 1.0, panic);
    vec3 otherworldTint = mix(vec3(0.022, 0.010, 0.008), vec3(0.095, 0.055, 0.042), dayFactor * 0.5);
    fog = mix(fog, otherworldTint, ow * 0.45);
    #endif

    fog += vec3(0.24, 0.30, 0.38) * lightning * 0.70;
    return fog;
}

vec3 evalNocturneSky(vec3 worldDir, float dayFactor, float rainStr, float panic, float lightning, float timeSec, int inWater) {
    vec3 horizon = getNocturneFogColor(dayFactor, rainStr, panic, lightning, inWater);
    if (inWater == 1) {
        return horizon;
    }

    vec3 zenith = horizon * mix(0.36, 0.50, dayFactor);
    float up = clamp(worldDir.y, 0.0, 1.0);
    float skyGrad = smoothstep(0.03, 0.72, up);

    float c1 = sin(worldDir.x * 3.0 + timeSec * 0.024) * cos(worldDir.z * 3.0 - timeSec * 0.019);
    float c2 = sin((worldDir.x + worldDir.z) * 5.2 - timeSec * 0.015);
    float overcast = 0.88 + 0.08 * c1 + 0.04 * c2;

    vec3 sky = mix(horizon, zenith * overcast, skyGrad);
    sky += vec3(0.18, 0.23, 0.30) * lightning * (1.0 - skyGrad * 0.6) * 0.45;
    return sky;
}

float getNocturneFogFactor(float dist, vec3 worldPos, float dayFactor, float rainStr, float panic, float blind, float timeSec, int inWater) {
    if (inWater == 1) {
        return clamp(1.0 - exp(-dist * 0.105), 0.0, 0.992);
    }

    float baseDensity = mix(0.032, 0.021, dayFactor) * FOG_DENSITY;
    baseDensity *= (1.0 + rainStr * 0.42 + panic * 0.65 + blind * 3.0);

    float distFog = 1.0 - exp(-pow(dist * baseDensity, 1.65));

    float mistFog = 0.0;
    #ifdef GROUND_MIST
    float heightBand = exp(-max(worldPos.y - 63.0, 0.0) * 0.09);
    float drift1 = sin(worldPos.x * 0.11 + timeSec * 0.22) * cos(worldPos.z * 0.11 - timeSec * 0.17);
    float drift2 = sin((worldPos.x - worldPos.z) * 0.06 + timeSec * 0.12);
    float mistNoise = clamp(0.62 + 0.25 * drift1 + 0.13 * drift2, 0.25, 1.0);
    float mistReach = 1.0 - exp(-dist * 0.032 * FOG_DENSITY);
    mistFog = mistReach * heightBand * mistNoise * (0.30 + 0.35 * (1.0 - dayFactor) + 0.28 * rainStr);
    #endif

    return clamp(max(distFog, mistFog), 0.0, 1.0);
}

vec3 getNocturneBeamColor(bool flashDead) {
    if (flashDead) {
        return vec3(2.15, 0.95, 0.32);
    }
    #if FLASHLIGHT_TINT == 1
        return vec3(2.25, 1.72, 1.05);
    #elif FLASHLIGHT_TINT == 2
        return vec3(1.85, 2.05, 2.25);
    #else
        return vec3(2.15, 1.98, 1.68);
    #endif
}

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

    float innerSpot  = smoothstep(0.925, 0.986, cosTheta);
    float outerSpill = smoothstep(0.77, 0.94, cosTheta) * 0.34;
    float lensRing   = exp(-pow((cosTheta - 0.902) * 28.0, 2.0)) * 0.10;
    float beamProfile = innerSpot + outerSpill + lensRing;

    float rangeNorm = clamp(1.0 - (fDist / FLASHLIGHT_RANGE), 0.0, 1.0);
    float smoothDist = max(fDist, 2.2);
    float atten = (rangeNorm * rangeNorm) / (0.85 + 0.024 * smoothDist * smoothDist);

    float spotNdl = clamp(dot(viewNormal, -fDir), 0.0, 1.0);
    float diffuseTerm = 0.24 + 0.76 * spotNdl;

    vec3 halfVec = normalize(-fDir - viewDir);
    float spec = pow(max(dot(viewNormal, halfVec), 0.0), specPow) * gloss;

    vec3 beamColor = getNocturneBeamColor(flashDead);
    float intensity = beamProfile * atten * flashPower * FLASHLIGHT_POWER * 1.75;

    return (linAlbedo * diffuseTerm + vec3(spec * 0.55)) * beamColor * intensity;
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

    float rangeNorm = clamp(1.0 - (fDist / 19.0), 0.0, 1.0);
    float smoothDist = max(fDist, 1.6);
    float atten = (rangeNorm * rangeNorm) / (0.65 + 0.095 * smoothDist * smoothDist);

    float ndl = 0.35 + 0.65 * clamp(dot(viewNormal, -fDir), 0.0, 1.0);
    vec3 halfVec = normalize(-fDir - viewDir);
    float spec = pow(max(dot(viewNormal, halfVec), 0.0), specPow) * gloss;

    vec3 crimsonColor = vec3(2.65, 0.30, 0.20);
    return (linAlbedo * ndl + vec3(spec * 0.50)) * crimsonColor * atten * flarePower * 1.55;
}
