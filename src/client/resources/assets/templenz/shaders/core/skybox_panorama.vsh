#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

out vec3 direction;
out vec4 vertexColor;
out vec2 texCoord;

void main() {
    //? if >=26.3 {
    /*int corner = gl_VertexIndex;
    *///?} else {
    int corner = gl_VertexID;
    //?}
    vec2 uv = vec2((corner << 1) & 2, corner & 2);
    gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0);
    texCoord = uv;
    direction = vec3(0.0, 1.0, 0.0);
    vertexColor = vec4(1.0);
}
