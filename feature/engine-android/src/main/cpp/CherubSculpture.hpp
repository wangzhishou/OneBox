#pragma once

#include "BlessingSculpture.hpp"

namespace onebox::android::blessing {
inline void heart(Mesh& m, Color color, Point p, float r) {
    // 闭合的桃心截面，前后拱起成宝石。
    m.surface(color, Gloss, 8, 20, [=](float t, float a) {
        float x = sinf(a), y = cosf(a), h = sinf(pi * t);
        return p + Point{h * x * x * x,
                         h * (.81f * y - .31f * cosf(2 * a) - .125f * cosf(3 * a) - .0625f * cosf(4 * a)),
                         .53f * cosf(pi * t)} *
                       r;
    });
}

namespace cherub {

constexpr Color peach = 0xffd6b9, blonde = 0xffcb81, honey = 0xffb34b, linen = 0xfffaf4, ribbon = 0xfc5579;

inline Point roll(Point p, float a) {
    return {p.x * cosf(a) - p.y * sinf(a), p.x * sinf(a) + p.y * cosf(a), p.z};
}

inline void cheeks(Mesh& m) {
    // 额头、颊肉、下颌共用闭合截面。鼻尖与眼球的起伏直接参与光照。
    constexpr Point skull[] = {{0, -26, 0},      {10, -24, 10.6f},   {21, -19, 18},
                               {28, -11, 21.6f}, {29.7f, -3, 22.8f}, {29.5f, 7, 23.4f},
                               {26, 17, 21},     {18, 23, 15},       {0, 27, 0}};
    m.surface(peach, Face, 50, 72, [&](float t, float a) {
        Point r = spline(skull, t);
        float x = r.x * sinf(a), y = r.y, c = cosf(a), u = std::abs(x);
        float shape = 1.74f * bell((u - 17) / 6, (y + 11) / 4.9f) +
                      2.2f * bell((u - 13.6f) / 5.64f, (y + 3) / 5.4f) +
                      1.35f * bell(x / 2.16f, (y + 7.46f) / 1.64f) + .73f * bell(x / 1.8f, (y + 5) / 3.f) +
                      1.34f * bell(x / 8, (y + 14.7f) / 4.7f);
        return Point{x, y, 2.5f + r.z * c + shape * std::max(c, 0.f)};
    });
    for (float s : {-1.f, 1.f}) {
        m.oval(peach, {29.7f * s, -5.55f, 9}, {5.12f, 7.04f, 4.1f}, Satin, -.48f * s, 22);
        m.oval(0xffae8a, {30.6f * s, -5.46f, 12.1f}, {2.64f, 4.36f, 1.1f}, Satin, -.48f * s, 16);
        m.arc(peach, {s * 28, -7.4f, 12.25f}, {s * 32, -6, 13.75f}, {s * 29, -4, 13.75f}, {s * 32, -3, 13},
              .94f, 1.2f, 0, 1, Satin, 10);
    }
}

// 一绺头发从发根展开再向内回卷，收笔处保留高光棱。
template <size_t N>
inline void lock(Mesh& m, Color tone, const Point (&path)[N], float width, float depth = .87f) {
    m.sweep(
        tone, Satin, [&](float t) { return spline(path, t); },
        [=](float t) { return width * powf(std::max(0.f, sinf(pi * t)), .53f) * (1.16f - .36f * t); }, depth,
        24, 14);
}

inline void hairCap(Mesh& m, bool cupid) {
    // 发际从额头经耳后延伸到后颈，背面的波纹与两鬓发绺连续。
    m.surface(cupid ? honey : blonde, Satin, 30, 76, [=](float t, float a) {
        float c = cosf(a), s = sinf(a);
        float fringe = std::clamp((c - .16f) * 1.67f, 0.f, 1.f);
        float edge = (cupid ? -9.f : -16.f) + (cupid ? 29.f : 33.f) * fringe;
        float b = (t - .12f) / .88f * pi / 2;
        float radius = cosf(b) * (1 + .04f * cosf((cupid ? 13 : 10) * a + 1.5f * t + sinf(6 * t)) +
                                  .055f * sinf(3 * pi * t + 2 * a));
        float base = std::max(0.f, 1 - t / .14f);
        float r = radius * (1 - base * base);
        return Point{(cupid ? 32 : 36) * r * s,
                     edge + (40 - edge) * sinf(std::max(b, 0.f)) - 3 * sinf(8 * a) * base - 4 * base,
                     -5 + (cupid ? 28 : 31) * r * c};
    });
    for (float s : {-1.f, 1.f}) {
        Point temple[] = {{s * 20, 26, 7}, {s * 27, 16, 15}, {s * 30, 11, 13}, {s * 27, 2, 10}};
        lock(m, cupid ? honey : blonde, temple, 5.6f);
        if (cupid) continue;
        Point sides[] = {{s * 26, 25, -6}, {s * 38, 18, 2}, {s * 42, 9, 5}, {s * 47, 3, 4}, {s * 47, -5, 2}};
        Point lower[] = {{s * 32, 9, -8},  {s * 38, 1, -2},  {s * 41, -8, 1},
                         {s * 37, -16, 4}, {s * 32, -19, 6}, {s * 33, -22, 5}};
        lock(m, blonde, sides, 7.16f, 1.4f);
        lock(m, 0xffbf71, lower, 8.7f, 1.29f);
        Point nape[] = {
            {s * 31, -6, -8}, {s * 30, -16, -4}, {s * 24, -24, -2}, {s * 20, -24, 0}, {s * 17, -21, 1}};
        lock(m, 0xf3af61, nape, 7.5f, 1.43f);
        Point flick[] = {{s * 30, 19, 0}, {s * 42, 10, 7}, {s * 48, 14, 9}, {s * 49, 18, 9}, {s * 46, 21, 8}};
        lock(m, blonde, flick, 3.2f);
    }
}

inline void angelHair(Mesh& m) {
    hairCap(m, false);
    constexpr Point fringe[] = {{13, 35, -1},     {8, 31, 17},      {0, 23.8f, 25},
                                {-12, 19.2f, 24}, {-26, 16.7f, 15}, {-34, 20, 6}};
    constexpr Point part[] = {{9, 34, 0}, {14, 27, 16}, {20, 21, 21}, {29, 14, 13}, {39, 12, 6}};
    constexpr Point side[] = {{7, 36, 3}, {-12, 31, 12}, {-26, 22, 14}, {-37, 16, 2}};
    lock(m, blonde, side, 9);
    lock(m, 0xffce85, fringe, 10.2f);
    lock(m, blonde, part, 9.65f);
    for (int i = -2; i <= 2; ++i) {
        float b = i * .44f;
        Point back[] = {{0, 35, -8},   {0, 18, -30},   {5, -5, -34},
                        {4, -19, -33}, {-2, -24, -23}, {-4, -22, -11}};
        auto start = m.vertices.size();
        lock(m, i % 2 ? 0xffc778 : blonde, back, 10.2f, .59f);
        m.transform(start, [=](Point p) { return turn(p, b); });
    }
    m.arc(0xffe7b4, {7, 29, 26}, {3, 27, 39}, {-11, 19, 38}, {-23, 20, 25}, .86f, 0, 0, .48f);
    m.arc(0xffe2a3, {14, 31, 21}, {16, 27, 28}, {21, 18, 31}, {26, 16, 20}, .73f, 0, 0, .47f);
}

inline void curls(Mesh& m) {
    hairCap(m, true);
    // 螺旋发卷沿颅骨法向铺开，上下两排错位，避开额头与耳朵。
    for (int row = 0; row < 2; row++) {
        int count = row ? 8 : 11;
        for (int i = 0; i < count; i++) {
            float a = (i + .5f * row) * 2 * pi / count;
            float front = std::max(0.f, cosf(a));
            float y = (row ? 23.f : 2.f) + front * (row ? 7.f : 24.5f) + 1.5f * cosf(i * 4.f);
            float z = (row ? 21.f : 29.f) - front * (row ? 4.f : 7.f);
            if (!row && (i == 0 || i == 1 || i == count - 1)) continue;
            Point path[] = {{-9.4f, 6, -6}, {0, 10, -3}, {9.4f, 4, 0},  {7, -4, 2},
                            {0, -7, 3},     {-7, -4, 4}, {-4.7f, 2, 6}, {2.4f, 1, 6}};
            auto start = m.vertices.size();
            lock(m, (i + row) % 3 ? 0xffbb58 : 0xffc467, path, 6.61f, 1.16f);
            m.transform(start, [=](Point p) {
                p = roll(p, .23f * sinf(i * 5.f));
                return turn({p.x, p.y + y, z + p.z}, a) + Point{0, 0, -4};
            });
        }
    }
    constexpr Point forelock[] = {{6, 36, 5},    {8, 28, 20},   {3, 20, 26}, {-6, 15, 28},
                                  {-14, 18, 26}, {-13, 24, 24}, {-8, 24, 24}};
    constexpr Point lift[] = {{-7, 33, 4},   {-17, 26, 18}, {-22, 18, 21},
                              {-30, 16, 17}, {-32, 23, 13}, {-28, 26, 13}};
    constexpr Point part[] = {{2, 34, 6},   {13, 30, 19}, {16, 20, 24}, {22, 15, 21},
                              {30, 17, 16}, {31, 23, 12}, {25, 25, 12}};
    lock(m, 0xffbd5d, lift, 7.45f);
    lock(m, 0xffc05b, part, 7.5f);
    lock(m, 0xffca66, forelock, 6.35f, 1.15f);
    m.arc(0xffe69e, {5, 28, 26}, {2, 17, 37}, {-9, 13, 37}, {-13, 20, 29}, .87f, 0, 0, .59f);
}

inline void head(Mesh& m, bool cupid) {
    auto start = m.vertices.size();
    m.joint = Head;
    cheeks(m);
    if (cupid)
        curls(m);
    else
        angelHair(m);
    m.transform(start, [=](Point p) {
        if (cupid) return roll(turn(p, .32f), .39f) + Point{-13, 44, 0};
        return roll(p, .105f) + Point{0, 37, 1};
    });
    m.joint = Body;
}

inline void wings(Mesh& m, bool small) {
    m.joint = Wing;
    // 相邻飞羽共用扇形翼根，弧线的末端增加采样，保持羽尖圆滑。
    constexpr Point primary[] = {{105, 94, -32}, {111, 72, -32}, {111, 50, -31}, {107, 29, -30},
                                 {98, 9, -29},   {86, -5, -28},  {73, -15, -27}, {60, -23, -25},
                                 {47, -29, -24}, {34, -33, -22}};
    for (float side : {-1.f, 1.f}) {
        for (int row = 0; row < 3; row++) {
            int count = small ? 6 - row : 10 - 2 * row;
            for (int i = 0; i < count; i++) {
                float f = float(i) / (count - 1);
                Point tip = spline(primary, f);
                float size = 1 - row * .25f;
                tip = {tip.x * size,
                       tip.y * size - (row == 0   ? 0.f
                                       : row == 1 ? 17.f
                                                  : 39.f) *
                                          (1 - f),
                       tip.z + row * 5.4f};
                Point root{12, -4 * f, -12 + row * 1.7f};
                float width = (small ? 13.4f : 9.66f) - row * 1.59f;
                auto path = [=](float t) {
                    float bend = (1 - f) * (1 - f) * size * (row ? 13.f : 23.f);
                    return root + (tip - root) * t + Point{.44f * bend, -bend - 2, -5} * sinf(pi * t);
                };
                m.surface(row == 1 ? 0xfffcf3 : 0xf5f7ff, Satin, 21, 12, [=](float v, float a) {
                    float t = (1 - cosf(pi * v)) * .5f;
                    Point p = path(t), axis = unit(cross(path(t + .002f) - path(t - .002f), {0, 0, 1}));
                    float w = width * sqrtf(std::max(0.f, 1 - powf(2 * t - 1, 4))) * (.59f + .48f * t);
                    p = p + axis * (side * sinf(a) * w);
                    p.z += w * (.34f * cosf(a) + .07f * powf(cosf(a), 9.f));
                    if (small) return Point{-14 + side * p.x * .582f, p.y * .407f - 8.2f, p.z * .85f - 5};
                    return Point{side * p.x, p.y, p.z};
                });
            }
        }
    }
    m.joint = Body;
}

inline void foot(Mesh& m, Point heel, float angle, float scale) {
    auto start = m.vertices.size();
    m.oval(peach, {0, -4, 2}, {6.14f, 9.42f, 6.52f}, Satin, 0, 20);
    for (int i = 0; i < 5; i++) {
        float size = 1.86f - .16f * i;
        m.oval(peach, {4.15f - 2.31f * i, -11.6f + .5f * i, 4.3f}, {size, size * 1.32f, size * 1.36f}, Satin,
               0, 10);
    }
    m.transform(start, [=](Point p) { return heel + roll(p, angle) * scale; });
}

inline void tunic(Mesh& m) {
    // 裙摆随左侧气流扬起，向内翻回形成有厚度的下缘。
    auto skirt = [](float t, float a) {
        float c = cosf(a), s = sinf(a);
        float wave = sinf(7 * a + 1.23f * t) + .44f * sinf(12 * a - 2.1f * t);
        float r = 18 + 22 * t + 4 * t * wave + 9 * sinf(pi * t);
        return Point{r * s - 12 * t * t, -25 - 62 * t - 2 * s * t + 3.15f * wave * t * t, .77f * r * c};
    };
    m.joint = Hem;
    m.surface(linen, Satin, 36, 104, [&](float t, float a) {
        float u = std::min(1.f, 1.2f * t);
        float hem = std::max(0.f, 6 * t - 5);
        return skirt(u, -a) * (1 - hem) + Point{-6, -77, 0} * hem;
    });
    m.sweep(
        gold, Metal, [&](float t) { return skirt(.986f, 2 * pi * t); }, [](float) { return .68f; }, 1, 108, 8,
        {0, 1, 0});
    m.joint = Body;
    constexpr Point robe[] = {{0, -38, 0}, {18, -31, 15}, {20, -24, 16}, {25, -12, 18}, {24, -1, 16},
                              {17, 5, 13}, {13, 7, 11},   {9, 4, 9},     {0, 1, 0}};
    m.surface(linen, Satin, 30, 44, [&](float t, float a) {
        Point r = spline(robe, t);
        return Point{r.x * sinf(a), r.y, r.z * cosf(a)};
    });
    m.surface(peach, Satin, 16, 40, [](float t, float a) {
        float r = 9.55f + 6.56f * (1 - t) * (1 - t);
        return Point{r * sinf(a), 2 + 16 * t, 1.1f * r * cosf(a)};
    });
    m.ring(gold, {0, 6.85f, 0}, 15.1f, 16.15f, 1.31f, .212f);
    m.ring(gold, {0, -24, 0}, 21, 16.1f, 1.54f, .03f);
    for (float s : {-1.f, 1.f}) {
        m.oval(peach, {8 * s - 2, -79 + 3 * s, -1}, {6.4f, 15, 7}, Satin, -.12f, 20);
        foot(m, {8 * s - 4, -90 + 3 * s, -1}, -.25f, .91f);
    }
}

inline void prayer(Mesh& m) {
    for (float s : {-1.f, 1.f}) {
        // 袖口竖向展开，手腕从内层收口伸出，外层向肘部自然鼓起。
        m.oval(linen, {s * 21, -13, 3}, {11.6f, 21, 13}, Satin, s * .46f, 30);
        constexpr Point sleeve[] = {{0, 3, 0},    {4, 4, 7},    {8, 4, 10},  {10, 5, 12}, {11, 10, 15},
                                    {13, 18, 15}, {13, 24, 13}, {10, 28, 8}, {0, 31, 0}};
        auto cuff = [&](float t, float a) {
            Point r = spline(sleeve, t);
            float k = std::max(0.f, (r.y - 13) / 18);
            return Point{s * (5.2f + r.y - 10 * k * k - .095f * r.z * sinf(a) + .43f * r.x * cosf(a)),
                         -26 + 19 * k * k + r.z * sinf(a),
                         23 - 25 * k + r.x * cosf(a) + .37f * r.y * (1 - k)};
        };
        m.surface(linen, Satin, 35, 32, [&](float t, float a) { return cuff(t, -s * a); });
        m.sweep(
            gold, Metal, [&](float t) { return cuff(.39f, t * 2 * pi); }, [](float) { return .81f; }, 1, 42,
            8, {1, 0, 0});
        m.arc(peach, {s * 16, -24, 22}, {s * 12, -21, 25}, {s * 6, -18, 27}, {s * 4, -12, 30}, 4.56f, 1, .8f);
        m.oval(peach, {s * 2.94f, -11, 30}, {3.61f, 8.8f, 5.36f}, Satin, s * .18f, 24);
        for (int j = 0; j < 4; j++) {
            float z = 33.65f - 2.45f * j;
            m.arc(peach, {s * 3.5f, -11, z}, {s * 1.37f, -6, z}, {s * .71f, 1, z},
                  {s * .85f, 1.65f - .45f * j * j, z}, 1.41f, 1.15f, .65f, 1, Satin, 10);
        }
        m.arc(peach, {s * 5.35f, -16, 32}, {s * 4, -14, 37}, {s * 1.54f, -11, 36}, {s * 1.5f, -6.3f, 34.8f},
              1.79f, 1, .47f);
    }
}

inline void toga(Mesh& m) {
    // 腰带与衣褶沿同一条斜腰线，两侧向不同高度的肩头收束。
    auto waist = [](float a) { return Point{-9 + 18.6f * sinf(a), -30 - 3.25f * sinf(a), 16.7f * cosf(a)}; };
    auto chest = [&](float t, float a) {
        float s = sinf(a), c = cosf(a);
        float r = 1 + .13f * sinf(pi * t) + .056f * sinf(7 * a - 4 * t);
        return waist(a) * (1 - t) + Point{-6 + 22 * s * r, -5 + 17 * s + 5 * s * s, 20 * c * r} * t +
               Point{0, 0, 2.1f * sinf(pi * t) * c};
    };
    m.surface(linen, Satin, 22, 56, chest);
    m.sweep(
        gold, Metal, [&](float t) { return waist(t * 2 * pi); }, [](float) { return 1.65f; }, 1, 64, 10,
        {0, 1, 0});
    auto skirt = [&](float t, float a) {
        float s = sinf(a), c = cosf(a);
        float wave = sinf(7 * a - 2 * t) + .45f * cosf(11 * a - t);
        Point end = {-22 + 29 * s, -51 - 5 * s + 2 * wave, 20 * c};
        return waist(a) * (1 - t) + end * t + Point{s, 0, c} * (3.6f * sinf(pi * t) + 3.4f * wave * t);
    };
    m.surface(linen, Satin, 27, 56, [&](float v, float a) {
        float t = std::min(1.f, 1.29f * v), fold = (1.29f * v - t) / .29f;
        return skirt(t, -a) * (1 - fold) + Point{-20, -43, 0} * fold;
    });
    m.sweep(
        0xffdb92, Metal, [&](float t) { return skirt(.96f, t * 2 * pi); }, [](float) { return .51f; }, 1, 64,
        8, {0, 1, 0});
    // 斜披带绕过肩膀，末端向后飘起。
    auto sash = [&](float t) {
        return chest(.84f, t * 2 * pi) + Point{1.2f * sinf(t * 2 * pi), .5f, 1.1f * cosf(t * 2 * pi)};
    };
    m.sweep(ribbon, Satin, sash, [](float t) { return 5.3f + 1.6f * cosf(4 * pi * t); }, .56f, 64, 16,
            {.66f, -.75f, 0});
    m.sweep(
        linen, Satin, [&](float t) { return chest(1, t * 2 * pi); }, [](float) { return 1.43f; }, 1, 64, 8,
        {.66f, -.75f, 0});
    for (float s : {-1.f, 1.f}) {
        m.oval(ribbon, {11 + s * 2, -34 + s * 3, 5}, {5, 3.5f, 3}, Satin, s * .54f, 16);
    }
    m.bead(gold, {11, -33, 8}, 2.71f);
    m.bead(gold, {8.2f, 2.3f, 22.64f}, 4.12f);
    heart(m, ribbon, {8.2f, 2.7f, 26.36f}, 3.04f);
    m.joint = Scarf;
    constexpr Point trail[] = {{-25, -21, 3}, {-47, -23, -5}, {-64, -12, -8}, {-79, -16, -3}, {-88, -33, 4}};
    m.surface(ribbon, Satin, 38, 18, [&](float t, float a) {
        Point p = spline(trail, t);
        Point dir = unit(cross(spline(trail, t + .005f) - spline(trail, t - .005f), {0, 0, 1}));
        float w = sinf(a), r = 3.6f + 6 * t;
        return p + dir * (w * r) +
               Point{0, 0, 1.32f * cosf(a) * (1 - powf(t, 18)) + 1.87f * sinf(w * 3 + 8 * t)} +
               Point{0, 5 * std::abs(w) - 4 * w, 0} * powf(t, 6);
    });
    m.joint = Body;
}

inline void flight(Mesh& m) {
    // 后腿屈膝，另一腿伸直。膝盖、脚踝与脚背分别收放。
    constexpr Point extended[] = {{-10, -42, 1}, {-16, -55, 1}, {-26, -67, 5}, {-38, -78, 7}};
    constexpr Point bent[] = {{-21, -41, 4}, {-33, -52, 12}, {-44, -52, 15}, {-53, -44, 15}};
    for (bool up : {true, false}) {
        auto& p = up ? bent : extended;
        m.sweep(
            peach, Satin, [&](float t) { return spline(p, t); },
            [=](float t) { return (9.2f - 3.4f * t + 1.8f * sinf(t * pi)) * (1 - .86f * powf(t, 10)); }, .94f,
            24, 20);
    }
    foot(m, extended[3] + Point{1.6f, 2.1f, 0}, -.4f, 1.02f);
    foot(m, bent[3] + Point{2, -1, 0}, -1.08f, .95f);
    m.oval(peach, {-9, -7, 0}, {21.5f, 30, 18}, Satin, -.28f, 32);
    toga(m);
}

inline void bow(Mesh& m) {
    // 手、弓把与箭杆接触点始终保持相同的空间关系。
    m.arc(peach, {5, 6, 0}, {18, -1, 8}, {31, 4, 17}, {53, 11, 29}, 8.2f, 1.2f, .74f, 1, Satin, 24);
    m.oval(peach, {54, 11, 30}, {7.5f, 8.74f, 6.55f}, Satin, 0, 22);
    m.arc(gold, {57, -1, 35}, {57, 7, 35}, {57, 16, 35}, {57, 24, 35}, 3.92f, 1, 1, 1, Metal, 4);
    for (int i = 0; i < 4; i++)
        m.oval(peach, {59, 15.3f - i * 3.34f, 38.4f}, {4.55f, 2.16f, 2.41f}, Satin, .21f, 16);
    m.oval(peach, {52.45f, 15, 36}, {2.96f, 5.1f, 3}, Satin, .25f, 18);
    for (float s : {-1.f, 1.f}) {
        Point start{57, 11.5f + s * 11.5f, 35}, tip{42, 11.5f + s * 51, 35};
        m.ring(gold, start, 4.34f, 4.34f, 1.45f, 0, 0, 28);
        m.arc(ribbon, start, {64, 11.5f + s * 32, 35}, {43, 11.5f + s * 42, 35}, tip, 4.55f, .88f, .41f, .83f,
              Gloss, 22);
        m.arc(0xffb195, start + Point{0, 0, 3.55f}, {64, 11.5f + s * 32, 39}, {43, 11.5f + s * 42, 39}, tip,
              .64f, 0, 0, 1, Satin, 16);
        Point scroll[] = {tip,
                          {43, 11.5f + s * 54, 35},
                          {47, 11.5f + s * 56, 35},
                          {50, 11.5f + s * 53, 35},
                          {47, 11.5f + s * 51, 35},
                          {46, 11.5f + s * 53, 35}};
        m.sweep(
            gold, Metal, [&](float t) { return spline(scroll, t); }, [](float t) { return 2.4f - 1.91f * t; },
            1, 18, 10);
        m.bead(gold, tip, 2.26f);
        m.joint = String;
        Point nock{0, 12, 39};
        m.arc(0xffe4ab, nock, nock + (tip - nock) * (1.f / 3), tip - (tip - nock) * (1.f / 3), tip, .48f, 1,
              1, 1, Satin, 3);
        m.joint = Body;
    }
}

inline void aim(Mesh& m) {
    m.joint = Arrow;
    m.arc(0xbc5935, {-7, 11.1f, 39}, {20, 14.5f, 39}, {54, 18.75f, 39}, {78, 21.75f, 39}, 1.05f, 1, 1, 1,
          Gloss, 4);
    m.bead(gold, {74, 21.25f, 39}, 1.69f);
    auto first = m.vertices.size();
    heart(m, ribbon, {}, 7.89f);
    m.transform(first, [](Point p) { return roll(p, 1.696f) + Point{80, 22, 39}; });
    for (float s : {-1.f, 1.f})
        m.arc(ribbon, {6, 12.75f, 39}, {2, 12.25f + 2 * s, 39}, {-2, 11.75f + 2 * s, 39},
              {-7, 11.1f + 4 * s, 39}, 1.66f, 0, .91f, .6f, Satin, 8);
    m.joint = DrawHand;
    constexpr Point arm[] = {{-18, 4, 1}, {-29, 4, 9}, {-32, 3, 19}, {-24, 6, 29}, {-8, 10, 38}};
    m.sweep(
        peach, Satin, [&](float t) { return spline(arm, t); },
        [](float t) { return 8.74f - 2.68f * powf(t, 3); }, 1, 30, 20, {0, 1, 0});
    m.oval(peach, {-7, 10.5f, 38}, {8.1f, 7.43f, 6.3f}, Satin, .15f, 22);
    for (int i = 0; i < 4; i++)
        m.oval(peach, {-2 - i * .71f, 15 - i * 3.04f, 42}, {4.61f, 2.14f, 2.48f}, Satin, -.16f, 14);
    m.oval(peach, {-6, 15, 38}, {6.5f, 3.2f, 3.4f}, Satin, .28f, 16);
    m.joint = Body;
}

}  // namespace cherub
}  // namespace onebox::android::blessing
