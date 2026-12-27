// Gaussian blur in one direction. Run twice, across and down. Large blurs run on a smaller copy.
in vec2 uv; out vec4 color;
uniform sampler2D uIn; uniform vec2 uStep; uniform float uSigma;
void main() {
    vec4 s = texture(uIn, uv); float w = 1.0; int n = int(ceil(uSigma * 2.5));
    for (int i = 1; i <= n && i <= 24; i++) { float g = exp(-0.5 * float(i * i) / (uSigma * uSigma)); s += g * (texture(uIn, uv + uStep * float(i)) + texture(uIn, uv - uStep * float(i))); w += 2.0 * g; }
    color = s / w;
}
