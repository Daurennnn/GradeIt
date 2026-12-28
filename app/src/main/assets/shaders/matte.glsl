// A picture from a file as a selection: white = selected. Black in between = partly.
in vec2 uv; out vec4 color;
uniform sampler2D uIn; uniform vec2 uTile;
uniform int uInv;
void main() { float k = texture(uIn, vec2(uv.x, uTile.x + uv.y * uTile.y)).r; color = vec4(vec3(0.0), uInv == 1 ? 1.0 - k : k); }
