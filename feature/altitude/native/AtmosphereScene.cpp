#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <memory>

#include "onebox/core/Components.hpp"
#include "onebox/core/EngineContext.hpp"
#include "onebox/core/Game.hpp"

namespace onebox::altitude {
namespace {

enum class AtmosphereCommand : std::uint32_t {
    // float[6]: altitudeMeters, sunElevation(-1..1), cloudCover(0..1), windSpeed(0..1), windDirRad, humidity(0..1)
    // int32[1]: weatherType (0=Clear, 1=Cloudy, 2=Overcast/Fog, 3=Rain, 4=Thunder, 5=Snow)
    SetAtmosphere = 256,
    // float[13]: primary(rgb), secondary(rgb), tertiary(rgb), surface(rgb), isDark
    SetTheme = 257,
    // float[6]: tiltX(-1..1), tiltY(-1..1), scrollProgress(0..1), heroCenterX, heroCenterY(from bottom), heroRadius(height units)
    SetInteraction = 258,
};

struct Rgb {
    float r = 0.0F;
    float g = 0.0F;
    float b = 0.0F;
};

Rgb mixRgb(const Rgb& a, const Rgb& b, float t) {
    return {
        a.r + (b.r - a.r) * t,
        a.g + (b.g - a.g) * t,
        a.b + (b.b - a.b) * t,
    };
}

struct AtmosphereState {
    bool paused = false;
    float time = 0.0F;

    float altitudeMeters = 50.0F;
    float sunElevation = 0.35F;
    float cloudCover = 0.25F;
    float windSpeed = 0.15F;
    float windDirRad = 0.2F;
    float humidity = 0.50F;
    int weatherType = 0;

    float targetAltitude = 50.0F;
    float targetSunElevation = 0.35F;
    float targetCloudCover = 0.25F;
    float targetWindSpeed = 0.15F;
    float targetWindDirRad = 0.2F;
    float targetHumidity = 0.50F;

    float tiltX = 0.0F;
    float tiltY = 0.0F;
    float scrollProgress = 0.0F;
    float heroCenterX = 0.5F;
    float heroCenterY = 0.77F;
    float heroRadius = 0.12F;
    float targetTiltX = 0.0F;
    float targetTiltY = 0.0F;
    float targetScroll = 0.0F;
    float targetHeroCenterX = 0.5F;
    float targetHeroCenterY = 0.77F;
    float targetHeroRadius = 0.12F;

    Rgb primary{0.38F, 0.62F, 0.96F};
    Rgb secondary{0.52F, 0.48F, 0.88F};
    Rgb tertiary{0.28F, 0.78F, 0.76F};
    Rgb surface{0.08F, 0.10F, 0.16F};
    float isDark = 1.0F;

    Rgb targetPrimary{0.38F, 0.62F, 0.96F};
    Rgb targetSecondary{0.52F, 0.48F, 0.88F};
    Rgb targetTertiary{0.28F, 0.78F, 0.76F};
    Rgb targetSurface{0.08F, 0.10F, 0.16F};
    float targetIsDark = 1.0F;
    bool themeInitialized = false;
};

class AtmosphereScene final : public IGame {
public:
    void onAttach(EngineContext& context) override {
        context.supportsIdle = true;
        context.maxFps = 60.0F;
        auto& registry = context.registry();

        const Entity cameraEntity = registry.create();
        auto& cam = registry.add<Camera2D>(cameraEntity);
        cam.clearColor = {0.0F, 0.0F, 0.0F, 1.0F};
        cam.bloomStrength = 0.0F;
        cam.toneMappingExposure = 0.0F;

        const Entity sceneEntity = registry.create();
        registry.add<Atmosphere3DScene>(sceneEntity);
        registry.add<AtmosphereState>(sceneEntity);

        context.systems().addPostPhysics([](EngineContext& ctx, float dt) {
            auto& states = ctx.registry().pool<AtmosphereState>();
            auto& scenes = ctx.registry().pool<Atmosphere3DScene>();
            if (states.empty() || scenes.empty()) return;

            auto& st = states.front();
            auto& scene = scenes.front();
            if (st.paused) return;

            st.time += dt;
            const float envT = std::min(1.0F, dt * 3.0F);
            const float fastT = std::min(1.0F, dt * 7.5F);
            const float themeT = std::min(1.0F, dt * 5.0F);

            st.altitudeMeters += (st.targetAltitude - st.altitudeMeters) * envT;
            st.sunElevation += (st.targetSunElevation - st.sunElevation) * envT;
            st.cloudCover += (st.targetCloudCover - st.cloudCover) * envT;
            st.windSpeed += (st.targetWindSpeed - st.windSpeed) * envT;
            st.windDirRad += (st.targetWindDirRad - st.windDirRad) * envT;
            st.humidity += (st.targetHumidity - st.humidity) * envT;

            st.tiltX += (st.targetTiltX - st.tiltX) * fastT;
            st.tiltY += (st.targetTiltY - st.tiltY) * fastT;
            st.scrollProgress += (st.targetScroll - st.scrollProgress) * fastT;
            st.heroCenterX += (st.targetHeroCenterX - st.heroCenterX) * fastT;
            st.heroCenterY += (st.targetHeroCenterY - st.heroCenterY) * fastT;
            st.heroRadius += (st.targetHeroRadius - st.heroRadius) * fastT;

            st.primary = mixRgb(st.primary, st.targetPrimary, themeT);
            st.secondary = mixRgb(st.secondary, st.targetSecondary, themeT);
            st.tertiary = mixRgb(st.tertiary, st.targetTertiary, themeT);
            st.surface = mixRgb(st.surface, st.targetSurface, themeT);
            st.isDark += (st.targetIsDark - st.isDark) * themeT;

            scene.time = st.time;
            scene.altitudeMeters = st.altitudeMeters;
            scene.sunElevation = st.sunElevation;
            scene.cloudCover = st.cloudCover;
            scene.weatherType = st.weatherType;
            scene.windSpeed = st.windSpeed;
            scene.windDirRad = st.windDirRad;
            scene.humidity = st.humidity;
            scene.tiltX = st.tiltX;
            scene.tiltY = st.tiltY;
            scene.scrollProgress = st.scrollProgress;
            scene.heroCenterX = st.heroCenterX;
            scene.heroCenterY = st.heroCenterY;
            scene.heroRadius = st.heroRadius;
            scene.isDarkTheme = st.isDark;
            scene.transparentBackground = false;
            scene.primaryColor = {st.primary.r, st.primary.g, st.primary.b, 1.0F};
            scene.secondaryColor = {st.secondary.r, st.secondary.g, st.secondary.b, 1.0F};
            scene.tertiaryColor = {st.tertiary.r, st.tertiary.g, st.tertiary.b, 1.0F};
            scene.surfaceColor = {st.surface.r, st.surface.g, st.surface.b, 1.0F};
        });
    }

    void onStart(EngineContext& context) override {
        (void)context;
    }

    void onCommand(EngineContext& context, const Command& command) override {
        auto& states = context.registry().pool<AtmosphereState>();
        if (states.empty()) return;
        auto& st = states.front();
        if (command.type == static_cast<std::uint32_t>(CommonCommand::Pause)) {
            st.paused = true;
            context.idle = true;
        } else if (command.type == static_cast<std::uint32_t>(CommonCommand::Resume)) {
            st.paused = false;
            context.idle = false;
        }
    }

    void onDetach(EngineContext& context) override {
        (void)context;
    }

    void onPayload(EngineContext& context, std::uint32_t type, const std::uint8_t* data, std::size_t size) override {
        auto& states = context.registry().pool<AtmosphereState>();
        if (states.empty() || !data) return;
        auto& st = states.front();

        switch (static_cast<AtmosphereCommand>(type)) {
            case AtmosphereCommand::SetAtmosphere: {
                if (size < 28) return;
                float vals[6]{};
                std::int32_t wType = 0;
                std::memcpy(vals, data, sizeof(vals));
                std::memcpy(&wType, data + 24, sizeof(wType));
                st.targetAltitude = std::clamp(vals[0], -500.0F, 10000.0F);
                st.targetSunElevation = std::clamp(vals[1], -1.0F, 1.0F);
                st.targetCloudCover = std::clamp(vals[2], 0.0F, 1.0F);
                st.targetWindSpeed = std::clamp(vals[3], 0.0F, 1.0F);
                st.targetWindDirRad = vals[4];
                st.targetHumidity = std::clamp(vals[5], 0.0F, 1.0F);
                st.weatherType = std::clamp(wType, 0, 5);
                break;
            }
            case AtmosphereCommand::SetTheme: {
                if (size < 52) return;
                float v[13]{};
                std::memcpy(v, data, sizeof(v));
                st.targetPrimary = {v[0], v[1], v[2]};
                st.targetSecondary = {v[3], v[4], v[5]};
                st.targetTertiary = {v[6], v[7], v[8]};
                st.targetSurface = {v[9], v[10], v[11]};
                st.targetIsDark = v[12];
                if (!st.themeInitialized) {
                    st.primary = st.targetPrimary;
                    st.secondary = st.targetSecondary;
                    st.tertiary = st.targetTertiary;
                    st.surface = st.targetSurface;
                    st.isDark = st.targetIsDark;
                    st.themeInitialized = true;
                }
                break;
            }
            case AtmosphereCommand::SetInteraction: {
                if (size < 12) return;
                float v[6]{};
                const std::size_t count = std::min<std::size_t>(size / 4, 6);
                std::memcpy(v, data, count * sizeof(float));
                st.targetTiltX = std::clamp(v[0], -1.0F, 1.0F);
                st.targetTiltY = std::clamp(v[1], -1.0F, 1.0F);
                st.targetScroll = std::clamp(v[2], 0.0F, 1.0F);
                if (count >= 6) {
                    st.targetHeroCenterX = std::clamp(v[3], -0.5F, 1.5F);
                    st.targetHeroCenterY = std::clamp(v[4], -0.5F, 1.5F);
                    st.targetHeroRadius = std::clamp(v[5], 0.02F, 0.6F);
                }
                break;
            }
            default:
                break;
        }
    }
};

const bool kAtmosphereRegistered = GameRegistry::registerGame("altitude_atmosphere", [] {
    return std::make_unique<AtmosphereScene>();
});

}  // namespace
}  // namespace onebox::altitude
