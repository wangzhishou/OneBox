#pragma once

#include "BlessingSculpture.hpp"
#include "GuanyinSculpture.hpp"
#include "CherubSculpture.hpp"

namespace onebox::android::blessing {

inline void angel(Mesh& m) {
    cherub::wings(m, false);
    cherub::tunic(m);
    cherub::prayer(m);
    cherub::head(m, false);
    m.joint = Halo;
    m.ring(gold, {-3, 91, 2}, 32, 29, 1.64f, .36f, .085f, 88);
    m.ring(0xffdf94, {-3, 91, 2}, 34, 31, .49f, .36f, .085f, 88);
}

inline void cupid(Mesh& m) {
    cherub::wings(m, true);
    cherub::flight(m);
    cherub::head(m, true);
    cherub::bow(m);
    cherub::aim(m);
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
