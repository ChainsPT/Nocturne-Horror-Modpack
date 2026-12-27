#version 330 compatibility

uniform sampler2D gtexture;

in vec2 texCoord;

/* RENDERTARGETS: 0,1,2 */
layout(location = 0) out vec4 colorOut;
layout(location = 1) out vec4 normalOut;
layout(location = 2) out vec4 lightDataOut;

void main() {
    vec4 tex = texture(gtexture, texCoord);
    if (tex.a < 0.1) discard;

    colorOut = vec4(tex.rgb, tex.a);
    normalOut = vec4(0.5, 0.5, 1.0, 0.92); // >0.85 = glowing emissive eyes
    lightDataOut = vec4(1.0, 1.0, 1.0, 1.0);
}
