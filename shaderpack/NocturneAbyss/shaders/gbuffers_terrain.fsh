#version 330 compatibility

uniform sampler2D gtexture;

in vec2 texCoord;
in vec2 lmCoord;
in vec4 vertColor;
in vec3 viewNormal;
in float blockId;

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

    float matFlag = 0.50;      // Standard opaque terrain
    float emissiveType = 0.0;  // 0.0 = none, 0.5 = warm lantern/fire, 1.0 = cold soul fire

    if (abs(blockId - 10201.0) < 0.5) {
        // Warm glowing parts of lanterns, torches, fire, campfires, glowstone
        float lum = dot(albedo.rgb, vec3(0.299, 0.587, 0.114));
        if (lum > 0.48 && albedo.r > albedo.b * 1.15) {
            matFlag = 0.78;
            emissiveType = 0.5;
        }
    } else if (abs(blockId - 10202.0) < 0.5) {
        // Cold spectral glowing parts of soul lanterns, soul torches, soul fire
        float lum = dot(albedo.rgb, vec3(0.299, 0.587, 0.114));
        if (lum > 0.42 && (albedo.b > 0.45 || albedo.g > 0.55)) {
            matFlag = 0.78;
            emissiveType = 1.0;
        }
    }

    colorOut = vec4(finalAlbedo, albedo.a);
    normalOut = vec4(n * 0.5 + 0.5, matFlag);
    lightDataOut = vec4(clamp(lmCoord.x, 0.0, 1.0), clamp(lmCoord.y, 0.0, 1.0), ao, emissiveType);
}
