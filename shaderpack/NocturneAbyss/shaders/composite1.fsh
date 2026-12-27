#version 330 compatibility

uniform sampler2D colortex3;
uniform float viewWidth;

in vec2 texCoord;

/* RENDERTARGETS: 4 */
layout(location = 0) out vec4 bloomHoriz;

void main() {
    float stepX = 2.6 / max(viewWidth, 1.0);
    vec3 sum = texture(colortex3, texCoord).rgb * 0.227027;

    sum += (texture(colortex3, clamp(texCoord + vec2(stepX * 1.0, 0.0), 0.001, 0.999)).rgb
          + texture(colortex3, clamp(texCoord - vec2(stepX * 1.0, 0.0), 0.001, 0.999)).rgb) * 0.194595;
    sum += (texture(colortex3, clamp(texCoord + vec2(stepX * 2.0, 0.0), 0.001, 0.999)).rgb
          + texture(colortex3, clamp(texCoord - vec2(stepX * 2.0, 0.0), 0.001, 0.999)).rgb) * 0.121622;
    sum += (texture(colortex3, clamp(texCoord + vec2(stepX * 3.0, 0.0), 0.001, 0.999)).rgb
          + texture(colortex3, clamp(texCoord - vec2(stepX * 3.0, 0.0), 0.001, 0.999)).rgb) * 0.054054;
    sum += (texture(colortex3, clamp(texCoord + vec2(stepX * 4.0, 0.0), 0.001, 0.999)).rgb
          + texture(colortex3, clamp(texCoord - vec2(stepX * 4.0, 0.0), 0.001, 0.999)).rgb) * 0.016216;

    bloomHoriz = vec4(max(sum, vec3(0.0)), 1.0);
}
