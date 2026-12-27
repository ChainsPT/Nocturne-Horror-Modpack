#version 330 compatibility

#include "lib/settings.glsl"

uniform sampler2D gtexture;
uniform float rainStrength;

in vec2 texCoord;
in vec4 tintColor;

/* RENDERTARGETS: 0,1,2 */
layout(location = 0) out vec4 colorOut;
layout(location = 1) out vec4 normalOut;
layout(location = 2) out vec4 lightDataOut;

void main() {
    vec4 tex = texture(gtexture, texCoord) * tintColor;
    if (tex.a < 0.05) discard;

    float visibility = (1.0 - rainStrength * 0.92) * (1.0 - OVERCAST_INTENSITY * 0.72);
    float luma = dot(tex.rgb, vec3(0.3, 0.59, 0.11));
    vec3 muted = mix(vec3(luma), tex.rgb, 0.20) * vec3(0.28, 0.31, 0.35);

    colorOut = vec4(muted * visibility, tex.a);
    normalOut = vec4(0.5, 0.5, 1.0, 0.0);
    lightDataOut = vec4(0.0, 1.0, 1.0, 0.0);
}
