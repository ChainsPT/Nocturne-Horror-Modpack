#version 330 compatibility

uniform sampler2D gtexture;

in vec2 texCoord;
in vec2 lmCoord;
in vec4 vertColor;
in vec3 viewNormal;

/* RENDERTARGETS: 0,1,2 */
layout(location = 0) out vec4 colorOut;
layout(location = 1) out vec4 normalOut;
layout(location = 2) out vec4 lightDataOut;

void main() {
    vec4 albedo = texture(gtexture, texCoord);
    if (albedo.a < 0.1) discard;

    float ao = clamp(dot(vertColor.rgb, vec3(0.3333)), 0.0, 1.0);
    vec3 finalAlbedo = albedo.rgb * vertColor.rgb;
    vec3 n = normalize(viewNormal);

    colorOut = vec4(finalAlbedo, albedo.a);
    normalOut = vec4(n * 0.5 + 0.5, 0.50);
    lightDataOut = vec4(clamp(lmCoord.x, 0.0, 1.0), clamp(lmCoord.y, 0.0, 1.0), ao, 0.0);
}
