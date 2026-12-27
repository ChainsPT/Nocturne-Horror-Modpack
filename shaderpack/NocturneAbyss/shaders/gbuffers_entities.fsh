#version 330 compatibility

uniform sampler2D gtexture;
uniform vec4 entityColor;

in vec2 texCoord;
in vec2 lmCoord;
in vec4 vertColor;
in vec3 viewNormal;

/* RENDERTARGETS: 0,1,2 */
layout(location = 0) out vec4 colorOut;
layout(location = 1) out vec4 normalOut;
layout(location = 2) out vec4 lightDataOut;

void main() {
    vec4 albedo = texture(gtexture, texCoord) * vertColor;
    if (albedo.a < 0.1) discard;

    albedo.rgb = mix(albedo.rgb, entityColor.rgb, entityColor.a);
    vec3 n = normalize(viewNormal);

    colorOut = vec4(albedo.rgb, albedo.a);
    normalOut = vec4(n * 0.5 + 0.5, 0.50);
    lightDataOut = vec4(clamp(lmCoord.x, 0.0, 1.0), clamp(lmCoord.y, 0.0, 1.0), 1.0, 0.0);
}
