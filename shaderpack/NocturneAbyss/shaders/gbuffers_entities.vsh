#version 330 compatibility

#include "lib/settings.glsl"
#include "lib/nocturne_bridge.glsl"

uniform float frameTimeCounter;
uniform float playerMood;

out vec2 texCoord;
out vec2 lmCoord;
out vec4 vertColor;
out vec3 viewNormal;

void main() {
    texCoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lmCoord = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    vertColor = gl_Color;
    viewNormal = normalize(gl_NormalMatrix * gl_Normal);

    vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;

    #ifdef MOB_TWITCH
    float dist = length(viewPos.xyz);
    // Subtle uncanny Silent Hill head/shoulder twitch on mobs at mid-distance when panic rises or in shadow
    float panic = clamp(playerMood, 0.0, 1.0);
    float twitchDrive = smoothstep(0.22, 0.95, panic) * smoothstep(2.5, 8.0, dist) * (1.0 - smoothstep(26.0, 36.0, dist));
    if (twitchDrive > 0.01) {
        float pulseStep = floor(frameTimeCounter * 18.0);
        float burst = step(0.84, nocturneHash12(vec2(pulseStep, 3.71)));
        float jx = (nocturneHash12(vec2(pulseStep, 11.2)) - 0.5) * 0.065 * twitchDrive * burst;
        float jy = (nocturneHash12(vec2(pulseStep, 27.9)) - 0.5) * 0.030 * twitchDrive * burst;
        viewPos.xy += vec2(jx, jy);
    }
    #endif

    gl_Position = gl_ProjectionMatrix * viewPos;
}
