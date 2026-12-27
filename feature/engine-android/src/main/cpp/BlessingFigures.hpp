#pragma once

#include "BlessingSculpture.hpp"

namespace onebox::android::blessing {

inline void childHead(Mesh& m, bool cupid) {
    m.joint = Head;
    m.oval(0xffcca6, {0, 0, 0}, {31, 29, 27}, Face, 0, 48);
    const Color hair = cupid ? 0xffaa30 : 0xffbc5e;
    m.oval(hair, {0, 9, -6}, {36, 34, 30}, Satin, 0, 36);
    for (float s : {-1.f, 1.f}) {
        m.oval(skin, {s * 29, -6, 4}, {6, 8, 5}, Satin, -s * .36f);
        m.oval(0xff9e80, {s * 30, -6, 8}, {3, 4, 1.5f}, Satin, -s * .36f);
        m.arc(0x995027, {s * 6, 7, 25}, {s * 9, 11, 25}, {s * 14, 12, 23}, {s * 18, 8, 20}, .92f, .2f, .1f);
        if (cupid && s > 0) {
            m.arc(ink, {6, -3, 26}, {10, 3, 26}, {15, 3, 24}, {19, -1, 21}, 1.45f, .3f, .25f);
            m.arc(ink, {15, 0, 24}, {17, 0, 23}, {19, 1, 22}, {20, 4, 20}, .72f, 1, 0);
        } else {
            m.oval(milk, {s * 12, -3, 24}, {5.45f, 6.3f, 2.6f}, Gloss);
            m.oval(0x733320, {s * 11.6f, -3.2f, 25.6f}, {4.6f, 5.55f, 2.2f}, Gloss);
            m.oval(ink, {s * 11.6f, -2.2f, 27}, {3.85f, 4.6f, 1.25f}, Gloss);
            m.bead(0xffffff, {s * 11.6f - 1.45f, .2f, 28}, 1.34f, Light);
            m.bead(0xffe5a9, {s * 11.6f + 1.4f, -5.6f, 27.4f}, .58f, Light);
            m.arc(ink, {s * 6, -1, 26}, {s * 8, 5, 26}, {s * 16, 6, 24}, {s * 18, -2, 22}, .98f, 0, .35f);
            m.arc(ink, {s * 16, 1, 23}, {s * 18, 1, 22}, {s * 19, 2, 21}, {s * 20, 4, 20}, .72f, 1, 0);
        }
        // 耳后层层向外翘起的鬓发。
        for (int i = 0; i < 3; i++) {
            float y = 17 - i * 10.f;
            m.arc(hair, {s * 24, y, -11}, {s * (40 + i), y - 6, -8}, {s * 35, y - 25, -9},
                  {s * (25 - i * 4), y - 15, -7}, 9, 1, 0, 1.45f);
        }
        m.arc(hair, {s * 19, -6, -12}, {s * 28, -18, -9}, {s * 25, -34, -8}, {s * 12, -24, -5}, 8.6f, 1, 0,
              1.3f);
        m.arc(hair, {s * 27, 21, 8}, {s * 27, 13, 18}, {s * 38, 2, 10}, {s * 40, 14, 1}, 7.6f, 1, 0);
    }
    m.oval(skin, {0, -7, 25.6f}, {1.82f, 1.36f, 1.58f});
    m.arc(0xae4039, {-5, -11.5f, 24.45f}, {-2, -15, 23}, {3, -15, 23}, {5, -11.5f, 24.45f}, .71f, .18f, .18f);
    // 金色发绺沿颅顶延伸，背面也保留分缝。
    for (int i = -4; i <= 4; ++i) {
        auto start = m.vertices.size();
        m.arc(hair, {0, 36, -6}, {14, 45, -5}, {38, 21, -3}, {31, -6, 0}, 9.3f, .6f, .2f, 1.3f);
        m.transform(start, [=](Point p) { return turn(p, i * .55f + 1.58f) + Point{0, 0, -5}; });
    }
    m.arc(hair, {4, 30, 12}, {0, 12, 32}, {-28, 7, 29}, {-30, 23, 13}, 10, 1, .05f);
    m.arc(0xffc457, {7, 28, 10}, {3, 28, 30}, {-13, 8, 33}, {-24, 17, 23}, 7, 1, 0);
    m.arc(hair, {4, 31, 13}, {19, 33, 20}, {16, 6, 25}, {35, 15, 3}, 9, 1, 0);
    m.arc(0xffc153, {3, 31, 18}, {0, 22, 31}, {-16, 9, 33}, {-30, 20, 17}, 6.4f, .85f, 0, .92f);
    m.arc(0xffde95, {-1, 28, 31}, {-6, 21, 39}, {-19, 10, 35}, {-26, 20, 23}, .94f, 0, 0, .54f);
    m.arc(0xffcf78, {8, 33, 19}, {16, 28, 29}, {18, 13, 31}, {26, 14, 18}, 1.3f, 0, 0, .5f);
    if (cupid) {
        for (int i = 0; i < 5; ++i) {
            auto start = m.vertices.size();
            m.arc(hair, {-5, 0, 0}, {-6, 15, 1}, {15, 9, 2}, {9, -2, 3}, 6, 1, .85f);
            m.arc(hair, {9, -2, 3}, {6, -8, 4}, {-4, -5, 5}, {2, 2, 6}, 5.1f, 1, 0);
            m.transform(start, [=](Point p) {
                return turn(p, (i - 2) * .44f) +
                       Point{(i - 2) * 12.f - 6, 28.f - 5 * std::abs(i - 2), 28.f - std::abs(i - 2) * 5};
            });
        }
    }
}

inline void wings(Mesh& m, bool small) {
    m.joint = Wing;
    for (float s : {-1.f, 1.f}) {
        auto start = m.vertices.size();
        for (int i = 0; i < 10; ++i) {
            float t = i / 9.f;
            float x = 99 - 44 * t * t, y = 88 - 119 * t;
            m.arc(i % 2 ? 0xeaf1ff : pearl, {15, 0, -17}, {46, -4 - i * 3.f, -22},
                  {x - 11, y - 49 + 48 * t, -33}, {x, y, -23 + 11 * t}, 8.6f, .15f, 0, .54f);
        }
        for (int row = 0; row < 2; ++row)
            for (int i = 0; i < 7; ++i) {
                float t = i / 6.f, x = 76 - 17 * row - 28 * t * t, y = 49 - 16 * row - (81 - 11 * row) * t;
                float z = -16.f + row * 6;
                m.arc(row ? milk : 0xfffbff, {12, 0, z}, {34, -4 - 22 * t, z + 2},
                      {x - 5, y - 18 + 15 * t, z}, {x, y, z + 2}, 8 - row, .28f, 0, .64f);
            }
        m.transform(start, [=](Point p) {
            if (small) p = {p.x * .62f, p.y * .55f, p.z * .8f};
            return Point{p.x * s, p.y, p.z};
        });
    }
    m.joint = Body;
}

// 伞状裙摆的褶皱从腰部向外散开，滚边与布料共用轮廓。
inline void gown(Mesh& m, Point center, float height, float width, float drift) {
    auto cloth = [=](float t, float a) {
        float wave = sinf(9 * a + t * 1.8f);
        float r = width * (.46f + .54f * t + .056f * t * wave);
        return center + Point{r * sinf(a) + drift * t * t, -height * t + t * t * (2.3f * wave + 3 * cosf(a)),
                              .8f * r * cosf(a)};
    };
    m.surface(milk, Satin, 26, 96, [=](float u, float a) {
        float t = std::min(1.f, u * 1.3f);
        float close = std::max(0.f, (u * 1.3f - 1) / .3f);
        return cloth(t, -a) * (1 - close) + (center + Point{drift, -height + 6, 0}) * close;
    });
    m.sweep(
        gold, Metal, [=](float t) { return cloth(.973f, 2 * pi * t); }, [](float) { return .84f; }, 1, 112, 8,
        {0, 1, 0});
}

inline void angel(Mesh& m) {
    wings(m, false);
    gown(m, {0, -17, 0}, 60, 38, -8);
    m.oval(milk, {0, -6, 0}, {25, 28, 20});
    m.ring(gold, {0, -20, 0}, 23, 19, 2);
    m.ring(gold, {0, 9, 0}, 18, 16, 1.6f, .34f);
    m.bead(gold, {0, 4, 20.4f}, 2.6f);
    m.bead(0x5ed5ed, {0, 4, 22}, 1.7f, Gloss);
    for (float s : {-1.f, 1.f}) {
        m.oval(skin, {s * 9, -77 + 3 * s, 3}, {6.3f, 12, 7}, Satin, -.3f);
        m.arc(pearl, {s * 15, 3, 0}, {s * 29, -5, 7}, {s * 21, -30, 15}, {s * 11, -19, 23}, 12, .85f, 1,
              .98f);
        m.ring(gold, {s * 11, -19, 23}, 11.6f, 12, 1.1f, .66f, s * .58f);
        m.oval(milk, {s * 11, -19, 23}, {9.6f, 6.5f, 7.5f});
        m.oval(skin, {s * 4, -10, 28}, {4.4f, 13, 5}, Satin, s * .31f, 26);
        for (int j = 0; j < 3; j++)
            m.oval(skin, {s * (2.6f + j * .5f), -6 - j * 1.f, 30 - j * 2.4f}, {1.85f, 7, 1.75f}, Satin,
                   s * .30f, 12);
        m.oval(skin, {s * 3, -13, 32}, {2.5f, 5, 2.3f}, Satin, s * .3f);
    }
    auto start = m.vertices.size();
    childHead(m, false);
    m.transform(start, [](Point p) { return p + Point{0, 40, 1}; });
    m.joint = Halo;
    m.ring(gold, {0, 91, 0}, 29, 26, 2.45f, .15f, .09f);
    m.ring(0xffed9e, {0, 91, 0}, 32, 29, .48f, .15f, .09f);
}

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

inline void cupid(Mesh& m) {
    auto start = m.vertices.size();
    wings(m, true);
    m.transform(start, [](Point p) { return p + Point{-20, 1, -3}; });
    // 一腿向后踢，一腿舒展。
    m.arc(skin, {-22, -41, 0}, {-24, -54, 2}, {-42, -76, 8}, {-47, -81, 9}, 8.7f, 1, .62f);
    m.oval(skin, {-48, -84, 10}, {6, 10, 7}, Satin, -.44f);
    m.arc(skin, {-22, -40, 3}, {-27, -51, 8}, {-44, -59, 13}, {-56, -53, 13}, 9.5f, 1, .74f);
    m.oval(skin, {-59, -50, 14}, {6.8f, 11, 7}, Satin, .52f);
    m.oval(skin, {-13, -15, 0}, {20, 30, 17}, Satin, -.39f);
    gown(m, {-19, -26, 0}, 23, 26, -7);
    m.ring(gold, {-19, -27, 0}, 19, 16, 1.9f, .12f, .33f);
    m.ring(milk, {-14, -12, 0}, 22.5f, 17.5f, 5.1f, .28f, .68f);
    m.ring(rose, {-14, -15, 0}, 24, 20, 4.7f, .33f, .68f);
    m.ring(0xffaca6, {-14, -12, 0}, 24, 20, 1.4f, .33f, .68f);
    m.joint = Scarf;
    m.arc(rose, {-30, -26, 0}, {-60, -44, 0}, {-54, -9, 2}, {-90, -35, 5}, 5.1f, 1, 1.6f, .32f);
    m.arc(0xff879a, {-32, -24, -1}, {-53, -18, -5}, {-54, -50, -1}, {-76, -48, 5}, 3.7f, 1, .2f, .36f);
    start = m.vertices.size();
    childHead(m, true);
    m.transform(start, [](Point p) {
        p = turn(p, .23f);
        return Point{.97f * p.x - .24f * p.y - 14, .24f * p.x + .97f * p.y + 34, p.z + 1};
    });
    m.joint = Body;
    m.arc(skin, {0, -3, 0}, {19, -10, 6}, {38, -8, 19}, {54, 0, 32}, 8.1f, 1, .66f);
    m.bead(rose, {2, -5, 18}, 4, Gloss);
    for (float s : {-1.f, 1.f}) {
        Point tip{43, 4 + 46 * s, 34};
        m.arc(rose, {56, 4, 34}, {68, 4 + 29 * s, 34}, {38, 4 + 37 * s, 34}, tip, 3.9f, 1, .33f, .94f, Gloss);
        m.arc(gold, {56, 4, 37}, {68, 4 + 29 * s, 37}, {38, 4 + 37 * s, 36}, tip, .92f, 1, .24f, 1, Metal);
        m.arc(gold, tip, {44, 4 + 53 * s, 34}, {55, 4 + 48 * s, 34}, {47, 4 + 45 * s, 34}, 1.85f, 1, .2f, 1,
              Metal);
        m.ring(gold, {58, 4 + 13 * s, 34}, 4, 4, 1.75f);
        m.joint = String;
        m.arc(milk, {-15, -5, 36}, {4.33f, -5 + (tip.y + 5) / 3, 35}, {23.66f, tip.y - (tip.y + 5) / 3, 34},
              tip, .53f, 1, 1, 1, Satin, 3);
        m.joint = Body;
    }
    m.oval(skin, {54, 0, 35}, {8, 8, 6});
    for (int i = 0; i < 4; i++) m.oval(skin, {57, 4 - i * 3.f, 39}, {5, 2, 3}, Satin, .16f, 14);
    m.joint = Arrow;
    m.arc(0xbb552b, {-23, -6, 39}, {4, -2, 39}, {53, 5, 39}, {73, 8, 39}, 1.18f, 1, 1, 1, Gloss);
    start = m.vertices.size();
    heart(m, rose, {}, 7.4f);
    m.transform(start, [](Point p) { return Point{-p.y + 75, p.x + 9, p.z + 39}; });
    m.joint = DrawHand;
    m.arc(skin, {-26, -3, 1}, {-48, -17, 17}, {-34, -12, 31}, {-19, -6, 36}, 8, 1, .7f);
    m.oval(skin, {-17, -6, 37}, {8, 6.5f, 6}, Satin, .34f);
    for (int i = 0; i < 3; i++) m.oval(skin, {-13, -3 - i * 3.f, 41}, {4.9f, 1.9f, 2.6f}, Satin, -.16f, 14);
}

inline void lotus(Mesh& m) {
    m.joint = Bloom;
    for (int row = 0; row < 3; row++)
        for (int i = 0; i < 12; i++) {
            float angle = (i + .5f * row) * pi / 6;
            float reach = 73 - 12.f * row, height = 10 + 12.f * row;
            auto start = m.vertices.size();
            m.sweep(
                row == 0 ? 0x429f83 : (row == 1 ? 0xea527a : 0xff889b), Satin,
                [=](float t) { return Point{0, -85 + height * t * t, reach * t}; },
                [=](float t) { return (21 - row) * powf(std::max(0.f, sinf(pi * t)), .77f); }, .38f, 22, 16,
                {0, 1, 0});
            m.transform(start, [=](Point p) { return turn(p, angle); });
        }
    m.joint = Body;
    // 莲心的金色花蕊。
    for (int i = 0; i < 24; i++) {
        float a = i * pi / 12;
        m.bead(gold, turn({0, -57, 42}, a), 1.65f);
    }
    m.oval(jade, {0, -85, 0}, {34, 7, 34});
    m.ring(gold, {0, -89, 0}, 31, 31, 1.45f);
}

inline void willow(Mesh& m) {
    m.joint = Branch;
    m.arc(0x539353, {-20, -11, 36}, {-22, 14, 36}, {-33, 21, 35}, {-44, 26, 34}, .85f, 1, .28f);
    for (int i = 0; i < 7; ++i) {
        float s = i % 2 ? 1 : -1, t = i / 6.f;
        Point p = {-24 - 19 * t, 9 + 18 * t, 36};
        Point q = p + Point{s * 7 - 7, 7 + s * 6, 1};
        m.arc(i % 2 ? 0x66c272 : 0x198458, p, p + Point{s * 3, 6, 0}, q + Point{2, 0, 1}, q, 2.35f, .03f, 0,
              .43f);
        m.arc(0xd8df70, p, p + Point{s * 3, 6, 1}, q + Point{2, 0, 1}, q, .28f, 1, 0);
    }
    m.oval(skin, {-21, -7, 37}, {5, 8, 4}, Satin, -.24f);
    for (int i = 0; i < 3; i++) m.oval(skin, {-22, -3 - i * 2.1f, 40}, {3.5f, 1.4f, 1.6f}, Satin, -.44f, 12);
    m.oval(skin, {-19, 0, 36}, {1.55f, 7, 2}, Satin, -.17f);
    m.oval(skin, {-18, -5, 39}, {1.72f, 5, 2}, Satin, .45f);
}

inline void guanyin(Mesh& m) {
    // 金轮与珠边在披帛之后，侧视保留轮缘厚度。
    m.joint = Halo;
    m.oval(0xffd886, {0, 47, -28}, {44, 44, 3}, Satin, 0, 64);
    m.ring(gold, {0, 47, -28}, 46, 46, 1.27f, pi / 2);
    m.ring(0xffdf98, {0, 47, -27}, 42, 42, .78f, pi / 2);
    for (int i = 0; i < 40; i++) {
        float a = i * (pi / 20);
        m.bead(gold, {44 * sinf(a), 47 + 44 * cosf(a), -27}, .69f);
    }
    m.joint = Body;
    m.oval(milk, {0, -50, 0}, {49, 25, 37});
    m.oval(milk, {0, -15, 0}, {32, 43, 24});
    // 颈肩连续曲面，项链落在锁骨下方。
    m.surface(0xffcfad, Satin, 22, 40, [](float t, float a) {
        float r = 8 + 10 * (1 - t) * (1 - t);
        return Point{r * sinf(a), 3 + 25 * t, (r + 2) * cosf(a) + 4};
    });
    m.oval(0x252033, {0, 44, -1}, {17, 22, 16});
    m.oval(0x272136, {0, 64, 0}, {11, 11, 11});
    m.joint = Head;
    m.oval(0xffcea9, {0, 40, 4}, {14.8f, 18, 14}, Face, 0, 42);
    for (float s : {-1.f, 1.f}) {
        m.oval(skin, {s * 14, 37, 5}, {3, 6, 3});
        m.oval(gold, {s * 14, 29, 8}, {1.4f, 3, 1.4f}, Metal);
        m.arc(ink, {s * 2.7f, 45, 17.4f}, {s * 5, 47, 17.1f}, {s * 9, 47, 15}, {s * 11, 44, 13}, .59f, .24f,
              .1f);
        m.arc(ink, {s * 2.7f, 40, 17.8f}, {s * 5, 38, 17.3f}, {s * 8, 38, 16}, {s * 10, 41, 14.4f}, .63f,
              .26f, .12f);
        m.arc(0x252033, {0, 54, 13}, {s * 8, 57, 14}, {s * 13, 53, 11}, {s * 14, 41, 7}, 3.2f, 1, .23f);
    }
    m.bead(0xd84331, {0, 46, 17.4f}, .96f, Gloss);
    m.oval(skin, {0, 37, 17.3f}, {1.1f, 2.4f, 1.2f});
    m.arc(0xd14a51, {-3, 32, 16.4f}, {-1, 30.6f, 16.4f}, {1, 30.6f, 16.4f}, {3, 32, 16.4f}, .66f, .14f, .14f);
    m.joint = Body;
    m.ring(gold, {0, 60, 0}, 12, 14, 1.7f);
    for (int i = -2; i <= 2; i++)
        m.oval(gold, {i * 3.5f, 64 - std::abs(i) * 1.f, 14}, {2.6f, 6.f - std::abs(i), 1.8f}, Metal,
               -i * .33f);
    m.oval(jade, {0, 64, 16}, {2.1f, 3, 1.63f}, Gloss);
    // 白纱从额上向后包住发髻，下沿沿肩部展开。
    for (float s : {-1.f, 1.f}) {
        m.arc(pearl, {0, 76, 0}, {s * 26, 72, 0}, {s * 15, 24, -1}, {s * 31, 7, -1}, 5.8f, 1, 1.36f, 3.36f);
        m.oval(pearl, {s * 27, 9, -2}, {8, 11, 22}, Satin, s * .54f);
        m.arc(gold, {0, 76, 19.5f}, {s * 26, 72, 19.5f}, {s * 15, 24, 18.5f}, {s * 31, 7, 25.6f}, .67f, 1,
              .05f, 1, Metal, 28);
        m.arc(pearl, {s * 20, 11, 0}, {s * 37, 0, 2}, {s * 46, -52, 6}, {s * 18, -42, 14}, 14, 1, 1.24f,
              1.35f);
        m.arc(milk, {s * 21, 16, 10}, {s * 17, -16, 32}, {-s * 8, -7, 27}, {-s * 31, -39, 26}, 7, .78f, 1.4f,
              .62f);
        m.arc(gold, {s * 16, 17, 13}, {s * 15, -8, 34}, {-s * 9, -8, 31}, {-s * 32, -34, 30}, .69f, 1, 1, 1,
              Metal);
        for (int j = 0; j < 8; j++) {
            float t = j / 8.f;
            m.bead(gold, {s * (1 + 12 * t), 7 + 8 * t * t, 21.7f - 8 * t * t}, 1.04f);
        }
        for (int j = 0; j < 3; j++) {
            float y = -37 - j * 7.f;
            m.arc(pearl, {s * 39, y, 6}, {s * 32, y - 3, 38}, {s * 5, y - 5, 36}, {-s * 21, y - 16, 31}, 6,
                  .6f, .26f, .72f);
        }
    }
    m.oval(pearl, {0, 32, -12}, {22, 46, 11});
    m.oval(jade, {0, 4, 23}, {2, 3, 1.7f}, Gloss);
    m.ring(gold, {0, 4, 23}, 2.4f, 3.4f, .55f, pi / 2);
    m.arc(milk, {-28, -31, 15}, {-28, -24, 24}, {-27, -19, 31}, {-22, -13, 34}, 10, 1.4f, .88f);
    m.ring(gold, {-22, -13, 34}, 9, 8, 1, .5f, -.31f);
    m.oval(skin, {8, -29, 37}, {10, 3.3f, 5}, Satin, .06f);
    m.oval(skin, {7, -26, 39}, {5.4f, 1.45f, 2}, Satin, .4f);
    m.oval(milk, {17, -30, 35}, {5, 9, 8});
    for (int j = 0; j < 3; j++)
        m.oval(skin, {1.f, -29 + j * .47f, 40 - j * 2.f}, {6, 1.1f, 1.3f}, Satin, .08f, 12);
    m.arc(milk, {31, -39, 13}, {30, -34, 25}, {28, -30, 32}, {17, -30, 35}, 11, 1.27f, .84f);
    m.ring(gold, {17, -30, 35}, 9, 9, 1, .4f, 1.44f);
    willow(m);
    lotus(m);
}

inline void arrowBurst(Mesh& m) {
    m.arc(gold, {-14, 0, 0}, {-10, 0, 0}, {0, 0, 0}, {8, 0, 0}, .7f, 1, 1, 1, Metal, 2);
    auto start = m.vertices.size();
    heart(m, rose, {}, 4);
    m.transform(start, [](Point p) { return Point{8 - p.y, p.x, p.z}; });
    for (float s : {-1.f, 1.f})
        m.arc(rose, {-8, 0, 0}, {-9, s, 0}, {-12, 2 * s, 0}, {-14, 3 * s, 0}, 1.55f, .2f, 0, .6f, Satin, 4);
}

inline void feather(Mesh& m) {
    m.arc(pearl, {0, -10, 0}, {5, -3, 0}, {4, 3, 0}, {-1, 12, 0}, 3.35f, 0, 0, .32f, Satin, 10);
    m.arc(gold, {-2, -13, 1}, {6, -3, 1}, {2, 5, 1}, {-1, 12, 1}, .46f, .9f, 0, 1, Metal, 9);
    for (float s : {-1.f, 1.f})
        for (int i = 0; i < 4; i++) {
            float y = i * 2.8f - 8;
            m.arc(milk, {2, y, 0}, {2 + s * 2, y + 2, 0}, {2 + s * 4, y + 3, 0}, {2 + s * 4, y + 5, 0}, 1.3f,
                  .2f, 0, .48f, Satin, 4);
        }
}

inline void dew(Mesh& m) {
    m.arc(0x56dfe9, {0, -5, 0}, {0, -4, 0}, {0, 1, 0}, {0, 7, 0}, 3.55f, 0, 0, 1, Gloss, 9);
    m.bead(milk, {-1, 0, 3.2f}, .86f, Light);
}

inline void star(Mesh& m) {
    for (float s : {-1.f, 1.f}) {
        m.arc(0xffdd69, {0, 0, 0}, {0, s, 0}, {0, 3 * s, 0}, {0, 7 * s, 0}, 1.62f, 1, 0, .5f, Light, 3);
        m.arc(0xffe288, {0, 0, 0}, {s, 0, 0}, {3 * s, 0, 0}, {4 * s, 0, 0}, 1.55f, 1, 0, .5f, Light, 3);
    }
    m.oval(milk, {0, 0, 1}, {1.28f, 1.28f, 1.28f}, Light, 0, 6);
}

}  // namespace onebox::android::blessing
