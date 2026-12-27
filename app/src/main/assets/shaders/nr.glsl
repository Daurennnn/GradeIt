// Noise reduction: averages neighbours that look alike. Colour noise is coarse, so it is searched wider and judged by brightness and colour together.
in vec2 uv; out vec4 color;
uniform sampler2D uIn; uniform vec2 uPix;
const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);
void main() {
    vec4 c4 = texture(uIn, uv); vec3 c = c4.rgb; float y = dot(c, LUMA); float st = 1.0 + 1.6 * P_NR_RADIUS;
    // The middle of 3 x 3 is compared, so single specks don't decide.
    vec3 m = vec3(0.0); for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) m += texture(uIn, uv + vec2(i, j) * uPix * st).rgb; m /= 9.0; float my = dot(m, LUMA);
    float sl = 0.004 + 0.06 * P_NR_LUM * P_NR_LUM, sc = 0.01 + 0.10 * P_NR_CHROMA; float ly = 0.0, lw = 0.0; vec3 cc = vec3(0.0); float cw = 0.0;
    for (int j = -3; j <= 3; j++) for (int i = -3; i <= 3; i++) {
        vec3 q = texture(uIn, uv + vec2(i, j) * uPix * st).rgb; float qy = dot(q, LUMA); float g = exp(-float(i * i + j * j) / 9.0);
        float a = g * exp(-(qy - my) * (qy - my) / (2.0 * sl * sl)); ly += a * qy; lw += a;
        vec3 r = texture(uIn, uv + vec2(i, j) * uPix * st * 2.0).rgb; float ry = dot(r, LUMA); vec3 d = (r - ry) - (m - my);
        float b = exp(-(ry - my) * (ry - my) / (8.0 * sc * sc) - dot(d, d) / (4.0 * sc * sc)); cc += b * (r - ry); cw += b; }
    float ny = P_NR_LUM > 0.0 ? mix(y, ly / max(lw, 1e-5), min(1.0, P_NR_LUM * 2.0)) : y; vec3 nc = P_NR_CHROMA > 0.0 ? mix(c - y, cc / max(cw, 1e-5), min(1.0, P_NR_CHROMA * 2.0)) : c - y;
    color = vec4(ny + nc, c4.a);
}
