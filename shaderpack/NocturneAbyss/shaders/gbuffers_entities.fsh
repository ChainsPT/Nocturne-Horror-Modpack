#version 330 compatibility

#include "lib/settings.glsl"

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
    float rawLuma = dot(albedo.rgb, vec3(0.299, 0.587, 0.114));

    // Detect dark pupil/hollow spots for eerie predatory eye-shine in deferred.fsh
    float eyePocket = (1.0 - smoothstep(0.03, 0.18, rawLuma)) * step(0.005, rawLuma);

    #ifdef HORROR_MOBS
    // Drain bright cheerful vanilla colors into sickly pale-ash / Silent Hill decay
    vec3 grey = vec3(rawLuma);
    vec3 paleDecay = mix(albedo.rgb, grey * vec3(0.86, 0.89, 0.84), 0.64);
    // Crush dark crevices while keeping pale features gaunt and eerie
    paleDecay = pow(max(paleDecay, vec3(0.001)), vec3(1.18)) * 0.90;
    albedo.rgb = paleDecay;
    #endif

    vec3 n = normalize(viewNormal);
    colorOut = vec4(albedo.rgb, albedo.a);
    normalOut = vec4(n * 0.5 + 0.5, 0.40); // 0.40 = ALL MOBS / ENTITIES
    lightDataOut = vec4(clamp(lmCoord.x, 0.0, 1.0), clamp(lmCoord.y, 0.0, 1.0), 1.0, eyePocket);
}
