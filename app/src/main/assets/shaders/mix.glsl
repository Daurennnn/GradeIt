// The mixers of the node tree: puts two pictures, or two keys, together.
in vec2 uv; out vec4 color;
uniform sampler2D uA, uB;                   // the pictures so far, and the next one; alpha = what its node has selected
uniform sampler2D uC;                       // the picture both come from
uniform int uJoin, uMix, uInv;              // 1 = parallel, 2 = layer, 3 to 5 = keys: any, all, first without the others; 6 and 7 = only to look at a selection
float lum(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }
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
void main() {
    vec4 a = texture(uA, uv), b = texture(uB, uv);
    if (uJoin >= 6) { float k = uJoin == 6 ? a.r : 1.0; float o = clamp(b.a, 0.0, 1.0); color = vec4(vec3(k * (uInv == 1 ? 1.0 - o : o)), 1.0); return; }
    if (uJoin >= 3) { color = vec4(a.rgb, uJoin == 3 ? max(a.a, b.a) : uJoin == 4 ? a.a * b.a : a.a * (1.0 - clamp(b.a, 0.0, 1.0))); return; }
    // Parallel: the changes of both are added. Layer: b lies on a where b's node has selected something.
    if (uJoin == 1) color = vec4(a.rgb + b.rgb - texture(uC, uv).rgb, max(a.a, b.a));
    else color = vec4(mix(a.rgb, blend(a.rgb, b.rgb), clamp(b.a, 0.0, 1.0)), max(a.a, b.a));
}
