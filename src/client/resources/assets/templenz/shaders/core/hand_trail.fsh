#version 330

//? if >=26 {
#define SCENE_DEPTH(d) (d)
//?} else {
/*#define SCENE_DEPTH(d) (1.0 - (d))
*///?}

#moj_import <templenz:noise.glsl>

uniform sampler2D DepthSampler;
uniform sampler2D HistorySampler;

layout(std140) uniform HandTrail {
    vec4 Grip;
    vec4 Tip;
    vec4 Fade;
};

in vec2 texCoord;

out vec4 fragColor;

float handAt(vec2 uv) {
    if (uv.x < 0.0 || uv.y < 0.0 || uv.x > 1.0 || uv.y > 1.0) {
        return 0.0;
    }
    return SCENE_DEPTH(texture(DepthSampler, uv).r) > 0.0 ? 1.0 : 0.0;
}

void main() {
    vec2 aspect = vec2(Fade.w, 1.0);
    vec2 p = texCoord * aspect;
    vec2 g = Grip.xy * aspect;
    vec2 axis = Tip.xy * aspect - g;
    float along = clamp(dot(p - g, axis) / max(dot(axis, axis), 1e-6), -0.3, 1.3);
    vec2 motion = mix(Grip.zw, Tip.zw, along);

    float swept = handAt(texCoord);
    float keep = Fade.x > 0.0 ? Fade.x : 1.0;
    for (int i = 1; i <= 16; i++) {
        float s = float(i) / 16.0;
        float h = handAt(texCoord + motion * s);
        swept = max(swept, h * mix(1.0, keep, s));
    }

    float t = Fade.z;
    vec2 q = p * 18.0 + vec2(0.0, -t * 1.6);
    vec2 waver = vec2(noise(q) - 0.5, noise(q * 1.3 + 7.1) - 0.5) * Fade.y * 1.6;
    vec2 from = texCoord - vec2(0.0, Fade.y) + waver / aspect;
    float old = texture(HistorySampler, from).r * Fade.x;
    fragColor = vec4(max(old, swept), 0.0, 0.0, 1.0);
}
