// Colour space transform: camera curve -> light -> other gamut -> tone curve -> screen curve. The constants come from Transform.kt.
uniform int  cIn, cOut;             // kind of curve: 0 linear, 1 log, 2 sRGB, 3 gamma, 4 HLG, 5 PQ
uniform vec4 cInA, cInB, cOutA, cOutB;  // log: A = (a, b, c, d), B = (cut, toe kind, e, f). gamma: A.x
uniform float cOutLow;              // light at the cut of the output log
uniform mat3 cMat;
uniform float cExp;                 // exposure, as a factor on light
uniform int  cTone;                 // 0 none, 1 normal screen, 2 HLG, 3 PQ
uniform vec3 cToneK;                // s, p, scale of the tone curve

const float HA = 0.17883277, HB = 0.28466892, HC = 0.55991073;
const float P1 = 0.1593017578125, P2 = 78.84375, Q1 = 0.8359375, Q2 = 18.8515625, Q3 = 18.6875;
const float HLGG = 0.38 * 0.38 / 3.0 / 0.18, PQN = 26.0 / 0.18;

vec3 toLight(vec3 v) {
    if (cIn == 0) return v;
    if (cIn == 1) {
        vec3 hi = (exp2((v - cInA.w) / cInA.z) - cInA.y) / cInA.x, lo;
        if (cInB.y < 0.5) lo = (v - cInB.w) * cInB.z;
        else if (cInB.y < 1.5) lo = cInB.w + sqrt(max(v, 0.0) * cInB.z);
        else { vec3 t = v * cInB.z; lo = t * t * t - cInB.w; }
        return mix(lo, hi, vec3(greaterThanEqual(v, vec3(cInB.x))));
    }
    vec3 a = abs(v), s = sign(v);
    if (cIn == 2) return s * mix(pow((a + 0.055) / 1.055, vec3(2.4)), a / 12.92, vec3(lessThanEqual(a, vec3(0.04045))));
    if (cIn == 3) return s * pow(a, vec3(cInA.x));
    if (cIn == 4) return mix((exp((v - HC) / HA) + HB) / 12.0, v * v / 3.0, vec3(lessThanEqual(v, vec3(0.5)))) / HLGG;
    vec3 p = pow(max(v, 0.0), vec3(1.0 / P2));
    return pow(max(p - Q1, 0.0) / (Q2 - Q3 * p), vec3(1.0 / P1)) * 10000.0 / PQN;
}

vec3 fromLight(vec3 x) {
    if (cOut == 0) return x;
    if (cOut == 1) {
        vec3 hi = cOutA.z * log2(max(cOutA.x * x + cOutA.y, 1e-6)) + cOutA.w, lo;
        if (cOutB.y < 0.5) lo = x / cOutB.z + cOutB.w;
        else if (cOutB.y < 1.5) { vec3 t = max(x - cOutB.w, 0.0); lo = t * t / cOutB.z; }
        else lo = sign(x + cOutB.w) * pow(abs(x + cOutB.w), vec3(1.0 / 3.0)) / cOutB.z;
        return mix(lo, hi, vec3(greaterThanEqual(x, vec3(cOutLow))));
    }
    vec3 a = abs(x), s = sign(x);
    if (cOut == 2) return s * mix(1.055 * pow(a, vec3(1.0 / 2.4)) - 0.055, 12.92 * a, vec3(lessThanEqual(a, vec3(0.0031308))));
    if (cOut == 3) return s * pow(a, vec3(1.0 / cOutA.x));
    if (cOut == 4) { vec3 e = max(x * HLGG, 0.0); return mix(HA * log(max(12.0 * e - HB, 1e-6)) + HC, sqrt(3.0 * e), vec3(lessThanEqual(e, vec3(1.0 / 12.0)))); }
    vec3 y = pow(max(x * PQN / 10000.0, 0.0), vec3(P1));
    return pow((Q1 + Q2 * y) / (1.0 + Q3 * y), vec3(P2));
}

// Colours outside the target gamut have a negative part. They are pulled towards grey just far enough, which keeps their hue.
vec3 intoGamut(vec3 x) {
    float y = max(dot(x, vec3(0.2126, 0.7152, 0.0722)), 0.0), m = min(x.r, min(x.g, x.b));
    if (m >= 0.0) return x;
    return y + (x - y) * (y / max(y - m, 1e-6));
}

vec3 toneOne(vec3 x) { x = max(x, 0.0); return min(cToneK.z * pow(x / (x + cToneK.x), vec3(cToneK.y)), 1.0); }

vec3 tonemap(vec3 x) {
    if (cTone == 0) return x;
    x = intoGamut(x);
    if (cTone == 1) {
        // Each channel on its own washes bright colours out softly, brightness alone keeps them too strong: half way looks natural.
        vec3 a = toneOne(x); float m = max(x.r, max(x.g, x.b)); vec3 b = m > 0.0 ? x / m * toneOne(vec3(m)).r : a;
        return mix(b, a, 0.7);
    }
    // HDR: everything up to a knee stays as it is, the rest bends towards the brightest value the format shows.
    float top = cTone == 2 ? 1.0 / HLGG : 1000.0 / PQN, knee = top * 0.5;
    float m = max(x.r, max(x.g, x.b)); if (m <= knee) return x;
    float r = (m - knee) / (top - knee), n = knee + (top - knee) * r / (1.0 + r);
    return x * (n / m);
}

vec3 cst(vec3 v) { return fromLight(tonemap(cMat * (toLight(v) * cExp))); }
