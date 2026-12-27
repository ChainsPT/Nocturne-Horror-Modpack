#version 330 compatibility

#include "lib/settings.glsl"

uniform float rainStrength;
uniform int worldTime;

in vec4 starData;

/* RENDERTARGETS: 0,1,2 */
layout(location = 0) out vec4 colorOut;
layout(location = 1) out vec4 normalOut;
layout(location = 2) out vec4 lightDataOut;

void main() {
    float sunAngle = float(worldTime) / 24000.0 * 6.2831853;
    float dayFactor = smoothstep(-0.18, 0.28, sin(sunAngle));

    vec3 celestial = vec3(0.0);
    if (starData.a > 0.5) {
        float starVis = (1.0 - dayFactor) * (1.0 - rainStrength) * (1.0 - OVERCAST_INTENSITY * 0.80);
        celestial = starData.rgb * 0.22 * starVis;
    }

    colorOut = vec4(celestial, 1.0);
    normalOut = vec4(0.5, 0.5, 1.0, 0.0);
    lightDataOut = vec4(0.0, 1.0, 1.0, 0.0);
}
