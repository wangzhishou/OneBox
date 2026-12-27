#pragma once

namespace onebox::android {

// One instance group per ingot: a short wake, two sparks and the rotating solid.
// Position is analytic in seconds. No particle buffers or per-frame CPU integration.
constexpr const char* kWealthBurstVert = R"(
uniform vec4 uStage; // hero UV, focus / aspect, focus
uniform vec4 uBurst; // yaw and pitch at launch, elapsed seconds, strength
uniform vec2 uLayerSeed; // 0 behind / 1 in front, slot seed

out vec2 vQuad;
flat out vec3 vEffect;
flat out mat3 vFrame;

vec3 random3(uint i) {
    uvec3 h = i * uvec3(1597334677u, 3812015801u, 2798796415u);
    h = (h ^ (h >> 16u)) * 2246822519u;
    return vec3(h ^ (h >> 13u)) * (1.0 / 4294967296.0);
}

vec2 launchPoint() {
    // Project the top of the offering in the same frame as the sculpture.
    vec3 p = kOfferingCenter + vec3(0.0, 0.104, 0.0);
    p.xz = rot2(uBurst.x) * p.xz;
    p.yz = rot2(uBurst.y) * p.yz;
    vec3 f = normalize(vec3(0.0, kWealthTargetY, 0.0) - kWealthCamera);
    vec3 d = p - kWealthCamera;
    return vec2(d.x, dot(d.yz, vec2(-f.z, f.y))) / (2.0 * kWealthLens * dot(d, f));
}

void main() {
    int id = gl_VertexID;
    vQuad = vec2(id == 1 || id == 4 || id == 5 ? 1.0 : -1.0,
                 id == 2 || id == 3 || id == 5 ? 1.0 : -1.0);
    vFrame = mat3(1.0);

    // One short glint at the raised lip joins the three staggered volleys.
    if (gl_InstanceID == 0 && uLayerSeed.x > 0.5) {
        float t = clamp(uBurst.z / 0.39, 0.0, 1.0);
        float shine = smoothstep(0.0, 0.18, t) * (1.0 - smoothstep(0.18, 1.0, t));
        vec2 pos = launchPoint() + rot2(-0.14) * vQuad * vec2(0.22, 0.094) * shine;
        vEffect = vec3(-1.0, shine, 0.0);
        gl_Position = vec4(2.0 * (uStage.xy + pos * uStage.zw) - 1.0, 0.0, 1.0);
        return;
    }
    int index = gl_InstanceID / 4;
    int kind = gl_InstanceID % 4;
    bool spark = kind == 1 || kind == 2;
    float front = uLayerSeed.x;
    uint seed = uint(index + 1) + uint(uLayerSeed.y) * 313u + uint(front) * 137u;
    vec3 a = random3(seed);
    vec3 b = random3(seed + 911u);
    vec3 c = random3(seed + 2399u);
    float power = smoothstep(1.0, 1.8, uBurst.w);
    float delay = 0.032 + 0.112 * float(index % 3) + 0.082 * b.z;
    float t = uBurst.z - delay;
    float fade = smoothstep(0.0, 0.048, t) * (1.0 - smoothstep(1.26, 1.65, t));
    if (fade <= 0.0 || (kind == 0 && t >= 0.43)) {
        gl_Position = vec4(2.0, 2.0, 0.0, 1.0);
        return;
    }

    // A fast low fan and a taller fountain. Keep the broadest arcs in front
    // and send the centre stream behind the smiling face.
    float side = (index % 2 == 0) ? 1.0 : -1.0;
    float fan = step(0.73, a.z);
    float vx = side * (0.11 + 0.86 * a.x + fan * 0.88);
    float vy = 1.47 + 1.03 * a.y + 0.25 * power - fan * 0.77 + 0.21 * (1.0 - front);
    float vz = mix(-0.39, 0.26, front) * c.z;
    float zoom = 1.0 / (1.0 - vz * t);
    // A short outward impulse separates the two streams at the lip.
    float kick = front * side * (0.085 + 0.052 * b.y);
    float impulse = exp(-20.0 * t);
    float drag = exp(-2.45 * t);
    vec2 offset = vec2(vx * (1.0 - drag) / 2.45 + kick * (1.0 - impulse), t * (vy - 2.02 * t));
    vec2 center = launchPoint() + zoom * offset;
    vec2 velocity = zoom * (vec2(vx * drag + 20.0 * kick * impulse, vy - 4.04 * t) + vz * zoom * offset);
    float radius = (0.017 + 0.016 * b.x + 0.011 * front + 0.004 * power) * zoom;
    radius *= smoothstep(0.0, 0.105, t);
    float spin = side * (1.6 + c.x * 6.3);
    float roll = (b.y - 0.5) * 1.3 + (c.x < 0.65 ? 0.62 * sin(spin * t) : spin * t);
    vec2 delta = vQuad * radius;
    float flash = pow(max(0.0, sin(16.0 * t + c.y * 6.28)), 6.0);
    if (kind == 0) {
        vec2 tangent = normalize(velocity);
        float len = min(length(velocity) * 0.052, 0.14) * smoothstep(0.0, 0.09, t);
        delta = tangent * (vQuad.y - 1.0) * len * 0.5 + vec2(-tangent.y, tangent.x) * vQuad.x * radius * 0.39;
        fade *= 1.0 - smoothstep(0.115, 0.43, t);
    } else if (spark) {
        vec3 dust = random3(seed + uint(kind) * 719u);
        center += (dust.xy - 0.5) * min(0.35, t * 0.92);
        delta = rot2(0.35 * roll) * vQuad * (0.006 + 0.018 * dust.z);
        fade *= 0.54 + 0.46 * sin(t * 17.0 + dust.x * 6.28);
    } else {
        // Inverse rotation for the ray. Most pieces wobble to show their
        // recessed bowl, with occasional complete end-over-end flips.
        float pitch = -0.15 + (c.y < 0.24 ? spin * t : 0.42 * sin(roll * 1.7));
        mat2 bank = rot2(roll);
        mat2 tilt = rot2(pitch);
        mat2 yaw = rot2(0.69 * sin(roll + a.z));
        for (int i = 0; i < 3; ++i) {
            vFrame[i].xy = bank * vFrame[i].xy;
            vFrame[i].yz = tilt * vFrame[i].yz;
            vFrame[i].xz = yaw * vFrame[i].xz;
        }
    }
    if (front > 0.5) fade *= smoothstep(0.065, 0.117, length(center - vec2(0.0, 0.135)));
    // Avoid painting over the system bars and the top row of controls.
    float y = uStage.y + center.y * uStage.w;
    fade *= smoothstep(0.025, 0.10, y) * (1.0 - smoothstep(0.84, 0.92, y));
    if (fade < 0.003) {
        gl_Position = vec4(2.0, 2.0, 0.0, 1.0);
        return;
    }
    vEffect = vec3(float(kind), fade, flash);
    gl_Position = vec4(2.0 * (uStage.xy + (center + delta) * uStage.zw) - 1.0, 0.0, 1.0);
}
)";

constexpr const char* kWealthBurstFrag = R"(
in vec2 vQuad;
flat in vec3 vEffect;
flat in mat3 vFrame;
out vec4 fragColor;

float distanceToGold(vec3 p) {
    vec2 d = sycee(p);
    return min(d.x, d.y);
}

void main() {
    float r2 = dot(vQuad, vQuad);
    float alpha = vEffect.y;
    vec3 color = vec3(1.0, 0.70, 0.14);
    if (vEffect.x < 0.0) {
        float rays = exp(-12.0 * sqrt(abs(vQuad.x * vQuad.y)));
        float core = exp(-16.0 * r2);
        color = mix(vec3(1.0, 0.61, 0.03), vec3(1.0, 1.0, 0.90), min(1.0, core + rays));
        alpha *= min(1.0, 0.42 * exp(-4.0 * r2) + core + 1.6 * rays * max(0.0, 1.0 - r2));
    } else if (vEffect.x < 0.5) {
        float x = vQuad.x * vQuad.x;
        alpha *= (0.31 * exp(-3.0 * x) + 0.67 * exp(-52.0 * x)) * (vQuad.y + 1.0) * 0.5;
    } else if (vEffect.x < 2.5) {
        vec2 q = abs(vQuad);
        float star = 1.0 - smoothstep(0.74, 1.0, q.x + q.y + 16.0 * q.x * q.y);
        color = mix(color, vec3(1.0, 1.0, 0.87), star);
        alpha *= min(1.0, star + 0.58 * exp(-4.0 * r2));
    } else {
        // March only the tight projected quad, reusing the full-size sycee.
        float pixel = max(0.001, 0.275 * length(dFdx(vQuad)));
        float glow = exp(-3.4 * r2) * (0.26 + 0.42 * vEffect.z);
        // Intersect the bounding sphere before sampling the concave bowl.
        float chord = 0.274 * 0.274 - 0.275 * 0.275 * r2;
        if (chord <= 0.0) {
            fragColor = vec4(color, 1.0) * (alpha * glow);
            return;
        }
        float depth = sqrt(chord);
        vec3 ray = -vFrame[2];
        vec3 p = vFrame * vec3(0.275 * vQuad, depth);
        p.y -= 0.098;
        float remaining = 2.0 * depth;
        float nearest = 1.0;
        vec3 hit = p;
        for (int i = 0; i < 18; ++i) {
            float d = distanceToGold(p);
            if (d < nearest) { nearest = d; hit = p; }
            if (d < 0.21 * pixel) break;
            float stepSize = max(0.85 * d, pixel * 0.55);
            remaining -= stepSize;
            if (remaining < 0.0) break;
            p += ray * stepSize;
        }
        float coverage = 1.0 - smoothstep(0.18 * pixel, 1.15 * pixel, nearest);
        if (coverage > 0.0) {
            vec2 e = vec2(0.0035, 0.0);
            vec3 grad = vec3(distanceToGold(hit + e.xyy), distanceToGold(hit + e.yxy),
                             distanceToGold(hit + e.yyx)) - nearest;
            vec3 n = normalize(grad * vFrame);
            vec3 r = reflect(vec3(0.0, 0.0, -1.0), n);
            float key = max(0.0, dot(r, normalize(vec3(-0.65, 0.76, 0.52))));
            float band = 1.0 - smoothstep(0.0, 0.27, abs(r.y + 0.16));
            vec3 gold = mix(vec3(1.0, 0.56, 0.04), vec3(1.0, 0.89, 0.33), 0.5 + 0.5 * r.y);
            gold *= 1.0 - 0.31 * band;
            gold += vec3(0.40, 0.30, 0.08) * smoothstep(0.68, 1.0, -r.y);
            gold += vec3(1.0, 0.95, 0.72) * (pow(key, 9.0) + 0.42 * pow(abs(r.x), 15.0));
            gold += vEffect.z * vec3(0.34, 0.22, 0.12);
            gold *= 0.68 + 0.32 * smoothstep(0.0, 0.45, n.z);
            color = mix(color, min(gold, 1.0), coverage);
        }
        alpha *= coverage + (1.0 - coverage) * glow;
    }
    fragColor = vec4(color * alpha, alpha);
}
)";

}  // namespace onebox::android
