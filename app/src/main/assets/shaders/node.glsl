// One node: every correction in the order they are listed in main(). uP[] holds the controls (names: Params.kt).
in vec2 uv; out vec4 color;                 // uv: 0..1 over the whole picture, y down
uniform sampler2D uIn;                      // picture coming in, alpha = key of the node before
uniform sampler2D uUnder;                   // result of the node before, for parallel and layer nodes
uniform sampler2D uSmall, uWide;            // the picture slightly and widely blurred
uniform sampler2D uKey;                     // selection of this node
uniform sampler2D uCurves, uWarp;
uniform highp sampler3D uLut;
uniform int uCurveBits, uJoin, uMix, uHasKey, uHasLut, uHasWarp, uFrame;
uniform float uStop;                        // how much the signal changes per stop of light; 0 = not a log picture
uniform vec2 uSize;                         // size of the whole picture in pixels
uniform vec2 uTile;                         // large photos are made in strips: top and height of this strip in the whole picture
const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

float lum(vec3 c) { return dot(c, LUMA); }
vec3 curve(float x, float row) { return texture(uCurves, vec2((clamp(x, 0.0, 1.0) * 1023.0 + 0.5) / 1024.0, (row + 0.5) / 3.0)).rgb; }
vec4 curve4(float x, float row) { return texture(uCurves, vec2((clamp(x, 0.0, 1.0) * 1023.0 + 0.5) / 1024.0, (row + 0.5) / 3.0)); }
bool has(int i) { return (uCurveBits >> i & 1) == 1; }

// Colour as brightness, and a flat colour plane whose angle is the hue and whose length is the saturation.
vec3 toPlane(vec3 c) { float y = lum(c); return vec3(y, (c.b - y) / 1.8556, (c.r - y) / 1.5748); }
vec3 fromPlane(vec3 p) { float r = p.x + 1.5748 * p.z, b = p.x + 1.8556 * p.y; return vec3(r, (p.x - LUMA.r * r - LUMA.b * b) / LUMA.g, b); }
// Hue as on the usual circle (red 0, green 1/3, blue 2/3), saturation 0..1
vec2 hueSat(vec3 c) {
    float a = max(c.r, max(c.g, c.b)), i = min(c.r, min(c.g, c.b)), d = a - i;
    if (d < 1e-5) return vec2(0.0);
    float h = a == c.r ? (c.g - c.b) / d : a == c.g ? 2.0 + (c.b - c.r) / d : 4.0 + (c.r - c.g) / d;
    return vec2(fract(h / 6.0), clamp(d / max(a, 1e-4), 0.0, 1.0));
}
vec3 satur(vec3 c, float s) { float y = lum(c); return y + (c - y) * s; }
vec3 turn(vec3 c, float a) { vec3 p = toPlane(c); float s = sin(a), k = cos(a); return fromPlane(vec3(p.x, p.y * k - p.z * s, p.y * s + p.z * k)); }

// Exposure in stops: a log picture shifts, a normal one is multiplied.
vec3 stops(vec3 c, vec3 e) { return uStop > 0.0 ? c + e * uStop : c * exp2(e / 2.4); }

// A wheel's ball: right = blue, up = red, like on the vectorscope. Green balances the two, so brightness stays (Wheel.kt does the same).
vec3 ball(vec2 b) { return vec3(b.y, -(0.2126 * b.y + 0.0722 * b.x) / 0.7152, b.x); }

float softClip(float x) {
    float lo = P_CLIP_LOW, hi = P_CLIP_HIGH;
    if (hi > 0.0 && x > 1.0 - hi) { float t = (x - (1.0 - hi)) / hi; x = 1.0 - hi + hi * (1.0 - exp(-t)) ; }
    if (lo > 0.0 && x < lo) { float t = (lo - x) / lo; x = lo - lo * (1.0 - exp(-t)); }
    return x;
}

// Contrast around the pivot: steeper in the middle, but black and white stay where they are.
float contrast(float x, float p, float c) {
    if (c <= 1.0) return p + (x - p) * c;
    if (x > p) { float t = (x - p) / max(1.0 - p, 1e-3); return p + (1.0 - p) * c * t / (1.0 + (c - 1.0) * t); }
    float t = (p - max(x, 0.0)) / max(p, 1e-3); return p - p * c * t / (1.0 + (c - 1.0) * t) + min(x, 0.0);
}

float hash(vec3 p) { p = fract(p * vec3(0.1031, 0.1030, 0.0973)); p += dot(p, p.yxz + 33.33); return fract((p.x + p.y) * p.z); }
float noise(vec2 p, float t) { vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(vec3(i, t)), hash(vec3(i + vec2(1, 0), t)), f.x), mix(hash(vec3(i + vec2(0, 1), t)), hash(vec3(i + vec2(1, 1), t)), f.x), f.y) - 0.5; }

vec3 blend(vec3 a, vec3 b) {                // a below, b above
    if (uMix == 1) return a + b;
    if (uMix == 2) return a - b;
    if (uMix == 3) return a * b;
    if (uMix == 4) return 1.0 - (1.0 - a) * (1.0 - b);
    if (uMix == 5) return mix(2.0 * a * b, 1.0 - 2.0 * (1.0 - a) * (1.0 - b), step(0.5, a));
    if (uMix == 6) return mix(2.0 * a * b + a * a * (1.0 - 2.0 * b), sqrt(max(a, 0.0)) * (2.0 * b - 1.0) + 2.0 * a * (1.0 - b), step(0.5, b));
    if (uMix == 7) return min(a, b);
    if (uMix == 8) return max(a, b);
    if (uMix == 9) return abs(a - b);
    if (uMix == 10) return b + lum(a) - lum(b);
    if (uMix == 11) return a + lum(b) - lum(a);
    return b;
}

vec3 correct(vec3 c) {
    vec3 small = texture(uSmall, uv).rgb;
    vec2 at = vec2(uv.x, uTile.x + uv.y * uTile.y);     // place in the whole picture
    // Blur, sharpen, midtone detail, mist
    if (P_FRINGE != 0.0) { vec2 d = (at - 0.5) * P_FRINGE * 0.006; c.r = texture(uIn, uv + d).r; c.b = texture(uIn, uv - d).b; }
    if (P_BLUR > 0.0) c = small;
    if (P_SHARPEN > 0.0) { vec3 d = c - small; c += lum(d) * P_SHARPEN * 1.5; }
    if (P_DETAIL != 0.0 || P_DEHAZE != 0.0) { vec3 w = texture(uWide, uv).rgb; float l = lum(c); float m = smoothstep(0.02, 0.3, l) * (1.0 - smoothstep(0.7, 0.98, l));
        c += (l - lum(w)) * P_DETAIL * m * 0.9;
        if (P_DEHAZE != 0.0) { float haze = min(w.r, min(w.g, w.b)) * 0.55 * P_DEHAZE; c = (c - haze) / max(1.0 - haze, 0.2); c = satur(c, 1.0 + 0.25 * P_DEHAZE); } }
    // Primaries
    if (P_EXPOSURE != 0.0) c = stops(c, vec3(P_EXPOSURE));
    if (P_TEMP != 0.0 || P_TINT != 0.0) { vec3 k = vec3(P_TEMP * 0.35 + P_TINT * 0.12, -P_TINT * 0.24, -P_TEMP * 0.35 + P_TINT * 0.12); float y = lum(c); c = uStop > 0.0 ? c + k * 0.25 : c * (1.0 + k * 0.8); c += (y - lum(c)); }
    vec3 lift = vec3(P_LIFT_R, P_LIFT_G, P_LIFT_B), gamma = vec3(P_GAMMA_R, P_GAMMA_G, P_GAMMA_B), gain = vec3(P_GAIN_R, P_GAIN_G, P_GAIN_B), off = vec3(P_OFF_R, P_OFF_G, P_OFF_B);
    vec3 b = c;
    c = c * gain + lift * (1.0 - c); c = sign(c) * pow(abs(c), exp2(-gamma * 1.6)); c += off;
    if (P_LUMMIX > 0.0 && b != c) c += (lum(b) - lum(c)) * P_LUMMIX * step(0.0001, length(vec4(lift, 0) ) + length(gamma) + length(gain - 1.0) + length(off));
    c = c * P_GAIN_Y + P_LIFT_Y * (1.0 - c); if (P_GAMMA_Y != 0.0) c = sign(c) * pow(abs(c), vec3(exp2(-P_GAMMA_Y * 1.6))); c += P_OFF_Y;
    if (P_CONTRAST != 1.0) c = vec3(contrast(c.r, P_PIVOT, P_CONTRAST), contrast(c.g, P_PIVOT, P_CONTRAST), contrast(c.b, P_PIVOT, P_CONTRAST));
    if (P_SHADOWS != 0.0 || P_HIGHLIGHTS != 0.0) { float l = clamp(mix(lum(c), lum(texture(uWide, uv).rgb), 0.5), 0.0, 1.0);
        float s = (1.0 - smoothstep(0.0, 0.55, l)), h = smoothstep(0.45, 1.0, l); c = stops(c, vec3(P_SHADOWS * s * 1.6 + P_HIGHLIGHTS * h * 1.6)); }
    // Log wheels
    { vec3 s = vec3(P_LS_R, P_LS_G, P_LS_B) + P_LS_Y, m = vec3(P_LM_R, P_LM_G, P_LM_B) + P_LM_Y, h = vec3(P_LH_R, P_LH_G, P_LH_B) + P_LH_Y; float l = lum(c);
      float a = 1.0 - smoothstep(P_LOW_RANGE - 0.2, P_LOW_RANGE + 0.1, l), z = smoothstep(P_HIGH_RANGE - 0.05, P_HIGH_RANGE + 0.25, l); c += s * a + h * z + m * (1.0 - a) * (1.0 - z); }
    // HDR zones, by stops from middle grey (assuming grey at 0.4 of the signal when the picture isn't log)
    { float e = uStop > 0.0 ? (lum(c) - 0.4) / uStop : 2.4 * log2(max(lum(c), 1e-3) / 0.43);
      float w0 = 1.0 - smoothstep(-5.0, -3.5, e), w1 = 1.0 - smoothstep(-3.5, -1.0, e), w2 = 1.0 - smoothstep(-1.5, 1.0, e), w3 = smoothstep(-1.0, 1.5, e), w4 = smoothstep(1.0, 3.0, e), w5 = smoothstep(2.0, 4.5, e);
      vec3 x = (P_BLACK_E + ball(vec2(P_BLACK_X, P_BLACK_Y))) * w0 + (P_DARK_E + ball(vec2(P_DARK_X, P_DARK_Y))) * w1 + (P_SHADOW_E + ball(vec2(P_SHADOW_X, P_SHADOW_Y))) * w2
             + (P_LIGHT_E + ball(vec2(P_LIGHT_X, P_LIGHT_Y))) * w3 + (P_HIGH_E + ball(vec2(P_HIGH_X, P_HIGH_Y))) * w4 + (P_SPEC_E + ball(vec2(P_SPEC_X, P_SPEC_Y))) * w5;
      c = stops(c, x);
      float s = mix(1.0, P_BLACK_S, w0) * mix(1.0, P_DARK_S, w1) * mix(1.0, P_SHADOW_S, w2) * mix(1.0, P_LIGHT_S, w3) * mix(1.0, P_HIGH_S, w4) * mix(1.0, P_SPEC_S, w5); if (s != 1.0) c = satur(c, s); }
    // Curves
    if (has(0)) { float y = lum(c), n = curve4(y, 0.0).r + max(y - 1.0, 0.0) + min(y, 0.0); c += n - y; }
    if (has(1)) c.r = curve4(c.r, 0.0).g + max(c.r - 1.0, 0.0) + min(c.r, 0.0);
    if (has(2)) c.g = curve4(c.g, 0.0).b + max(c.g - 1.0, 0.0) + min(c.g, 0.0);
    if (has(3)) c.b = curve4(c.b, 0.0).a + max(c.b - 1.0, 0.0) + min(c.b, 0.0);
    c = vec3(softClip(c.r), softClip(c.g), softClip(c.b));
    if ((uCurveBits >> 4) != 0 || uHasWarp == 1) {
        vec2 hs = hueSat(max(c, 0.0)); float y = lum(c); float hue = 0.0, s = 1.0, l = 0.0, w = smoothstep(0.0, 0.12, hs.y);
        vec4 h = texture(uCurves, vec2(hs.x, 0.5));
        if (has(4)) hue += (h.r - 0.5) * w; if (has(5)) s *= mix(1.0, h.g * 2.0, w); if (has(6)) l += (h.b - 0.5) * w * hs.y;
        if (has(7)) s *= curve4(y, 1.0).a * 2.0; if (has(8)) s *= curve4(hs.y, 2.0).r * 2.0; if (has(9)) l += curve4(hs.y, 2.0).g - 0.5;
        if (uHasWarp == 1) { vec3 q = texture(uWarp, vec2(hs.x + 0.5 / 64.0, (hs.y * 63.0 + 0.5) / 64.0)).rgb; hue += q.r - 0.5; s *= q.g * 2.0; l += (q.b - 0.5) * hs.y; }
        if (hue != 0.0) c = turn(c, hue * 6.2831853); c = satur(c, s) + l;
    }
    // Saturation, colour boost (weak colours first), hue
    if (P_BOOST != 0.0) { float s = hueSat(max(c, 0.0)).y; c = satur(c, 1.0 + P_BOOST * (1.0 - s) * (1.0 - s) * (P_BOOST > 0.0 ? 1.2 : 1.0)); }
    if (P_SAT != 1.0) c = satur(c, P_SAT);
    if (P_HUE != 0.0) c = turn(c, radians(P_HUE));
    // RGB mixer
    if (P_MONO > 0.0) c = mix(c, vec3(dot(c, vec3(P_MIX_RR, P_MIX_RG, P_MIX_RB) == vec3(1, 0, 0) ? LUMA : vec3(P_MIX_RR, P_MIX_RG, P_MIX_RB))), P_MONO);
    else { float y = lum(c); c = vec3(dot(c, vec3(P_MIX_RR, P_MIX_RG, P_MIX_RB)), dot(c, vec3(P_MIX_GR, P_MIX_GG, P_MIX_GB)), dot(c, vec3(P_MIX_BR, P_MIX_BG, P_MIX_BB))); if (P_MIX_KEEP > 0.0) c += (y - lum(c)) * P_MIX_KEEP; }
    // LUT
    if (uHasLut == 1) { float n = float(textureSize(uLut, 0).x); vec3 q = clamp(c, 0.0, 1.0); vec3 t = texture(uLut, (q * (n - 1.0) + 0.5) / n).rgb; c = mix(c, t, P_LUT_MIX); }
    // Light that spreads: glow, halation, mist
    if (P_GLOW > 0.0 || P_HALATION > 0.0 || P_MIST > 0.0) { vec3 w = texture(uWide, uv).rgb; vec3 hot = max(w - 0.55, 0.0) / 0.45;
        c = 1.0 - (1.0 - min(c, 1.0)) * (1.0 - hot * P_GLOW * 0.6) + max(c - 1.0, 0.0);
        float ring = max(lum(hot) - max(lum(c) - 0.55, 0.0) * 0.6, 0.0); c += vec3(1.0, 0.22, 0.05) * ring * P_HALATION * 0.7;
        if (P_MIST > 0.0) c = mix(c, max(c, w) * 0.5 + w * 0.5, P_MIST * 0.6); }
    // Vignette and grain
    if (P_VIG != 0.0) { vec2 d = (at - 0.5) * vec2(min(uSize.x / uSize.y, 1.6), min(uSize.y / uSize.x, 1.6)) * 1.3; float r = length(d); float a = mix(0.25, 1.0, P_VIG_SIZE); float v = smoothstep(a, a + mix(0.05, 0.9, P_VIG_SOFT), r * 1.25); c = stops(c, vec3(P_VIG * v * 3.0)); }
    if (P_GRAIN > 0.0) { float k = max(uSize.x, uSize.y) / mix(3200.0, 900.0, P_GRAIN_SIZE); vec2 q = at * uSize / max(k, 1.0); float t = float(uFrame % 997); float l = clamp(lum(c), 0.0, 1.0);
        float g = noise(q, t) * 0.7 + noise(q * 0.5 + 17.0, t + 3.0) * 0.5; vec3 cg = vec3(noise(q + 91.0, t), noise(q + 47.0, t), noise(q + 23.0, t)); c += (g + (cg) * 0.35) * P_GRAIN * 0.28 * (0.25 + 1.1 * sqrt(l) * (1.0 - l)); }
    return c;
}

void main() {
    vec4 src = texture(uIn, uv); float key = uHasKey == 1 ? texture(uKey, uv).r : 1.0;
    if (uJoin == 3) key *= 1.0 - src.a;     // outside: what the node before has not selected
    vec3 c = correct(src.rgb); float k = key * P_KEY_GAIN;
    if (uJoin == 1) color = vec4(texture(uUnder, uv).rgb + (c - src.rgb) * k, key);
    else if (uJoin == 2) { vec3 a = texture(uUnder, uv).rgb; color = vec4(mix(a, blend(a, c), k), key); }
    else color = vec4(mix(src.rgb, c, k), key);
}
