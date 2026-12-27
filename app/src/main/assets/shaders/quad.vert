#version 300 es
// Two triangles over the whole target. uv: 0..1, y down, as in the picture.
out vec2 uv;
void main() { vec2 p = vec2(gl_VertexID & 1, gl_VertexID >> 1) * 1.0; uv = p; gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0); }
