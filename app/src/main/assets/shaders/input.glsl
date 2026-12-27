// First step: takes the photo or video frame, turns and crops it, and writes it as the picture the nodes work on.
in vec2 uv; out vec4 color;
uniform SRC uIn;                            // photo (sampler2D) or video frame (samplerExternalOES)
uniform mat4 uTex;                          // picture position -> position in the source
uniform int uCst;                           // transform here
uniform vec3 uGain;                         // white balance and exposure on the written values, when nothing is transformed
uniform highp sampler3D uLut; uniform int uHasLut;
void main() {
    vec3 c = texture(uIn, (uTex * vec4(uv, 0.0, 1.0)).xy).rgb;
    if (uHasLut == 1) { float n = float(textureSize(uLut, 0).x); c = texture(uLut, (clamp(c, 0.0, 1.0) * (n - 1.0) + 0.5) / n).rgb; }
    if (uCst == 1) c = cst(c); else c *= uGain;
    color = vec4(c, 1.0);
}
