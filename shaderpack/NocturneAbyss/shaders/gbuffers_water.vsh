#version 330 compatibility

out vec2 texCoord;
out vec2 lmCoord;
out vec4 vertColor;
out vec3 viewNormal;
out vec3 viewPosOut;
out vec3 worldPosRel;

uniform mat4 gbufferModelViewInverse;

void main() {
    gl_Position = ftransform();
    texCoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lmCoord = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    vertColor = gl_Color;
    viewNormal = normalize(gl_NormalMatrix * gl_Normal);
    vec4 vp = gl_ModelViewMatrix * gl_Vertex;
    viewPosOut = vp.xyz;
    worldPosRel = (gbufferModelViewInverse * vp).xyz;
}
