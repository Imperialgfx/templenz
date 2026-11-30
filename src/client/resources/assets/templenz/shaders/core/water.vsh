#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:globals.glsl>
//? if >=26.3 {
/*#moj_import <minecraft:terrainglobals.glsl>
#ifndef MULTIDRAW_TERRAIN
#include <minecraft:chunksection.glsl>
#endif
*///?} else {
#moj_import <minecraft:chunksection.glsl>
//?}
#moj_import <minecraft:projection.glsl>
#moj_import <templenz:sample_lightmap.glsl>

layout(std140) uniform WaterConfig {
    vec4 Look;
    vec4 Flags;
    vec4 Sun;
    vec4 Sky;
    vec4 Camera;
    mat4 ViewProj;
    mat4 InvViewProj;
};

//? if >=26.3 {
/*layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV2;
#ifdef MULTIDRAW_TERRAIN
layout(location = 4) in ivec3 ChunkPosition;
layout(location = 5) in float ChunkVisibility;
#endif
*///?} else {
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
//?}

//? if >=26.3 {
/*#ifndef OIT_ALPHA_ONLY
uniform sampler2D Sampler2;
#endif
*///?} else {
uniform sampler2D Sampler2;
//?}

out float sphericalVertexDistance;
out float cylindricalVertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
out vec3 relPos;
out vec4 tint;
out vec3 lightColor;
flat out float waterKind;
flat out vec2 flowDir;
//? if >=26.3 {
/*out float chunkVisibility;
*///?}

float swell(vec2 p, float t) {
    float h = sin(dot(p, vec2(0.38, 0.21)) + t * 1.1) * 0.5;
    h += sin(dot(p, vec2(-0.27, 0.46)) + t * 1.4) * 0.3;
    h += sin(dot(p, vec2(0.71, -0.53)) + t * 2.1) * 0.14;
    h += sin(dot(p, vec2(-0.93, -0.88)) + t * 2.9) * 0.06;
    return h;
}

void main() {
    vec3 pos = Position + (ChunkPosition - CameraBlockPos) + CameraOffset;
    //? if >=26.3 {
    /*
    chunkVisibility = mix(1.0, ChunkVisibility, clamp((length(pos) - 16.0) / 16.0, 0.0, 1.0));
    *///?}
    int tag = int(Color.a * 255.0 + 0.5);
    vec4 color = Color;
    waterKind = 0.0;
    flowDir = vec2(0.0);
    if (tag == 224) {
        waterKind = 1.0;
    } else if (tag >= 192 && tag < 224) {
        waterKind = 2.0;
        float a = float(tag - 192) / 32.0 * 6.2831853;
        flowDir = vec2(cos(a), sin(a));
    } else if (tag == 160) {
        waterKind = 3.0;
    } else if (tag == 150) {
        waterKind = 4.0;
    }
    if (waterKind > 0.0) {
        color.a = 1.0;
        if (Look.z > 0.0 && fract(Position.y) > 0.02 && waterKind < 2.5) {
            vec2 world = pos.xz + Camera.xz;
            float amp = 0.07 * Look.z * Look.y * (1.0 + Sky.a * 0.6);
            pos.y += (swell(world, Look.x) - 0.5) * amp;
        }
    }
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    //? if >=26.3 {
    /*#ifdef OIT_ALPHA_ONLY
    lightColor = vec3(1.0);
    vertexColor = color;
    #else
    lightColor = sample_lightmap(Sampler2, UV2).rgb;
    vertexColor = color * sample_lightmap(Sampler2, UV2);
    #endif
    *///?} else {
    lightColor = sample_lightmap(Sampler2, UV2).rgb;
    vertexColor = color * sample_lightmap(Sampler2, UV2);
    //?}
    texCoord0 = UV0;
    relPos = pos;
    tint = color;
}
