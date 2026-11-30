#version 330

//? if >=26 {
#define SCENE_DEPTH(d) (d)
//?} else {
/*#define SCENE_DEPTH(d) (1.0 - (d))
*///?}

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;
uniform sampler2D HeightSampler;
uniform sampler2D SkySampler;

layout(std140) uniform PostConfig {
    mat4 ViewProj;
    mat4 InvViewProj;
    vec4 Camera;
    vec4 Wet;
    vec4 Impact;
    vec4 ImpactB;
    vec4 ImpactColor;
    vec4 Shock[4];
    vec4 ShockColor[4];
    vec4 ShockCfg;
    vec4 GroundA;
    vec4 GroundB;
    vec4 GroundCol;
    vec4 SunDir;
    vec4 Under;
    vec4 GroundMap;
    vec4 SkyRefl;
};

in vec2 texCoord;

#define DETAIL (GroundB.w > 0.0 ? GroundB.w : 1.0)

out vec4 fragColor;

const float TAU = 6.2831853;

vec3 worldAt(vec2 uv, float depth) {
    float z = Wet.w > 0.5 ? SCENE_DEPTH(depth) : SCENE_DEPTH(depth) * 2.0 - 1.0;
    vec4 p = InvViewProj * vec4(uv * 2.0 - 1.0, z, 1.0);
    return p.xyz / p.w;
}

float hash1(float n) {
    return fract(sin(n * 12.9898) * 43758.5453);
}

vec2 hash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

vec2 raindrops(vec2 p, float t, int layers) {
    vec2 total = vec2(0.0);
    for (int layer = 0; layer < 2; layer++) {
        if (layer >= layers) {
            break;
        }
        vec2 q = p * (layer == 0 ? 2.2 : 3.4) + float(layer) * 17.3;
        vec2 cell = floor(q);
        vec2 f = fract(q);
        for (int j = -1; j <= 1; j++) {
            for (int i = -1; i <= 1; i++) {
                vec2 c = cell + vec2(float(i), float(j));
                vec2 h = hash22(c);
                float phase = fract(t * (0.75 + 0.3 * h.y) + h.x * 7.13 + float(layer) * 0.37);
                vec2 d = f - (vec2(float(i), float(j)) + h);
                float r = length(d);
                float x = (r - phase * 0.85) * 16.0;
                float wave = sin(x * 3.14159) * exp(-x * x * 0.5);
                float fade = (1.0 - phase) * (1.0 - phase);
                total += d / max(r, 1e-3) * wave * fade;
            }
        }
    }
    return total * 0.22;
}

float wetMark(float a) {
    if (a < 0.235 || a > 0.465) {
        return 0.0;
    }
    return clamp(1.0 - (a - 0.25) / 0.2, 0.0, 1.0);
}

float groundTexel(vec2 t);

vec3 skyboxAt(vec3 r) {
    vec3 d = normalize(r);
    vec2 uv = vec2(atan(d.x, -d.z) / 6.2831853 + 0.5, acos(clamp(d.y, -1.0, 1.0)) / 3.14159265);
    return texture(SkySampler, uv).rgb;
}

float terrainTop(vec2 xz) {
    vec2 f = xz / 2.0 - 0.5;
    vec2 b = floor(f);
    vec2 w = f - b;
    float h00 = groundTexel(b);
    float h10 = groundTexel(b + vec2(1.0, 0.0));
    float h01 = groundTexel(b + vec2(0.0, 1.0));
    float h11 = groundTexel(b + vec2(1.0, 1.0));
    if (min(min(h00, h10), min(h01, h11)) < -1e8) {
        return -1e9;
    }
    return mix(mix(h00, h10, w.x), mix(h01, h11, w.x), w.y);
}

vec3 wetReflection(vec3 scene, vec2 uv, float depth, float mark) {
    vec3 P = worldAt(uv, depth);
    float dist = length(P);
    vec3 V = P / max(dist, 1e-4);
    vec2 tilt = vec2(0.0);
    bool fewRings = DETAIL < 0.6;
    float ringEnd = fewRings ? 24.0 : 40.0;
    if (Wet.z > 0.0 && dist < ringEnd) {
        float close = 1.0 - (fewRings ? smoothstep(10.0, 24.0, dist) : smoothstep(18.0, 40.0, dist));
        tilt = raindrops(P.xz + Camera.xz, Camera.w, fewRings ? 1 : 2) * Wet.z * close;
    }
    vec3 N = normalize(vec3(tilt.x, 1.0, tilt.y));
    vec3 R = reflect(V, N);
    float fresnel = Wet.y + (1.0 - Wet.y) * pow(1.0 - clamp(dot(N, -V), 0.0, 1.0), 5.0);

    float stepLen = max(0.12, dist * 0.015);
    float t = 0.0;
    vec3 hitColor = vec3(0.0);
    float found = 0.0;
    bool wasBehind = false;
    bool occluded = false;
    vec2 lastOn = uv;
    bool exited = false;
    float occLo = 0.0;
    float occHi = 0.0;
    int steps = int(64.0 * DETAIL + 0.5);
    float grow = DETAIL < 1.0 ? pow(1.08, 1.0 / DETAIL) : 1.08;
    float longest = 3.0 / DETAIL;
    for (int i = 0; i < 64; i++) {
        if (i >= steps) {
            break;
        }
        float prevT = t;
        t += stepLen;
        stepLen = min(stepLen * grow, longest);
        vec3 Q = P + R * t;
        vec4 c = ViewProj * vec4(Q, 1.0);
        if (c.w <= 0.05) {
            break;
        }
        vec2 s = c.xy / c.w * 0.5 + 0.5;
        if (s.x < 0.0 || s.y < 0.0 || s.x > 1.0 || s.y > 1.0) {
            exited = true;
            break;
        }
        lastOn = s;
        float d = SCENE_DEPTH(texture(DepthSampler, s).r);
        if (d <= 0.0) {
            wasBehind = false;
            continue;
        }
        float behind = length(Q) - length(worldAt(s, d));
        bool entered = behind > 0.0 && !wasBehind;
        bool crossed = entered && behind < clamp(stepLen * 1.6, 0.35, 2.5);
        wasBehind = behind > 0.0;
        if (entered && !crossed && !occluded && behind < max(1.5, stepLen * 3.0)) {
            occluded = true;
            occLo = prevT;
            occHi = t;
        }
        if (crossed) {
            float lo = prevT;
            float hi = t;
            for (int k = 0; k < 6; k++) {
                float mid = (lo + hi) * 0.5;
                vec3 M = P + R * mid;
                vec4 mc = ViewProj * vec4(M, 1.0);
                vec2 ms = mc.xy / mc.w * 0.5 + 0.5;
                float md = SCENE_DEPTH(texture(DepthSampler, ms).r);
                if (md > 0.0 && length(M) > length(worldAt(ms, md))) {
                    hi = mid;
                    s = ms;
                } else {
                    lo = mid;
                }
            }
            vec2 edge = min(s, 1.0 - s);
            found = smoothstep(0.0, 0.08, min(edge.x, edge.y)) * (1.0 - smoothstep(60.0, 120.0, t));
            hitColor = texture(InSampler, s).rgb;
            break;
        }
    }
    if (found <= 0.0 && occluded) {
        float lo = occLo;
        float hi = occHi;
        vec2 s = vec2(-1.0);
        for (int k = 0; k < 6; k++) {
            float mid = (lo + hi) * 0.5;
            vec3 M = P + R * mid;
            vec4 mc = ViewProj * vec4(M, 1.0);
            vec2 ms = mc.xy / mc.w * 0.5 + 0.5;
            float md = SCENE_DEPTH(texture(DepthSampler, ms).r);
            if (md > 0.0 && length(M) > length(worldAt(ms, md))) {
                hi = mid;
                s = ms;
            } else {
                lo = mid;
            }
        }
        if (s.x < 0.0) {
            vec4 c = ViewProj * vec4(P + R * occHi, 1.0);
            s = c.xy / c.w * 0.5 + 0.5;
        }
        vec2 edge = min(s, 1.0 - s);
        found = smoothstep(0.0, 0.08, min(edge.x, edge.y)) * (1.0 - smoothstep(60.0, 120.0, hi));
        hitColor = texture(InSampler, clamp(s, 0.0, 1.0)).rgb;
    }
    bool probe = GroundCol.w > 1.5;
    if (found <= 0.0 && !occluded && R.y > 0.0 && !probe) {
        vec4 c = ViewProj * vec4(R * 4000.0, 1.0);
        if (c.w > 0.05) {
            vec2 s = c.xy / c.w * 0.5 + 0.5;
            if (s.x >= 0.0 && s.y >= 0.0 && s.x <= 1.0 && s.y <= 1.0 && SCENE_DEPTH(texture(DepthSampler, s).r) <= 0.0) {
                vec2 edge = min(s, 1.0 - s);
                found = smoothstep(0.0, 0.06, min(edge.x, edge.y)) * 0.85;
                vec2 px = vec2(1.0 / ImpactB.z, 1.0) * 0.0025;
                hitColor = (texture(InSampler, s).rgb * 2.0 + texture(InSampler, s + vec2(px.x, 0.0)).rgb
                        + texture(InSampler, s - vec2(px.x, 0.0)).rgb + texture(InSampler, s + vec2(0.0, px.y)).rgb
                        + texture(InSampler, s - vec2(0.0, px.y)).rgb) / 6.0;
            }
        }
    }
    bool skybox = GroundCol.w > 0.5;
    vec3 skyTop = skybox ? SkyRefl.rgb * 2.4 + vec3(0.02, 0.022, 0.03) : SkyRefl.rgb;
    float day = skybox ? 0.0 : Under.z;
    vec3 horizon = skybox ? skyTop : mix(skyTop, vec3(0.86, 0.88, 0.92) * max(day, 0.12), 0.45);
    vec3 env = mix(horizon, skyTop, smoothstep(0.0, 0.5, R.y));
    if (!skybox) {
        env = mix(env, vec3(0.62, 0.64, 0.68) * max(day, 0.25), SkyRefl.a * 0.8);
    }
    if (probe) {
        env = skyboxAt(vec3(R.x, max(R.y, 0.0), R.z));
    }
    float toSun = max(dot(R, normalize(SunDir.xyz)), 0.0);
    env += vec3(1.0, 0.96, 0.88) * (pow(toSun, 900.0) * 6.0 + pow(toSun, 60.0) * 0.35) * day * (1.0 - 0.9 * SkyRefl.a);
    env *= probe ? smoothstep(-0.06, 0.0, R.y) * 0.85 + 0.15 : smoothstep(-0.05, 0.15, R.y) * 0.85 + 0.15;
    if (occluded) {
        env = scene * 0.6;
    }
    if (found <= 0.0 && !occluded && Under.w > 0.5) {
        float blocked = 0.0;
        for (int i = 1; i <= 14; i++) {
            float tt = float(i) * 1.25;
            vec3 Q = P + R * tt;
            float top = terrainTop(Q.xz + Camera.xz);
            blocked = max(blocked, smoothstep(0.25, 1.25, top - (Q.y + Camera.y)));
            if (blocked > 0.99) {
                break;
            }
        }
        if (blocked > 0.0) {
            vec3 wall = scene * 0.55;
            if (exited) {
                vec2 at = clamp(lastOn, 0.004, 0.996);
                float atDepth = SCENE_DEPTH(texture(DepthSampler, at).r);
                if (atDepth > 0.0 && wetMark(texture(InSampler, at).a) <= 0.0) {
                    vec2 px = vec2(1.0 / ImpactB.z, 1.0) * 0.004;
                    vec3 edge = (texture(InSampler, at).rgb + texture(InSampler, at + vec2(px.x, 0.0)).rgb
                            + texture(InSampler, at - vec2(px.x, 0.0)).rgb + texture(InSampler, at + vec2(0.0, px.y)).rgb
                            + texture(InSampler, at - vec2(0.0, px.y)).rgb) / 5.0;
                    wall = edge * 0.8;
                }
            }
            env = mix(env, wall, blocked);
        }
    }
    vec3 reflected = mix(env, hitColor, found);
    float amount = clamp(fresnel * mark * Wet.x, 0.0, 0.95);
    return mix(scene, reflected * 0.92, amount);
}

float hash3(vec3 p) {
    p = fract(p * 0.3183099 + vec3(0.71, 0.113, 0.419));
    p *= 17.0;
    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}

float valueNoise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash3(i), hash3(i + vec3(1, 0, 0)), u.x), mix(hash3(i + vec3(0, 1, 0)), hash3(i + vec3(1, 1, 0)), u.x), u.y),
               mix(mix(hash3(i + vec3(0, 0, 1)), hash3(i + vec3(1, 0, 1)), u.x), mix(hash3(i + vec3(0, 1, 1)), hash3(i + vec3(1, 1, 1)), u.x), u.y), u.z);
}

float mist(vec3 w, float t) {
    vec3 wind = vec3(1.0, 0.0, 0.35) * GroundB.y * t;
    vec3 q = (w - wind) * vec3(0.045, 0.11, 0.045);
    float n = valueNoise3(q) * 0.6 + valueNoise3(q * 2.3 + vec3(5.2, 1.3, 7.7) + wind * 0.01) * 0.3 + valueNoise3(q * 5.1 + 3.1) * 0.1;
    return n;
}

float groundTexel(vec2 t) {
    if (any(lessThan(t, GroundMap.xy)) || any(greaterThanEqual(t, GroundMap.xy + 256.0))) {
        return -1e9;
    }
    vec4 h = texelFetch(HeightSampler, ivec2(mod(t, 256.0)), 0);
    float raw = floor(h.r * 255.0 + 0.5) * 256.0 + floor(h.g * 255.0 + 0.5);
    return raw < 0.5 ? -1e9 : raw + GroundMap.z;
}

float groundAt(vec2 xz) {
    vec2 b = floor(xz / 2.0 - 0.5);
    float h00 = groundTexel(b);
    float h10 = groundTexel(b + vec2(1.0, 0.0));
    float h01 = groundTexel(b + vec2(0.0, 1.0));
    float h11 = groundTexel(b + vec2(1.0, 1.0));
    float low = min(min(h00, h10), min(h01, h11));
    return low < -1e8 ? -1e9 : low;
}

vec3 groundFog(vec3 col, vec2 uv, float depth) {
    vec3 P = worldAt(uv, depth > 0.0 ? depth : 1e-7);
    float sceneDist = length(P);
    vec3 V = P / max(sceneDist, 1e-4);
    float L = depth > 0.0 ? min(sceneDist, GroundA.w) : GroundA.w;
    float H = max(GroundA.y, 0.1);
    float lowest = min(0.0, V.y * L);
    if (lowest - GroundA.x > H * 1.6 || L <= 0.0) {
        return col;
    }
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    int N = max(8, int(float(GroundMap.w > 0.5 ? 32 : 18) * DETAIL + 0.5));
    float tau = 0.0;
    float prevT = 0.0;
    for (int i = 0; i < 32; i++) {
        if (i >= N || tau > 6.25) {
            break;
        }
        float k = (float(i) + jitter) / float(N);
        float t = L * k * k;
        float dt = t - prevT;
        prevT = t;
        vec3 w = Camera.xyz + V * t;
        float h;
        float under = 1.0;
        if (GroundMap.w > 0.5) {
            if (V.y * t - GroundA.x > H * 1.6 + 2.0) {
                continue;
            }
            float g = groundAt(w.xz);
            if (g < -1e8) {
                h = V.y * t - GroundA.x;
            } else {
                h = w.y - g;
                under = smoothstep(-1.5, 0.0, h);
            }
        } else {
            h = V.y * t - GroundA.x;
        }
        if (h > H * 1.6 || under <= 0.0) {
            continue;
        }
        float n = mist(w, Camera.w);
        float top = H * (1.0 + (n - 0.5) * 1.1 * GroundB.x);
        float fill = 1.0 - smoothstep(-0.25 * H, top, h);
        float dens = GroundA.z * fill * fill * under;
        if (dens < 1e-4) {
            continue;
        }
        float banks = smoothstep(0.25, 0.7, n);
        dens *= mix(1.0, 0.35 + banks * 1.3, GroundB.x);
        dens *= 1.0 - smoothstep(GroundA.w * 0.75, GroundA.w, t);
        tau += dens * dt;
    }
    float T = exp(-tau);
    float toward = max(dot(V, normalize(SunDir.xyz)), 0.0);
    float glow = (pow(toward, 6.0) * 0.55 + pow(toward, 40.0) * 0.6) * GroundB.z;
    vec3 light = GroundCol.rgb + vec3(1.0, 0.86, 0.66) * glow;
    return col * T + light * (1.0 - T);
}

float causticLayer(vec2 p, float t) {
    vec2 cell = floor(p);
    vec2 f = fract(p);
    float d1 = 8.0;
    float d2 = 8.0;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            vec2 c = vec2(float(i), float(j));
            vec2 h = hash22(cell + c);
            vec2 o = 0.5 + 0.4 * sin(t * (0.6 + 0.5 * h) + h * 6.2831);
            float d = length(c + o - f);
            if (d < d1) {
                d2 = d1;
                d1 = d;
            } else if (d < d2) {
                d2 = d;
            }
        }
    }
    return 1.0 - smoothstep(0.0, 0.16, d2 - d1);
}

float caustics(vec3 w, float t) {
    vec2 p = w.xz - SunDir.xz / max(SunDir.y, 0.25) * w.y;
    float a = causticLayer(p * 0.55, t * 0.9);
    float b = causticLayer(p * 0.55 * 1.37 + 3.1, -t * 0.7);
    return a * b;
}

vec3 underwaterView(vec3 col, vec2 uv, float depth) {
    vec3 P = worldAt(uv, depth > 0.0 ? depth : 1e-7);
    float dist = depth > 0.0 ? length(P) : 64.0;
    vec3 V = P / max(length(P), 1e-4);
    float light = Under.z * 0.85 + 0.15;
    vec3 absorb = exp(-vec3(0.16, 0.055, 0.04) * min(dist, 48.0) * 0.6);
    vec3 deep = vec3(0.04, 0.2, 0.26) * light;
    col = mix(deep, col, mix(1.0, absorb.g, Under.x * 0.6)) * mix(vec3(1.0), absorb / max(absorb.g, 1e-3), Under.x * 0.35);
    if (Under.y > 0.5 && depth > 0.0) {
        vec3 dx = dFdx(P);
        vec3 dy = dFdy(P);
        vec3 N = normalize(cross(dy, dx));
        float up = clamp(N.y * 0.75 + 0.35, 0.0, 1.0);
        float c = caustics(P + Camera.xyz, Camera.w);
        col += col * c * up * light * 1.4 * Under.x * exp(-dist * 0.05);
    }
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    vec2 slant = SunDir.xz / max(SunDir.y, 0.3);
    float shafts = 0.0;
    float L = min(dist, 32.0);
    for (int i = 0; i < 8; i++) {
        float t = L * (float(i) + jitter) / 8.0;
        vec3 w = Camera.xyz + V * t;
        vec2 q = (w.xz - slant * w.y) * 0.22;
        float n = valueNoise3(vec3(q, Camera.w * 0.15));
        shafts += smoothstep(0.55, 0.85, n) * exp(-t * 0.06);
    }
    shafts /= 8.0;
    float toward = 0.5 + 0.5 * max(dot(V, normalize(SunDir.xyz)), 0.0);
    col += vec3(0.55, 0.85, 0.9) * shafts * toward * Under.z * Under.x * 0.7;
    return col;
}

vec3 shockwaves(vec3 col, vec2 uv, float depth) {
    if (depth <= 0.0) {
        return col;
    }
    vec3 P = worldAt(uv, depth);
    for (int i = 0; i < 4; i++) {
        if (float(i) >= ShockCfg.z || Shock[i].w < 0.0) {
            break;
        }
        float w = max(ShockCfg.x, 0.2) * (1.0 + Shock[i].w / 48.0);
        float strength = ShockColor[i].a;
        float band = length(P - Shock[i].xyz) - Shock[i].w;
        float crest = exp(-band * band / (w * w));
        float wake = band < 0.0 ? exp(band / (w * 5.0)) * 0.3 : 0.0;
        float glow = (crest + wake) * strength;
        if (glow < 0.002) {
            continue;
        }
        vec3 c = ShockColor[i].rgb;
        if (ShockCfg.y > 0.5) {
            vec3 world = P + Camera.xyz;
            vec3 f = abs(fract(world + 0.5) - 0.5);
            vec3 e = smoothstep(vec3(0.035), vec3(0.0), f);
            float lines = clamp(e.x + e.y + e.z - 1.0, 0.0, 1.0);
            glow += lines * crest * strength * 1.6;
        }
        vec3 add = c * glow;
        col = 1.0 - (1.0 - col) * (1.0 - clamp(add, 0.0, 1.0));
    }
    return col;
}

float ringNoise(float a, float seed, float n) {
    float x = (a / TAU + 0.5) * n;
    float i = floor(x);
    float f = fract(x);
    float h0 = hash1(mod(i, n) + seed * 31.7);
    float h1 = hash1(mod(i + 1.0, n) + seed * 31.7);
    return mix(h0, h1, f * f * (3.0 - 2.0 * f));
}

vec3 impactFrame(vec3 scene, vec2 uv) {
    float frame = ImpactB.y;
    float seed = Impact.y + frame * 7.31;
    vec2 d = (uv - Impact.zw) * vec2(ImpactB.z, 1.0);
    float r = length(d);
    float a = atan(d.y, d.x);
    float l = dot(scene, vec3(0.299, 0.587, 0.114));
    float paperMask = smoothstep(0.30, 0.36, l);

    float spikes = pow(ringNoise(a, seed, 19.0), 3.0) * 0.9 + ringNoise(a, seed + 4.0, 53.0) * 0.25;
    float burstR = (0.07 + 0.05 * hash1(seed)) * (0.7 + spikes);
    float burst = 1.0 - smoothstep(burstR, burstR + 0.004, r);
    float bins = 220.0;
    float bin = floor((a / TAU + 0.5) * bins);
    float pick = hash1(bin + seed * 13.1);
    float across = fract((a / TAU + 0.5) * bins) - 0.5;
    float lineW = 0.08 + 0.42 * smoothstep(0.1, 0.9, r);
    float lineStart = burstR + 0.05 + 0.25 * hash1(bin * 3.1 + seed);
    float lines = step(0.78, pick) * step(abs(across), lineW) * smoothstep(lineStart, lineStart + 0.08, r);
    float bolts = 0.0;
    for (int i = 0; i < 6; i++) {
        float fi = float(i);
        float base = hash1(fi * 5.7 + seed) * TAU - 3.14159;
        float seg = r * 14.0;
        float k = floor(seg);
        float off0 = (hash1(k + fi * 9.1 + seed) - 0.5) * (k < 0.5 ? 0.0 : 0.05);
        float off1 = (hash1(k + 1.0 + fi * 9.1 + seed) - 0.5) * 0.05;
        float side = mix(off0, off1, fract(seg));
        float da = abs((mod(a - base + 3.14159, TAU) - 3.14159) * r - side);
        float reach = 0.25 + 0.5 * hash1(fi * 2.3 + seed);
        float width = mix(0.004, 0.0012, clamp(r / reach, 0.0, 1.0));
        bolts += (1.0 - smoothstep(width * 0.5, width, da)) * step(burstR, r) * (1.0 - smoothstep(reach, reach + 0.05, r));
    }
    bolts = clamp(bolts, 0.0, 1.0);

    vec3 ink = vec3(0.02);
    vec3 paper = vec3(0.97, 0.96, 0.93);
    if (ImpactB.x > 1.5) {
        paper = mix(ImpactColor.rgb, vec3(1.0), 0.15);
    }
    bool negative = mod(frame, 2.0) < 0.5;
    if (ImpactB.x > 0.5 && ImpactB.x < 1.5) {
        negative = !negative;
    }
    float pm = negative ? 1.0 - paperMask : paperMask;
    vec3 col = mix(ink, paper, pm);
    float mark = clamp(lines + bolts, 0.0, 1.0);
    col = mix(col, negative ? paper : ink, mark);
    col = mix(col, negative ? ink : paper, burst);
    if (frame < 0.5) {
        col = mix(paper, ink, clamp(burst + bolts, 0.0, 1.0));
    }
    return mix(scene, col, clamp(Impact.x, 0.0, 1.0));
}

void main() {
    vec4 scene = texture(InSampler, texCoord);
    float depth = SCENE_DEPTH(texture(DepthSampler, texCoord).r);
    vec3 col = scene.rgb;
    if (Wet.x > 0.0 && depth > 0.0) {
        float mark = wetMark(scene.a);
        if (mark > 0.0) {
            col = wetReflection(col, texCoord, depth, mark);
        }
    }
    if (Under.x > 0.0) {
        col = underwaterView(col, texCoord, depth);
    }
    if (GroundA.z > 0.0) {
        col = groundFog(col, texCoord, depth);
    }
    if (ShockCfg.z > 0.0) {
        col = shockwaves(col, texCoord, depth);
    }
    if (Impact.x > 0.0) {
        col = impactFrame(col, texCoord);
    }
    fragColor = vec4(col, 1.0);
}
