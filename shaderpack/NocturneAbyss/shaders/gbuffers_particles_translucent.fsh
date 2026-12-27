#version 330 compatibility

#include "lib/settings.glsl"
#include "lib/nocturne_bridge.glsl"
#include "lib/atmosphere.glsl"

uniform sampler2D gtexture;
uniform vec3 cameraPosition;
uniform int worldTime;
uniform int isEyeInWater;
uniform float rainStrength;
uniform float thunderStrength;
uniform float playerMood;
uniform float frameTimeCounter;
uniform float blindness;

in vec2 texCoord;
in vec2 lmCoord;
in vec4 vertColor;
in vec3 viewPosOut;
in vec3 worldPosRel;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 fragColor;

void main() {
    vec4 albedo = texture(gtexture, texCoord) * vertColor;
    if (albedo.a < 0.05) discard;

    float dayFactor = getNocturneDayFactor(worldTime);
    float panic     = clamp(playerMood, 0.0, 1.0);
    float lightning = getNocturneLightning(thunderStrength, rainStrength, frameTimeCounter);

    vec3 fogCol = getNocturneFogColor(dayFactor, rainStrength, panic, lightning, isEyeInWater);
    float blockLight = clamp(lmCoord.x, 0.0, 1.0);
    float skyLight   = clamp(lmCoord.y, 0.0, 1.0);

    vec3 linCol = pow(max(albedo.rgb, vec3(0.08)), vec3(2.2));
    vec3 light = max(fogCol * (0.45 + 0.55 * skyLight), vec3(0.025)) + vec3(1.65, 0.85, 0.35) * pow(blockLight, 2.0);
    vec3 color = linCol * light;

    float dist = length(viewPosOut);
    vec3 worldPos = worldPosRel + cameraPosition;
    float fogFactor = getNocturneFogFactor(dist, worldPos, dayFactor, rainStrength, panic, blindness, frameTimeCounter, isEyeInWater);
    color = mix(color, fogCol, fogFactor);

    fragColor = vec4(max(color, vec3(0.0)), albedo.a * 0.65);
}
