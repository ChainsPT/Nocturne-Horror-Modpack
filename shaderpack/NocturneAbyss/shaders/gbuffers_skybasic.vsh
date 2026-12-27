#version 330 compatibility

out vec4 starData;

void main() {
    gl_Position = ftransform();
    bool isStar = (gl_Color.r == gl_Color.g && gl_Color.g == gl_Color.b && gl_Color.r > 0.0);
    starData = vec4(gl_Color.rgb, isStar ? 1.0 : 0.0);
}
