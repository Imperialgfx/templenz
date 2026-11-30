#version 330

uniform sampler2D InSampler;

layout(std140) uniform FrostConfig {
    vec4 Frost;
};

in vec2 texCoord;

out vec4 fragColor;

vec2 texel;

vec3 at(vec2 uv) {
#ifdef QUARTER
    vec2 v = vec2(0.0, texel.y);
    return 0.5 * (texture(InSampler, uv - v).rgb + texture(InSampler, uv + v).rgb);
#else
    return texture(InSampler, uv).rgb;
#endif
}

void main() {
    texel = 1.0 / vec2(textureSize(InSampler, 0));
#ifdef HORIZONTAL
    vec2 dir = vec2(texel.x * Frost.x, 0.0);
#else
    vec2 dir = vec2(0.0, texel.y * Frost.y);
#endif
    vec3 sum = at(texCoord);
    float total = 1.0;
    for (int i = 1; i <= 6; i++) {
        float w = exp(-float(i * i) / 18.0);
        sum += (at(texCoord + dir * float(i)) + at(texCoord - dir * float(i))) * w;
        total += 2.0 * w;
    }
    fragColor = vec4(sum / total, 1.0);
}
