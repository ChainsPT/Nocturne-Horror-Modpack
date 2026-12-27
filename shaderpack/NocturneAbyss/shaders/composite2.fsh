#version 330 compatibility

uniform sampler2D colortex4;
uniform float viewHeight;

in vec2 texCoord;

/* RENDERTARGETS: 3 */
layout(location = 0) out vec4 bloomVert;

void main() {
    float stepY = 2.6 / max(viewHeight, 1.0);
    vec3 sum = texture(colortex4, texCoord).rgb * 0.227027;

    sum += (texture(colortex4, clamp(texCoord + vec2(0.0, stepY * 1.0), 0.001, 0.999)).rgb
          + texture(colortex4, clamp(texCoord - vec2(0.0, stepY * 1.0), 0.001, 0.999)).rgb) * 0.194595;
    sum += (texture(colortex4, clamp(texCoord + vec2(0.0, stepY * 2.0), 0.001, 0.999)).rgb
          + texture(colortex4, clamp(texCoord - vec2(0.0, stepY * 2.0), 0.001, 0.999)).rgb) * 0.121622;
    sum += (texture(colortex4, clamp(texCoord + vec2(0.0, stepY * 3.0), 0.001, 0.999)).rgb
          + texture(colortex4, clamp(texCoord - vec2(0.0, stepY * 3.0), 0.001, 0.999)).rgb) * 0.054054;
    sum += (texture(colortex4, clamp(texCoord + vec2(0.0, stepY * 4.0), 0.001, 0.999)).rgb
          + texture(colortex4, clamp(texCoord - vec2(0.0, stepY * 4.0), 0.001, 0.999)).rgb) * 0.016216;

    bloomVert = vec4(max(sum, vec3(0.0)), 1.0);
}
