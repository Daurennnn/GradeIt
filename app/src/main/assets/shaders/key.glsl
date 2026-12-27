// The selection of a node: qualifier times power windows. Result in red.
in vec2 uv; out vec4 color;
uniform sampler2D uIn, uMask;               // uMask: drawn polygons, one per colour channel
uniform vec2 uSize;
uniform vec2 uTile;                         // large photos are made in strips: top and height of this strip in the whole picture
uniform int uWins;
uniform vec4 uWinA[8], uWinB[8];            // A: x, y, w, h (w and h as shares of the height); B: turn, softness, opacity, shape
uniform ivec4 uWinC[8];                     // invert, subtract, mask channel, -
float lum(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }

// 1 between lo and hi, fading over s outside of it. A limit at the end of the scale has no fading.
float band(float x, float lo, float hi, float s) { return (lo <= 0.0 ? 1.0 : smoothstep(lo - s - 1e-4, lo, x)) * (hi >= 1.0 ? 1.0 : 1.0 - smoothstep(hi, hi + s + 1e-4, x)); }

float qualifier(vec3 c) {
    float a = max(c.r, max(c.g, c.b)), i = min(c.r, min(c.g, c.b)), d = a - i, h = 0.0, k = 1.0;
    if (d > 1e-5) h = fract((a == c.r ? (c.g - c.b) / d : a == c.g ? 2.0 + (c.b - c.r) / d : 4.0 + (c.r - c.g) / d) / 6.0);
    float s = d / max(a, 1e-4);
    if (P_Q_HUEW < 359.0) { float e = abs(h * 360.0 - P_Q_HUE); e = min(e, 360.0 - e); k *= 1.0 - smoothstep(P_Q_HUEW * 0.5, P_Q_HUEW * 0.5 + P_Q_HUES + 0.1, e); k *= smoothstep(0.02, 0.08, s); }
    k *= band(s, P_Q_SATL, P_Q_SATH, P_Q_SATS) * band(lum(c), P_Q_LUML, P_Q_LUMH, P_Q_LUMS);
    return k;
}

float window(int n) {
    vec2 uv = vec2(uv.x, uTile.x + uv.y * uTile.y);
    vec4 a = uWinA[n], b = uWinB[n]; float asp = uSize.x / uSize.y; vec2 p = (uv - a.xy) * vec2(asp, 1.0); float t = radians(b.x), s = max(b.y, 0.0005), k;
    vec2 q = vec2(p.x * cos(t) + p.y * sin(t), -p.x * sin(t) + p.y * cos(t)); int shape = int(b.w);
    if (shape == 0) { float r = length(q / max(a.zw, 1e-4)); float e = s / max(min(a.z, a.w), 1e-3); k = 1.0 - smoothstep(1.0 - e * 0.5, 1.0 + e * 0.5, r); }
    else if (shape == 1) { vec2 d = abs(q) - a.zw; float r = length(max(d, 0.0)) + min(max(d.x, d.y), 0.0); k = 1.0 - smoothstep(-s * 0.5, s * 0.5, r); }
    else if (shape == 2) k = 1.0 - smoothstep(-s - 0.001, s + 0.001, q.y);
    else k = texture(uMask, uv)[uWinC[n].z];
    return (uWinC[n].x == 1 ? 1.0 - k : k) * b.z;
}

void main() {
    float k = 1.0;
    if (P_Q_ON > 0.5) { k = qualifier(max(texture(uIn, uv).rgb, 0.0)); k = smoothstep(P_Q_BLACK * 0.5, 1.0 - P_Q_WHITE * 0.5, k); if (P_Q_INV > 0.5) k = 1.0 - k; }
    if (uWins > 0) { float w = 0.0; bool any = false;
        for (int n = 0; n < uWins; n++) if (uWinC[n].y == 0) { w = max(w, window(n)); any = true; }
        if (!any) w = 1.0;
        for (int n = 0; n < uWins; n++) if (uWinC[n].y == 1) w *= 1.0 - window(n);
        k *= w; }
    color = vec4(k, k, k, 1.0);
}
