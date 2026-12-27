#version 330 compatibility

uniform sampler2D gtexture;

in vec2 texCoord;
in vec2 lmCoord;
in vec4 vertColor;

/* RENDERTARGETS: 0,1,2 */
layout(location = 0) out vec4 colorOut;
layout(location = 1) out vec4 normalOut;
layout(location = 2) out vec4 lightDataOut;

void main() {
    vec4 albedo = texture(gtexture, texCoord) * vertColor;
    if (albedo.a < 0.10) discard;

    float luma = dot(albedo.rgb, vec3(0.299, 0.587, 0.114));
    vec3 lifted = max(albedo.rgb, vec3(0.24, 0.25, 0.27) * (1.0 - smoothstep(0.0, 0.35, luma)));

    colorOut = vec4(lifted, albedo.a);
    normalOut = vec4(0.5, 0.5, 1.0, 0.65);
    lightDataOut = vec4(clamp(lmCoord.x, 0.0, 1.0), clamp(lmCoord.y, 0.0, 1.0), 1.0, 0.0);
}
