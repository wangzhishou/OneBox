#pragma once

#include <array>
#include <cmath>

namespace onebox {

struct Vec3 {
    float x = 0.0F;
    float y = 0.0F;
    float z = 0.0F;

    constexpr Vec3 operator+(Vec3 other) const { return {x + other.x, y + other.y, z + other.z}; }
    constexpr Vec3 operator-(Vec3 other) const { return {x - other.x, y - other.y, z - other.z}; }
    constexpr Vec3 operator-() const { return {-x, -y, -z}; }
    constexpr Vec3 operator*(float scalar) const { return {x * scalar, y * scalar, z * scalar}; }
    constexpr Vec3 operator/(float scalar) const { return {x / scalar, y / scalar, z / scalar}; }

    Vec3& operator+=(Vec3 other) {
        x += other.x;
        y += other.y;
        z += other.z;
        return *this;
    }

    Vec3& operator-=(Vec3 other) {
        x -= other.x;
        y -= other.y;
        z -= other.z;
        return *this;
    }

    Vec3& operator*=(float scalar) {
        x *= scalar;
        y *= scalar;
        z *= scalar;
        return *this;
    }

    constexpr float dot(Vec3 other) const { return x * other.x + y * other.y + z * other.z; }

    constexpr Vec3 cross(Vec3 other) const {
        return {
            y * other.z - z * other.y,
            z * other.x - x * other.z,
            x * other.y - y * other.x,
        };
    }

    constexpr float lengthSquared() const { return dot(*this); }

    float length() const { return std::sqrt(lengthSquared()); }

    Vec3 normalized() const {
        const float len = length();
        return len > 1e-6F ? (*this / len) : Vec3{0.0F, 1.0F, 0.0F};
    }
};

inline constexpr Vec3 operator*(float scalar, Vec3 v) {
    return v * scalar;
}

struct Quat {
    float w = 1.0F;
    float x = 0.0F;
    float y = 0.0F;
    float z = 0.0F;

    Quat normalized() const {
        const float len = std::sqrt(w * w + x * x + y * y + z * z);
        if (len <= 1e-6F) return {1.0F, 0.0F, 0.0F, 0.0F};
        const float inv = 1.0F / len;
        return {w * inv, x * inv, y * inv, z * inv};
    }

    constexpr Quat conjugate() const { return {w, -x, -y, -z}; }

    constexpr Quat operator*(Quat r) const {
        return {
            w * r.w - x * r.x - y * r.y - z * r.z,
            w * r.x + x * r.w + y * r.z - z * r.y,
            w * r.y - x * r.z + y * r.w + z * r.x,
            w * r.z + x * r.y - y * r.x + z * r.w,
        };
    }

    Vec3 rotate(Vec3 v) const {
        const Vec3 u{x, y, z};
        const Vec3 t = 2.0F * u.cross(v);
        return v + w * t + u.cross(t);
    }

    static Quat fromAxisAngle(Vec3 axis, float radians) {
        const Vec3 n = axis.normalized();
        const float half = radians * 0.5F;
        const float s = std::sin(half);
        return {std::cos(half), n.x * s, n.y * s, n.z * s};
    }

    static Quat slerp(Quat a, Quat b, float t) {
        float cosTheta = a.w * b.w + a.x * b.x + a.y * b.y + a.z * b.z;
        if (cosTheta < 0.0F) {
            b = {-b.w, -b.x, -b.y, -b.z};
            cosTheta = -cosTheta;
        }
        if (cosTheta > 0.9995F) {
            return Quat{
                a.w + (b.w - a.w) * t,
                a.x + (b.x - a.x) * t,
                a.y + (b.y - a.y) * t,
                a.z + (b.z - a.z) * t,
            }.normalized();
        }
        const float theta = std::acos(cosTheta);
        const float sinTheta = std::sin(theta);
        const float wa = std::sin((1.0F - t) * theta) / sinTheta;
        const float wb = std::sin(t * theta) / sinTheta;
        return {
            wa * a.w + wb * b.w,
            wa * a.x + wb * b.x,
            wa * a.y + wb * b.y,
            wa * a.z + wb * b.z,
        };
    }
};

struct Mat4 {
    // Column-major 4x4 matrix for OpenGL ES
    std::array<float, 16> m{
        1.0F, 0.0F, 0.0F, 0.0F,
        0.0F, 1.0F, 0.0F, 0.0F,
        0.0F, 0.0F, 1.0F, 0.0F,
        0.0F, 0.0F, 0.0F, 1.0F,
    };

    Mat4 operator*(const Mat4& rhs) const {
        Mat4 out{};
        out.m.fill(0.0F);
        for (int col = 0; col < 4; ++col) {
            for (int row = 0; row < 4; ++row) {
                float sum = 0.0F;
                for (int k = 0; k < 4; ++k) {
                    sum += m[static_cast<std::size_t>(k * 4 + row)]
                         * rhs.m[static_cast<std::size_t>(col * 4 + k)];
                }
                out.m[static_cast<std::size_t>(col * 4 + row)] = sum;
            }
        }
        return out;
    }

    static Mat4 perspective(float fovYRadians, float aspect, float nearZ, float farZ) {
        Mat4 out{};
        out.m.fill(0.0F);
        const float f = 1.0F / std::tan(fovYRadians * 0.5F);
        out.m[0] = f / aspect;
        out.m[5] = f;
        out.m[10] = (farZ + nearZ) / (nearZ - farZ);
        out.m[11] = -1.0F;
        out.m[14] = (2.0F * farZ * nearZ) / (nearZ - farZ);
        return out;
    }

    static Mat4 lookAt(Vec3 eye, Vec3 target, Vec3 up) {
        const Vec3 f = (target - eye).normalized();
        const Vec3 s = f.cross(up).normalized();
        const Vec3 u = s.cross(f);
        Mat4 out{};
        out.m[0] = s.x;  out.m[4] = s.y;  out.m[8] = s.z;   out.m[12] = -s.dot(eye);
        out.m[1] = u.x;  out.m[5] = u.y;  out.m[9] = u.z;   out.m[13] = -u.dot(eye);
        out.m[2] = -f.x; out.m[6] = -f.y; out.m[10] = -f.z; out.m[14] = f.dot(eye);
        out.m[3] = 0.0F; out.m[7] = 0.0F; out.m[11] = 0.0F; out.m[15] = 1.0F;
        return out;
    }

    static Mat4 fromTRS(Vec3 pos, Quat q, float scale) {
        const Quat n = q.normalized();
        const float xx = n.x * n.x;
        const float yy = n.y * n.y;
        const float zz = n.z * n.z;
        const float xy = n.x * n.y;
        const float xz = n.x * n.z;
        const float yz = n.y * n.z;
        const float wx = n.w * n.x;
        const float wy = n.w * n.y;
        const float wz = n.w * n.z;

        Mat4 out{};
        out.m[0] = (1.0F - 2.0F * (yy + zz)) * scale;
        out.m[1] = (2.0F * (xy + wz)) * scale;
        out.m[2] = (2.0F * (xz - wy)) * scale;
        out.m[3] = 0.0F;

        out.m[4] = (2.0F * (xy - wz)) * scale;
        out.m[5] = (1.0F - 2.0F * (xx + zz)) * scale;
        out.m[6] = (2.0F * (yz + wx)) * scale;
        out.m[7] = 0.0F;

        out.m[8] = (2.0F * (xz + wy)) * scale;
        out.m[9] = (2.0F * (yz - wx)) * scale;
        out.m[10] = (1.0F - 2.0F * (xx + yy)) * scale;
        out.m[11] = 0.0F;

        out.m[12] = pos.x;
        out.m[13] = pos.y;
        out.m[14] = pos.z;
        out.m[15] = 1.0F;
        return out;
    }
};

}  // namespace onebox
