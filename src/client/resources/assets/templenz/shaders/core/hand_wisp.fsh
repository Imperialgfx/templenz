#version 330

//? if >=26 {
#define SCENE_DEPTH(d) (d)
//?} else {
/*#define SCENE_DEPTH(d) (1.0 - (d))
*///?}

#moj_import <minecraft:globals.glsl>
#moj_import <templenz:noise.glsl>

uniform sampler2D DepthSampler;
uniform sampler2D TrailSampler;

layout(std140) uniform HandWisp {
    vec4 Colour;
    vec4 Params;
    vec4 Extra;
};

in vec2 texCoord;

out vec4 fragColor;

float trail(vec2 uv) {
    return texture(TrailSampler, uv).r;
}

void main() {
    vec2 px = Params.xy;
    float h = trail(texCoord);
    bool hand = SCENE_DEPTH(texture(DepthSampler, texCoord).r) > 0.0;

    vec2 d = px * 2.0;
    float gx = trail(texCoord + vec2(d.x, 0.0)) - trail(texCoord - vec2(d.x, 0.0));
    float gy = trail(texCoord + vec2(0.0, d.y)) - trail(texCoord - vec2(0.0, d.y));
    float edge = length(vec2(gx, gy));
    float lines = smoothstep(0.05, 0.45, edge);

    float blur = 0.0;
    for (int i = 0; i < 12; i++) {
        float a = float(i) * 6.2831853 / 12.0;
        blur += trail(texCoord + vec2(cos(a), sin(a)) * px * 8.0);
        blur += trail(texCoord + vec2(cos(a + 0.26), sin(a + 0.26)) * px * 18.0) * 0.5;
    }
    blur /= 18.0;

    vec3 colour = Colour.rgb;
    vec3 hot = mix(colour, vec3(1.0, 0.97, 0.88), 0.45);
    vec2 slope = vec2(gx, gy);
    vec2 across = length(slope) > 1e-4 ? normalize(slope) : vec2(0.0, 1.0);
    vec2 alongDir = vec2(-across.y, across.x);
    vec2 sp = texCoord / px;
    float t = GameTime * 1200.0;
    float streak = noise(vec2(dot(sp, across) * 0.09, dot(sp, alongDir) * 0.012 - t * 0.6));
    streak = 0.55 + 0.9 * smoothstep(0.25, 0.85, streak);
    float sheet = hand ? 0.0 : h * 0.26 * streak * Extra.x;
    float glow = (hand ? 0.0 : blur) * 0.9 * Params.z * mix(1.0, Extra.x, 0.5);
    vec3 light = colour * (sheet + glow) + hot * lines * (0.55 + 0.45 * sqrt(max(h, 0.0))) * 1.5;
    fragColor = vec4(light * Colour.a, 1.0);
}
