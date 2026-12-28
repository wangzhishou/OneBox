#pragma once

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <vector>

namespace onebox::android::blessing {

// 统一雕塑坐标：Y 向上，Z 朝镜头，正视图约 200 单位宽。只在换角色时细分曲面。
constexpr float pi = 3.14159265f;
struct Point {
    float x, y, z;
    Point operator+(Point b) const { return {x + b.x, y + b.y, z + b.z}; }
    Point operator-(Point b) const { return {x - b.x, y - b.y, z - b.z}; }
    Point operator*(float s) const { return {x * s, y * s, z * s}; }
};
inline Point cross(Point a, Point b) {
    return {a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x};
}
inline Point unit(Point a) {
    return a * (1.f / std::sqrt(std::max(1e-12f, a.x * a.x + a.y * a.y + a.z * a.z)));
}
inline Point turn(Point p, float a) {
    return {p.x * cosf(a) + p.z * sinf(a), p.y, p.z * cosf(a) - p.x * sinf(a)};
}

// Catmull-Rom 插值，截面或扫掠路径均通过全部控制点。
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

inline float bell(float x, float y) { return expf(-x * x - y * y); }

using Color = uint32_t;
constexpr Color gold = 0xffbd43, milk = 0xfff9ef, pearl = 0xfffaff, rose = 0xf44a72,
                jade = 0x38b595;
// 数值与 BlessingFigureShader.hpp 中的材质、关节编号对应。
enum Finish { Satin, Metal, Gloss, Face, Light, Skin, Hair, Feather };
enum Joint { Body, Head, Wing, Halo, Branch, Bloom, DrawHand, String, Arrow, Scarf, Hem, BowLimb };
struct Vertex {
    Point position, normal;
    uint8_t red, green, blue, finish;
    float joint;
};

struct Mesh {
    std::vector<Vertex> vertices;
    std::vector<uint32_t> indices;
    Joint joint = Body;

    // 沿闭合截面连接相邻环，用参数曲面的两条切线求平滑法线。
    template <typename Surface>
    void surface(Color color, Finish finish, int rows, int sides, Surface at) {
        const auto first = static_cast<uint32_t>(vertices.size());
        for (int i = 0; i <= rows; ++i) {
            float t = float(i) / rows;
            for (int j = 0; j < sides; ++j) {
                float a = 2 * pi * j / sides;
                vertices.push_back({at(t, a),
                                    {},
                                    uint8_t(color >> 16),
                                    uint8_t(color >> 8),
                                    uint8_t(color),
                                    uint8_t(finish),
                                    float(joint)});
            }
        }
        for (int i = 0; i <= rows; ++i) {
            for (int j = 0; j < sides; ++j) {
                auto k = first + i * sides + j;
                auto next = first + i * sides + (j + 1) % sides;
                auto prev = first + i * sides + (j + sides - 1) % sides;
                // 尖端借相邻环的切线，避免极点退化。
                int offset = i == 0 ? sides : (i == rows ? -sides : 0);
                Point tangent = vertices[next + offset].position - vertices[prev + offset].position;
                Point along =
                    vertices[i == rows ? k : k + sides].position - vertices[i ? k - sides : k].position;
                vertices[k].normal = unit(cross(tangent, along));
                if (i != rows) {
                    indices.insert(indices.end(), {k, next, k + sides, next, next + sides, k + sides});
                }
            }
        }
    }

    void oval(Color color, Point p, Point r, Finish finish = Satin, float roll = 0, int n = 28) {
        surface(color, finish, n / 2, n, [=](float t, float a) {
            float x = r.x * sinf(pi * t) * sinf(a), y = -r.y * cosf(pi * t);
            return p + Point{x * cosf(roll) - y * sinf(roll), y * cosf(roll) + x * sinf(roll),
                             r.z * sinf(pi * t) * cosf(a)};
        });
    }

    void bead(Color color, Point p, float r, Finish finish = Metal) {
        oval(color, p, {r, r, r}, finish, 0, 12);
    }

    // 贝塞尔中心线 + 可变椭圆截面。扁羽、发卷、衣袖、柳叶共用同一条扫掠管线。
    template <typename Path, typename Profile>
    void sweep(Color color, Finish finish, Path path, Profile radius, float thickness, int rows, int sides,
               Point axis = {0, 0, 1}) {
        Point p{}, across{}, depth{};
        surface(color, finish, rows, sides, [&](float t, float a) {
            if (a == 0) {
                p = path(t);
                Point dir = unit(path(t + 0.001f) - path(t - 0.001f));
                across = unit(cross(dir, axis));
                depth = cross(across, dir);
            }
            return p + (across * sinf(a) + depth * (cosf(a) * thickness)) * radius(t);
        });
    }

    void arc(Color color, Point p, Point b, Point c, Point end, float r, float start = 1, float last = 1,
             float depth = 1, Finish finish = Satin, int rows = 20) {
        const int sides = r < 2 ? 8 : 18;
        const auto first = static_cast<uint32_t>(vertices.size());
        sweep(
            color, finish,
            [=](float t) {
                float u = 1 - t;
                return p * (u * u * u) + b * (3 * u * u * t) + c * (3 * u * t * t) + end * (t * t * t);
            },
            [=](float t) { return r * (1 - (1 - start) * powf(1 - t, 4) - (1 - last) * powf(t, 4)); }, depth,
            rows, sides);
        // 封闭未收尖的末端，防止旋转时透出管腔。
        for (int i : {0, rows}) {
            if ((i == 0 ? start : last) == 0) continue;
            auto k = first + i * sides;
            for (int j = 1; j < sides - 1; ++j) indices.insert(indices.end(), {k, k + j, k + j + 1});
        }
    }

    void ring(Color color, Point center, float w, float d, float r, float pitch = 0, float tilt = 0,
              int segments = 64) {
        sweep(
            color, Metal,
            [=](float t) {
                float x = w * sinf(2 * pi * t), z = d * cosf(2 * pi * t), y = -z * sinf(pitch);
                return center + Point{x * cosf(tilt) - y * sinf(tilt), x * sinf(tilt) + y * cosf(tilt),
                                      z * cosf(pitch)};
            },
            [=](float) { return r; }, 1, segments, segments < 32 ? 6 : 10, {0, cosf(pitch), sinf(pitch)});
    }

    template <typename Transform>
    void transform(size_t first, Transform f) {
        Point origin = f({});
        for (auto i = first; i < vertices.size(); ++i) {
            auto& v = vertices[i];
            v.position = f(v.position);
            v.normal = unit(f(v.normal) - origin);
        }
    }
};
}  // namespace onebox::android::blessing
