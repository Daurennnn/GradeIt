// Last step: transform for the screen or file, then what only the person at the screen sees (selection, comparison, warnings).
in vec2 uv; out vec4 color;
uniform sampler2D uIn, uBefore, uKey;
uniform int uCst;                           // transform here
uniform highp sampler3D uLut; uniform int uHasLut;
uniform int uView;                          // 0 picture, 1 selection on grey, 2 selection black and white, 3 false colour, 4 clipping warning, 5 only dark, 6 only bright
uniform int uSplit;                         // 0 off, 1 left | right, 2 top | bottom
uniform float uAt;                          // where the line is
uniform float uDither;                      // one step of the target's bit depth
uniform vec2 uSize;
uniform int uFlip;                          // screens and video encoders count rows from the bottom
uniform vec4 uCrop;                         // part of the picture that is shown: x, y, w, h
float hash(vec2 p) { return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715)))); }
vec3 falseColour(float y) {
    if (y < 0.02) return vec3(0.35, 0.05, 0.55); if (y < 0.10) return vec3(0.1, 0.2, 0.9); if (y < 0.38) return vec3(y * 0.8);
    if (y < 0.46) return vec3(0.2, 0.75, 0.25); if (y < 0.52) return vec3(y); if (y < 0.60) return vec3(1.0, 0.6, 0.7); if (y < 0.85) return vec3(y);
    if (y < 0.95) return vec3(1.0, 0.95, 0.35); if (y < 0.99) return vec3(1.0, 0.5, 0.0); return vec3(1.0, 0.1, 0.1);
}
uniform int uRef;                           // the left side is a picture of another clip, already finished
uniform vec2 uRefFit;                       // fits it into this picture's shape
void main() {
    vec2 v = uFlip == 1 ? vec2(uv.x, 1.0 - uv.y) : uv; vec2 p = uCrop.xy + v * uCrop.zw; float s = uSplit == 1 ? v.x : v.y; bool before = uSplit > 0 && s < uAt;
    vec4 c4 = before ? texture(uBefore, p) : texture(uIn, p); vec3 c = c4.rgb;
    bool other = before && uRef == 1; if (other) c = texture(uBefore, (v - 0.5) * uRefFit + 0.5).rgb;
    if (uHasLut == 1 && !other) { float n = float(textureSize(uLut, 0).x); c = texture(uLut, (clamp(c, 0.0, 1.0) * (n - 1.0) + 0.5) / n).rgb; }
    if (uCst == 1 && !other) c = cst(c);
    float y = dot(c, vec3(0.2126, 0.7152, 0.0722)); vec3 raw = c;
    if (uView == 1) c = mix(vec3(y * 0.35 + 0.18), c, texture(uKey, p).r);
    if (uView == 2) c = vec3(texture(uKey, p).r);
    if (uView == 3) c = falseColour(y);
    if (uView >= 4) { float t = step(0.5, fract((gl_FragCoord.x + gl_FragCoord.y) / 14.0)); if (uView != 5 && max(raw.r, max(raw.g, raw.b)) >= 0.995) c = mix(c, vec3(1.0, 0.0, 0.0), t); if (uView != 6 && max(raw.r, max(raw.g, raw.b)) <= 0.004) c = mix(c, vec3(0.1, 0.3, 1.0), t); }
    if (uSplit > 0 && abs(s - uAt) * (uSplit == 1 ? uSize.x : uSize.y) < 1.0) c = vec3(1.0);
    color = vec4(clamp(c + (hash(gl_FragCoord.xy) - 0.5) * uDither, 0.0, 1.0), 1.0);
}
