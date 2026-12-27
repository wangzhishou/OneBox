#pragma once

#include "BlessingSculpture.hpp"

namespace onebox::android::blessing::guanyinArt {

// 原图 724 × 724，正投影每单位约 3.1 个图稿单位。控制点沿纵向取截面，
// 左右共用轮廓；深度、衣褶及手势独立建模，绕到背面仍是完整的实体。
constexpr Color porcelain = 0xfffcf6, silk = 0xf2f5ff, flesh = 0xffd8b4, hair = 0x221d24;
constexpr float haloY = 54, haloZ = -31;

template <size_t N>
inline Point spline(const Point (&p)[N], float t) {
    float k = std::clamp(t, 0.f, 1.f) * (N - 1);
    int i = std::min(int(k), int(N) - 2);
    float v = k - i, u = 1 - v;
    Point a = p[i], b = p[i + 1];
    Point da = (b - p[std::max(0, i - 1)]) * .5f;
    Point db = (p[std::min(int(N) - 1, i + 2)] - a) * .5f;
    return a + (b - a) * (v * v * (3 - 2 * v)) + (da * u - db * v) * (u * v);
}

inline void aureole(Mesh& m) {
    m.joint = Halo;
    Point center{0, haloY, haloZ};
    m.surface(0xffe4bb, Light, 16, 96, [=](float t, float a) {
        float b = pi * t;
        return center + Point{42 * sinf(b) * sinf(a), 42 * sinf(b) * cosf(a), -1.65f * cosf(b)};
    });
    m.ring(gold, center, 42, 42, .86f, pi / 2, 0, 112);
    for (float s : {-1.f, 1.f})
        m.ring(gold, center + Point{0, 0, s * .61f}, 39.7f, 39.7f, .31f, pi / 2, 0, 96);
}

inline float bell(float x, float y) { return expf(-x * x - y * y); }

inline void face(Mesh& m) {
    // 截面从颏尖过下颌、颧弓到额头，鼻梁和唇峰直接塑在同一张皮肤上。
    constexpr Point skull[] = {{0, 27, 0},         {4.8f, 28.35f, 8.62f}, {9, 31, 11.46f}, {11.9f, 36, 12.1f},
                               {12.8f, 42, 12.9f}, {12.65f, 48, 12.7f},   {11.1f, 54, 11}, {7, 58, 7},
                               {0, 60, 0}};
    m.surface(flesh, Face, 60, 80, [&](float t, float a) {
        Point r = spline(skull, t);
        float x = r.x * sinf(a), y = r.y, z = cosf(a);
        float u = std::abs(x);
        float relief =
            1.48f * bell(x / 1.42f, (y - 38.1f) / 1.17f) + 1.13f * bell(x / 1.19f, (y - 40.4f) / 3.9f) +
            .34f * bell((u - 1.26f) / .65f, (y - 37.9f) / .71f) +
            .64f * bell((u - 6.85f) / 3.6f, (y - 39.2f) / 2.97f) -
            .49f * bell((u - 5.8f) / 3.5f, (y - 44) / 1.92f) + .64f * bell(x / 3.46f, (y - 34.2f) / 1.86f) +
            .64f * bell(x / 3.68f, (y - 30.25f) / 1.9f);
        return Point{x, y, 6.46f + r.z * z + std::max(z, 0.f) * relief};
    });
    for (float s : {-1.f, 1.f}) {
        m.oval(flesh, {s * 14.45f, 40, 8.05f}, {2.51f, 7.85f, 2.6f}, Satin, -s * .18f, 22);
        m.arc(0xf39d94, {s * 13.1f, 35, 9.6f}, {s * 14.9f, 38, 11.1f}, {s * 13.8f, 48, 11.1f},
              {s * 16, 45, 9}, .67f, .05f, 0);
        m.bead(gold, {s * 13.51f, 33.3f, 10.1f}, 1.19f);
        m.oval(0xfff1d4, {s * 13.51f, 31.85f, 10.1f}, {.88f, 1.3f, .88f}, Gloss, 0, 12);
    }
    m.bead(gold, {0, 50.4f, 18.51f}, .94f);
    m.oval(0xff7958, {0, 50.4f, 19.16f}, {.57f, .68f, .35f}, Gloss, 0, 12);
}

inline void coiffure(Mesh& m) {
    // 发际线沿额头起伏，向两鬓折下；发髻与宝冠随低眉一起转动。
    m.oval(hair, {0, 44, -3}, {15.55f, 21, 13}, Satin, 0, 40);
    m.oval(hair, {0, 64, -1}, {9.1f, 9.3f, 9.3f}, Satin, 0, 26);
    m.surface(hair, Satin, 25, 72, [](float t, float a) {
        float c = cosf(a), s = sinf(a);
        float brow = 54.8f + 1.4f * bell((std::abs(s) - .39f) / .28f, 0) - 16 * powf(std::abs(s), 8.f);
        float y = 39 + (brow - 39) * std::clamp(c * 3, 0.f, 1.f);
        // 向内翻卷发际，低视角也看不到冠底。
        float edge = std::max(0.f, 1 - 12 * t);
        float h = std::max(0.f, (12 * t - 1) / 11) * pi * .5f;
        float r = cosf(h) * (1 + .11f * sinf(2 * h) - .35f * edge * edge);
        float line = .12f * cosf(30 * a + 1.8f * sinf(2 * a) * t) * sinf(pi * t);
        return Point{(14.87f + line) * s * r, y + (65 - y) * sinf(h) + edge * .45f,
                     3 + (14.64f + line) * c * r};
    });
    // 金冠中央一瓣高起，两侧如意托起粉色宝珠。
    m.ring(gold, {0, 62.3f, 1}, 9.4f, 10.55f, 1.26f, .14f);
    m.ring(0xffdf8e, {0, 63.9f, 1}, 8.77f, 10.2f, .6f, .14f);
    for (float s : {-1.f, 1.f}) {
        m.arc(gold, {s * 1, 62, 11}, {s * 4, 64, 11}, {s * 6.5f, 66, 8}, {s * 7.3f, 70, 6}, 2.17f, 1, 0, .65f,
              Metal, 14);
        m.arc(gold, {s * 1, 62, 10}, {s * 7, 62, 10}, {s * 10.5f, 63, 4}, {s * 9.1f, 68, 3}, 1.65f, 1, 0,
              .81f, Metal, 12);
        m.bead(0xffe9a3, {s * 4.85f, 65.7f, 10.15f}, .84f, Gloss);
    }
    m.arc(gold, {0, 62, 11}, {0, 66, 12}, {0, 72, 10}, {0, 75, 8}, 3.85f, .68f, 0, .54f, Metal);
    m.oval(0xd94254, {0, 67, 13.1f}, {1.89f, 2.61f, 1.2f}, Gloss, 0, 22);
    m.bead(0xfff4d9, {0, 71.4f, 11.84f}, .84f, Gloss);
}

// 以从后脑内侧到外侧的半截面围成白纱，前缘沿额角向下垂至肩部。
inline Point veilSection(float t, float u) {
    constexpr Point profile[] = {{35, -16, 15},       {28, 9, 21},       {23.4f, 25, 17},
                                 {20.35f, 43, 16},    {18.9f, 57, 16},   {14.8f, 69, 16},
                                 {10.1f, 76.46f, 13}, {5.5f, 80.1f, 12}, {0, 81.8f, 11.5f}};
    Point r = spline(profile, t);
    float w = r.x, z = r.z;
    float top = std::clamp((t - .63f) / .37f, 0.f, 1.f);
    top = top * top * (3 - 2 * top);
    float hem = std::max(1 - 3 * t, 0.f);
    float inset = std::min(3.4f + 9 * hem, w * .24f);
    Point half[] = {{0, 0, -.57f},
                    {.28f * w, 0, -.51f},
                    {.63f * w, 0, -.31f},
                    {w - inset, 0, .38f},
                    {w - inset, -1, .74f},
                    {w - .68f * inset, 0, .93f},
                    {w - .32f * inset, 1, .93f},
                    {w, 2, .71f},
                    {w + .6f * (1 - top), 2, .25f},
                    {.96f * w, 1, -.26f},
                    {.78f * w, 0, -.74f},
                    {.46f * w, -1, -1.04f},
                    {0, -2, -1.16f}};
    Point p = spline(half, u);
    float fold = sinf(pi * u) * cosf(36 * u + 1.8f * t) * (.48f + 1.36f * hem);
    z *= 1 - .38f * hem * hem;
    return {p.x * (1 + fold * .056f),
            r.y + p.y * (1 - top) - hem * (4 + 3 * cosf(7 * u)) +
                top * (3.1f * sinf(pi * (u - .46f)) - 2.86f * p.z * p.z),
            p.z * z + fold * (1 - top)};
}

inline void veil(Mesh& m) {
    m.surface(silk, Satin, 50, 96, [](float t, float a) {
        float u = 1 - std::abs(a / pi - 1);
        Point p = veilSection(t, u);
        if (a > pi) p.x = -p.x;
        return p;
    });
    for (float s : {-1.f, 1.f}) {
        m.sweep(
            gold, Metal,
            [=](float t) {
                Point p = veilSection(t, 5.4f / 12);
                return Point{s * p.x, p.y, p.z + .09f};
            },
            [](float t) { return .37f * std::min(1.f, t * 6); }, 1, 56, 8);
    }
}

inline void mantle(Mesh& m) {
    constexpr Point robe[] = {{0, -69, 0},   {32, -67, 24}, {49, -61, 32}, {51, -53, 34},
                              {40, -42, 32}, {39, -30, 28}, {36, -12, 22}, {30, 6, 17},
                              {18, 16, 12},  {9, 21, 9},    {0, 24, 0}};
    m.surface(porcelain, Satin, 72, 72, [&](float t, float a) {
        Point r = spline(robe, t);
        float c = cosf(a), s = sinf(a);
        float pleat = cosf(12 * a + 1.7f * t) + .42f * cosf(19 * a - 4 * t);
        float lap = bell((r.y + 42) / 17, 0) * std::max(c, 0.f);
        float wave = .64f * r.y + 5 * s + 9 * c;
        r.z += lap * (6.4f + 1.26f * sinf(wave) + .42f * sinf(2 * wave));
        float fold = 1 + .027f * pleat * sinf(pi * t);
        return Point{r.x * s * fold, r.y - 4 * c, r.z * c * fold - 3};
    });
    constexpr Point neck[] = {{0, -6, 0},      {11, 1, 11},      {16, 5, 13.6f},   {15, 11, 13.6f},
                              {11, 18, 10.2f}, {7.4f, 24, 7.2f}, {7.5f, 33, 6.8f}, {0, 36, 0}};
    m.surface(flesh, Satin, 32, 48, [&](float t, float a) {
        Point r = spline(neck, t);
        return Point{r.x * sinf(a), r.y, 4 + r.z * cosf(a)};
    });

    // 两侧衣襟错落交叠，领缘的金线共用衣襟中心线和宽度。
    for (float s : {-1.f, 1.f}) {
        Point collar[] = {{s * 7, 21, 4},
                          {s * 12.5f, 15, 12},
                          {s * 11.6f, 5, 18},
                          {s * 4, -1, 21.25f + s * .56f},
                          {-s * 10, -9, 23.3f + s * .62f},
                          {-s * 24, -24, 19.6f},
                          {-s * 34, -42, 9}};
        // 内侧滚边向外摊成宽幅披帛，褶线从锁骨顺势向对侧膝盖展开。
        auto drape = [&](float t, float a) {
            Point p = spline(collar, t);
            Point dir = unit(cross(spline(collar, t + .01f) - spline(collar, t - .01f), {0, 0, 1})) * s;
            float k = (1 - sinf(a)) * .5f;
            float flare = std::clamp(5 * (t - .44f), 0.f, 1.f);
            float span = (12 + (s > 0 ? 15 : 8) * sinf(pi * t)) * std::min(1.f, 3.4f * t);
            float height = cosf(a) * (4.7f + 1.32f * cosf(13 * k + 3 * t));
            return p + dir * (2.8f - span * k) + Point{0, 0, height - (7 + 4 * flare) * k - 6 * k * k};
        };
        m.surface(porcelain, Satin, 38, 32, [&](float t, float a) { return drape(t, s * a); });
        m.sweep(
            gold, Metal, [&](float t) { return drape(t, .91f) + Point{0, 0, .08f}; },
            [](float t) { return .4f * std::min(1.f, 5 * t); }, 1, 38, 8);
        constexpr Point arm[] = {{0, -51, 0},  {9, -46, 11}, {14, -34, 20}, {15, -20, 21},
                                 {14, -5, 20}, {11, 7, 18},  {8, 15, 12},   {0, 19, 0}};
        m.surface(silk, Satin, 30, 42, [&](float t, float a) {
            Point r = spline(arm, t);
            float fold = 1 + .065f * cosf(7 * a + 6 * t);
            return Point{s * (30.65f - 12 * t * t) + r.x * sinf(a) * fold, r.y, r.z * cosf(a) * fold};
        });
    }
    // 项链沿同一组颈肩截面取点，侧向转动时金珠也贴合锁骨。
    auto chain = [&](float t) {
        float x = 2 * t - 1;
        Point r = spline(neck, (3.18f + 1.27f * x * x) / 7);
        float a = 1.26f * x;
        return Point{(r.x + .43f) * sinf(a), r.y, 4 + (r.z + .54f) * cosf(a)};
    };
    m.sweep(gold, Metal, chain, [](float) { return .45f; }, 1, 36, 8);
    for (int i = -4; i <= 4; i++) m.bead(gold, chain(.5f + i * .092f), i == 0 ? 1.94f : .87f);
    m.bead(0xffefc9, {0, 12.2f, 19.35f}, 1.23f, Gloss);
    m.oval(jade, {0, 9.22f, 18.72f}, {1.27f, 2.06f, 1.27f}, Gloss, 0, 18);
}

// 从袖内翻过袖口再沿前臂回落；袖边金环与翻边截面同轴。
inline void sleeve(Mesh& m, bool raised) {
    Point origin = raised ? Point{-23, -21, 32} : Point{16, -34, 34};
    Point axis = unit(raised ? Point{-.36f, -.87f, -.34f} : Point{.98f, -.19f, -.15f});
    Point side = unit(cross(axis, {0, 0, 1})), depth = cross(side, axis);
    constexpr Point cuff[] = {{0, 4, 0},  {4.7f, 2, 5.2f}, {6.1f, 0, 7}, {7.5f, -.45f, 8.5f}, {8.2f, .5f, 9},
                              {9, 5, 10}, {11, 14, 11},    {11, 21, 10}, {8, 26, 7},          {0, 29, 0}};
    auto section = [&](float t, float a) {
        Point r = spline(cuff, t);
        float bend = std::max(r.y, 0.f) / 29;
        Point center = origin + axis * r.y + Point{0, 0, -19} * (bend * bend);
        return center + side * (sinf(a) * r.x) + depth * (cosf(a) * r.z);
    };
    m.surface(porcelain, Satin, 36, 32, section);
    m.sweep(
        gold, Metal, [&](float t) { return section(.49f, 2 * pi * t); }, [](float) { return .64f; }, 1, 40, 8,
        axis);
}

inline void hands(Mesh& m) {
    sleeve(m, false);
    m.oval(flesh, {9, -34.45f, 34}, {12.1f, 3.96f, 5.11f}, Satin, .22f, 24);
    for (int i = 0; i < 4; i++) {
        float z = 36.85f - i * 2.02f, y = -36.05f + i * .36f;
        m.arc(flesh, {10, y, z}, {4, y - 1.46f, z}, {1, y - 1.16f, z}, {-5.6f - 2 * sinf(i), y + .2f, z},
              1.56f, 1.f, .39f, 1, Satin, 12);
    }
    m.arc(flesh, {13, -33.5f, 36}, {8, -29, 37}, {6, -32.4f, 38}, {-.65f, -32.3f, 37}, 1.73f, 1.55f, .39f);
    sleeve(m, true);
    m.arc(flesh, {-25, -27, 30}, {-23, -20, 33}, {-20, -17, 34}, {-19, -11, 35}, 3.86f, 1.11f, .94f);
    m.oval(flesh, {-19.7f, -11, 35}, {4.65f, 7, 3.5f}, Satin, -.16f, 24);
    m.arc(flesh, {-21, -9, 34}, {-22, -5, 34}, {-18, 1, 34}, {-19, 4.2f, 35}, 1.45f, 1.3f, .21f);
    m.arc(flesh, {-18, -14, 36}, {-14, -10, 37}, {-17, -5, 37}, {-15.6f, -.5f, 36}, 1.63f, 1.2f, .27f);
    for (int i = 0; i < 3; i++) {
        float y = -5.5f - i * 2.51f;
        m.arc(flesh, {-23.3f, y - 3, 35}, {-24, y + .5f, 38}, {-20.4f, y + .8f, 40},
              {-17.2f - i * .65f, y - 1.7f, 38.4f}, 1.31f, 1, .21f, 1, Satin, 12);
    }
}

inline void willow(Mesh& m) {
    m.joint = Branch;
    auto stem = [](float t) {
        float u = 1 - t;
        return Point{-16.9f, -10, 37.5f} * (u * u * u) + Point{-21, 4, 37} * (3 * u * u * t) +
               Point{-27, 10, 36} * (3 * u * t * t) + Point{-37, 16, 35} * (t * t * t);
    };
    m.sweep(0x47804c, Satin, stem, [](float t) { return .56f * (1 - .79f * t); }, 1, 22, 8);
    constexpr float nodes[] = {.83f, .72f, .64f, .465f, .42f};
    constexpr Point tips[] = {{-39.3f, 20.2f, 34},
                              {-40.5f, 9.8f, 37},
                              {-29.3f, 20.3f, 34},
                              {-35.3f, 3.9f, 38},
                              {-24.5f, 15.9f, 37}};
    for (int i = 0; i < 5; i++) {
        Point p = stem(nodes[i]), d = tips[i] - p;
        auto line = [&](float t) {
            return p + d * t + Point{-.81f, 1.2f, (i % 2 ? 1.52f : -.9f)} * sinf(pi * t);
        };
        m.sweep(
            i % 2 ? 0x52965c : 0x73ae65, Satin, line,
            [](float t) { return 1.91f * std::max(0.f, sinf(pi * t)) * (.76f + .47f * t); }, .33f, 14, 10);
        m.sweep(
            0xb3ce77, Satin, [&](float t) { return line(t) + Point{0, 0, .6f * sinf(pi * t)}; },
            [](float t) { return .21f * (1 - t); }, 1, 10, 6);
    }
}

inline void lotus(Mesh& m) {
    m.joint = Bloom;
    // 从莲心向外先展后收，每瓣有独立的弧脊、上翘尖端和向内卷的薄边。
    for (int row = 0; row < 3; row++) {
        bool leaf = row == 0;
        int count = leaf ? 8 : 10;
        float reach = leaf ? 76.f : (row == 1 ? 64.f : 59.f);
        float width = leaf ? 24.f : 19.65f;
        for (int i = 0; i < count; i++) {
            float angle = (i + (row == 2 ? 0.f : .5f)) * 2 * pi / count;
            float height = leaf ? 15.f : (row == 1 ? 22.f : 33.f);
            Color color = leaf ? 0x559d70 : (row == 1 ? 0xff9ca7 : 0xff7288);
            auto first = m.vertices.size();
            constexpr int rows = 17, sides = 16;
            m.surface(color, Satin, rows, sides, [=](float t, float a) {
                float h = sinf(pi * .5f * t) * .77f + .23f * t;
                float r = (leaf ? 0 : 17) + (reach - (leaf ? 0 : 17)) * h;
                float f = powf(std::max(0.f, sinf(pi * t)), leaf ? .91f : .78f);
                float x = -width * f * sinf(a);
                float y = (leaf ? -88 : -81) + height * t * t + f * cosf(a) * (leaf ? 4.7f : 6.3f);
                float z =
                    r - f * cosf(a) * t * (leaf ? 2 : 6) + f * (.48f * cosf(4 * a) + .16f * cosf(8 * a));
                return turn({x, y + x * x * .006f, z - x * x * .009f}, angle);
            });
            // 瓣根受相邻花瓣遮光，瓣尖更薄、更透。渐色写入已有顶点，不增加逐帧采样。
            for (int j = 0; j <= rows; j++) {
                float t = float(j) / rows;
                for (int k = 0; k < sides; k++) {
                    auto& v = m.vertices[first + j * sides + k];
                    v.red = uint8_t(v.red * (.68f + .32f * t));
                    v.green = uint8_t(v.green * (.39f + .76f * t));
                    v.blue = uint8_t(v.blue * (.64f + .53f * t));
                }
            }
        }
    }
    m.joint = Body;
    m.oval(0xf97b8c, {0, -70, 0}, {47, 10, 46}, Satin, 0, 32);
    m.oval(0x49896e, {0, -87, 0}, {31, 6, 31}, Satin, 0, 36);
}

}  // namespace onebox::android::blessing::guanyinArt

namespace onebox::android::blessing {
inline void guanyin(Mesh& m) {
    using namespace guanyinArt;
    aureole(m);
    m.joint = Head;
    face(m);
    coiffure(m);
    m.joint = Body;
    veil(m);
    mantle(m);
    hands(m);
    willow(m);
    lotus(m);
}
}  // namespace onebox::android::blessing
