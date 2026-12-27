#version 330 compatibility

#include "lib/settings.glsl"

in vec4 mc_Entity;

uniform float frameTimeCounter;
uniform float rainStrength;
uniform vec3 cameraPosition;
uniform mat4 gbufferModelViewInverse;
uniform mat4 gbufferModelView;

out vec2 texCoord;
out vec2 lmCoord;
out vec4 vertColor;
out vec3 viewNormal;
out float blockId;

void main() {
    texCoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lmCoord = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    vertColor = gl_Color;
    viewNormal = normalize(gl_NormalMatrix * gl_Normal);
    blockId = mc_Entity.x;

    vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;

    #ifdef WIND_SWAY
    if (abs(blockId - 10101.0) < 0.5) {
        vec3 worldPos = (gbufferModelViewInverse * viewPos).xyz + cameraPosition;
        float speed = 1.65 + rainStrength * 1.45;
        float amp   = 0.032 + rainStrength * 0.042;
        float waveX = sin(frameTimeCounter * speed + worldPos.x * 0.75 + worldPos.z * 0.55) * amp;
        float waveZ = cos(frameTimeCounter * (speed * 0.85) + worldPos.z * 0.80 - worldPos.x * 0.45) * amp;
        vec3 worldRel = (gbufferModelViewInverse * viewPos).xyz + vec3(waveX, 0.0, waveZ);
        viewPos = gbufferModelView * vec4(worldRel, 1.0);
    }
    #endif

    gl_Position = gl_ProjectionMatrix * viewPos;
}
