#version 330

//? if >=26 {
#define SCENE_DEPTH(d) (d)
//?} else {
/*#define SCENE_DEPTH(d) (1.0 - (d))
*///?}

#moj_import <templenz:noise.glsl>

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;

layout(std140) uniform FilterConfig {
    vec4 GradeA;
    vec4 GradeB;
    vec4 TintCol;
    vec4 Extra;
};

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    vec3 original = c;
    float sky = SCENE_DEPTH(texture(DepthSampler, texCoord).r) <= 0.0 ? Extra.x : 0.0;
    float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = mix(vec3(l), c, max(0.0, 1.0 + GradeA.z));
    c *= vec3(1.0 + 0.22 * GradeA.w, 1.0 + 0.04 * GradeA.w, 1.0 - 0.25 * GradeA.w);
    float tl = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = mix(c, tl * TintCol.rgb * 1.6, GradeB.x);
    c = clamp(c, 0.0, 1.0);
    vec3 s = c * c * (3.0 - 2.0 * c);
    c = GradeA.y >= 0.0 ? mix(c, s, GradeA.y * 1.6) : mix(c, vec3(0.5), -GradeA.y * 0.8);
    c += GradeA.x;
    c = mix(c, original, sky);
    vec2 d = (texCoord - 0.5) * vec2(TintCol.a, 1.0);
    float v = smoothstep(0.35, 1.05, length(d) * 1.25);
    c *= 1.0 - GradeB.y * v * 0.85;
    float n = hashGrain(gl_FragCoord.xy + fract(GradeB.w * 13.7) * 917.0) - 0.5;
    c += n * GradeB.z * 0.12;
    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
