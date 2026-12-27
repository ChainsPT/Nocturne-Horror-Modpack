// Nocturne Core <-> Nocturne Abyss v3.0 Bridge

float nocturneHash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float nocturneHash13(vec3 p3) {
    p3 = fract(p3 * 0.1031);
    p3 += dot(p3, p3.zyx + 31.32);
    return fract((p3.x + p3.y) * p3.z);
}

// 1.0 = main hand (right), -1.0 = offhand (left), 0.0 = none
float getNocturneFlashlightHand(int mainId, int offId) {
    if (mainId == 10001 || mainId == 10003) return 1.0;
    if (offId == 10001 || offId == 10003) return -1.0;
    return 0.0;
}

bool isNocturneFlashlightDead(int mainId, int offId) {
    return (mainId == 10003) || (offId == 10003);
}

float getNocturneFlashlightPower(int mainId, int offId, float mood, float timeSec) {
    bool isOn   = (mainId == 10001) || (offId == 10001);
    bool isDead = (mainId == 10003) || (offId == 10003);

    if (!isOn && !isDead) {
        return 0.0;
    }

    float t24 = floor(timeSec * 24.0);
    float nA  = nocturneHash12(vec2(t24, 1.37));
    float nB  = nocturneHash12(vec2(floor(timeSec * 9.0), 9.12));

    float organicHum = 0.975 + 0.025 * sin(timeSec * 13.0) * cos(timeSec * 7.3);

    if (isDead) {
        float spark = step(0.90, nA) * mix(0.18, 0.48, nB);
        return spark;
    }

    float panic = clamp(mood, 0.0, 1.0);
    if (panic < 0.28) {
        return organicHum;
    }

    float instability = smoothstep(0.28, 1.0, panic);
    float stability = organicHum;
    if (nA > (1.0 - instability * 0.44)) {
        stability *= mix(0.20, 0.76, nB);
    }
    return stability;
}

float getNocturneFlarePower(int mainId, int offId, float timeSec) {
    bool holdingFlare = (mainId == 10004) || (offId == 10004);
    if (!holdingFlare) {
        return 0.0;
    }
    float sputter = 0.86
        + 0.10 * sin(timeSec * 23.0) * cos(timeSec * 15.7)
        + 0.08 * (nocturneHash12(vec2(floor(timeSec * 18.0), 5.41)) - 0.5);
    return clamp(sputter, 0.65, 1.15);
}

float getNocturneLightning(float thunderStr, float rainStr, float timeSec) {
    if (thunderStr < 0.05 && rainStr < 0.50) {
        return 0.0;
    }
    float stormFactor = max(thunderStr, (rainStr - 0.50) * 0.40);
    float windowId = floor(timeSec * 0.13);
    float trigger = nocturneHash12(vec2(windowId, 47.19));
    if (trigger < 0.82) {
        return 0.0;
    }
    float localT = fract(timeSec * 0.13);
    float flash1 = exp(-abs(localT - 0.12) * 145.0);
    float flash2 = exp(-abs(localT - 0.16) * 95.0) * 0.72;
    return clamp((flash1 + flash2) * stormFactor * 1.55, 0.0, 1.0);
}
