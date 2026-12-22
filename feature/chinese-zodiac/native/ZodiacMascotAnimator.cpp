#include "ZodiacMascotAnimator.hpp"

#include <algorithm>
#include <array>
#include <cmath>

namespace onebox::chinese_zodiac {
namespace {

constexpr float kPi = 3.14159265358979323846F;
constexpr float kMaxStep = 1.0F / 30.0F; // 掉帧时限制步长，保证弹簧稳定
constexpr float kCrouchSeconds = 0.13F;
constexpr float kBlinkSeconds = 0.17F;

// 各生肖的性格：动作节奏、跳跃、体态与尾耳的松弛程度。
struct Temperament {
    float tempo;
    float hopHeight;
    int hops;
    float sway;
    float wag;
    float wagSpeed;
    float earGive;
};

constexpr std::array<Temperament, 12> kTemperaments{{
    {1.35F, 0.19F, 2, 0.022F, 0.050F, 3.4F, 0.8F}, // 鼠：机灵小碎跳
    {0.75F, 0.13F, 1, 0.018F, 0.050F, 1.8F, 0.7F}, // 牛：慢悠悠
    {1.00F, 0.23F, 1, 0.022F, 0.060F, 2.2F, 0.5F}, // 虎：有力一跃
    {1.20F, 0.28F, 2, 0.022F, 0.060F, 5.0F, 1.3F}, // 兔：连跳，长耳甩动
    {0.90F, 0.23F, 1, 0.030F, 0.060F, 2.0F, 0.8F}, // 龙
    {0.80F, 0.07F, 1, 0.070F, 0.090F, 1.6F, 0.4F}, // 蛇：贴地摇摆
    {1.05F, 0.25F, 2, 0.022F, 0.060F, 2.4F, 0.7F}, // 马
    {0.80F, 0.15F, 1, 0.024F, 0.050F, 3.0F, 0.9F}, // 羊
    {1.30F, 0.26F, 2, 0.038F, 0.070F, 2.8F, 0.5F}, // 猴：闲不住
    {1.25F, 0.19F, 2, 0.022F, 0.040F, 3.2F, 0.8F}, // 鸡
    {1.20F, 0.23F, 2, 0.026F, 0.085F, 7.5F, 1.0F}, // 狗：狂摇尾巴
    {0.90F, 0.13F, 1, 0.032F, 0.090F, 4.0F, 1.0F}, // 猪
}};

const Temperament& temperament(int zodiac) {
    return kTemperaments[static_cast<std::size_t>(std::clamp(zodiac, 0, 11))];
}

float smooth(float from, float to, float x) {
    const float t = std::clamp((x - from) / (to - from), 0.0F, 1.0F);
    return t * t * (3.0F - 2.0F * t);
}

void approach(float& value, float target, float rate, float dt) {
    value += (target - value) * (1.0F - std::exp(-rate * dt));
}

}  // namespace

void ZodiacMascotAnimator::Spring::step(float target, float stiffness, float damping, float dt) {
    velocity += (stiffness * (target - value) - damping * velocity) * dt;
    value += velocity * dt;
}

float ZodiacMascotAnimator::nextRandom() {
    random_ = random_ * 1664525U + 1013904223U;
    return static_cast<float>(random_ >> 16U) / 65535.0F;
}

void ZodiacMascotAnimator::cheer(int zodiac, float strength) {
    const auto& mood = temperament(zodiac);
    // 空中再次触发时只续上开心情绪，避免高度跳变。
    if (!airborne_) {
        hopClock_ = 0.0F;
        hopHeight_ = mood.hopHeight * strength;
    }
    hopsLeft_ = mood.hops;
    happy_ = std::max(happy_, strength);
    gesture_ = Gesture::Rest;
    gestureClock_ = 0.0F;
    gestureLength_ = 2.2F;
}

void ZodiacMascotAnimator::pout(float side) {
    gesture_ = Gesture::Pout;
    gestureSide_ = side >= 0.0F ? 1.0F : -1.0F;
    gestureClock_ = 0.0F;
    gestureLength_ = 1.45F;
    squash_.velocity -= 1.2F;
}

void ZodiacMascotAnimator::update(int zodiac, float dt, const Look& look) {
    const float step = std::min(dt, kMaxStep);
    if (step <= 0.0F) return;
    const auto& mood = temperament(zodiac);
    time_ += step;
    happy_ = std::max(0.0F, happy_ - step * 0.58F);

    const float previousLift = lift_;
    updateHop(step);
    const float liftVelocity = (lift_ - previousLift) / step;
    ear_.step(std::clamp(-liftVelocity * 0.13F * mood.earGive, -0.32F, 0.32F), 130.0F, 9.0F, step);
    ear_.value = std::clamp(ear_.value, -0.40F, 0.40F);

    updateGesture(zodiac, step, look);
    updateHead(zodiac, step, look);
    updateBlink(step);

    wagPhase_ = std::fmod(wagPhase_ + step * mood.wagSpeed * (1.0F + happy_ * 1.1F), 2.0F * kPi);
    tailWag_ = std::sin(wagPhase_) * mood.wag;
}

void ZodiacMascotAnimator::updateHop(float dt) {
    lift_ = 0.0F;
    squashTarget_ = 0.0F;
    if (hopsLeft_ > 0) {
        hopClock_ += dt;
        if (hopClock_ < kCrouchSeconds) {
            squashTarget_ = -0.17F;
        } else {
            if (!airborne_) {
                airborne_ = true;
                squash_.velocity += 2.4F;
            }
            const float airSeconds = 0.24F + 0.72F * hopHeight_;
            const float x = (hopClock_ - kCrouchSeconds) / airSeconds;
            if (x < 1.0F) {
                lift_ = hopHeight_ * 4.0F * x * (1.0F - x);
                const float speed = 1.0F - 2.0F * x;
                squashTarget_ = 0.07F * speed * speed;
            } else {
                airborne_ = false;
                squash_.velocity -= 1.6F + 4.0F * hopHeight_;
                hopClock_ = 0.0F;
                hopHeight_ *= 0.62F;
                --hopsLeft_;
            }
        }
    }
    squash_.step(squashTarget_, 300.0F, 15.0F, dt);
    squash_.value = std::clamp(squash_.value, -0.20F, 0.16F);
}

void ZodiacMascotAnimator::updateGesture(int zodiac, float dt, const Look& look) {
    gestureClock_ += dt * temperament(zodiac).tempo;
    if (gestureClock_ < gestureLength_) return;
    gestureClock_ = 0.0F;
    if (gesture_ != Gesture::Rest) {
        gesture_ = Gesture::Rest;
        gestureLength_ = 1.1F + nextRandom() * 1.7F;
        return;
    }
    const float pick = nextRandom();
    gestureSide_ = nextRandom() < 0.5F ? -1.0F : 1.0F;
    if (look.companionYaw != 0.0F && pick < 0.45F) {
        gesture_ = Gesture::LookAside;
        gestureSide_ = look.companionYaw > 0.0F ? 1.0F : -1.0F;
        gestureLength_ = 2.0F;
    } else if (pick < 0.25F) {
        gesture_ = Gesture::LookAside;
        gestureLength_ = 1.5F;
    } else if (pick < 0.56F) {
        gesture_ = Gesture::Tilt;
        gestureLength_ = 1.7F;
    } else if (pick < 0.76F) {
        gesture_ = Gesture::Nod;
        gestureLength_ = 1.1F;
    } else {
        gesture_ = Gesture::Wave;
        gestureLength_ = 1.9F;
    }
}

void ZodiacMascotAnimator::updateHead(int zodiac, float dt, const Look& look) {
    const auto& mood = temperament(zodiac);
    // 镜头绕到身后时不再扭头追随。
    const float attention = 1.0F - smooth(1.1F, 1.9F, std::abs(look.yaw));
    const float followYaw = std::clamp(look.yaw * 0.48F, -0.42F, 0.42F) * attention;
    const float followPitch = std::clamp(-look.pitch * 0.30F, -0.22F, 0.10F) * attention;

    float yaw = followYaw;
    float pitch = followPitch;
    float roll = std::sin(time_ * 1.1F * mood.tempo) * 0.028F;
    float gazeX = std::clamp((look.yaw - headYaw_) * 1.3F, -1.0F, 1.0F) * attention;
    float gazeY = std::clamp((look.pitch + headPitch_) * 1.2F, -1.0F, 1.0F) * attention;
    float left = 0.0F;
    float right = 0.0F;
    float mouth = 0.0F;

    switch (gesture_) {
        case Gesture::LookAside:
            yaw += gestureSide_ * 0.34F;
            gazeX = gestureSide_ * 0.9F;
            break;
        case Gesture::Tilt:
            roll += gestureSide_ * 0.19F;
            break;
        case Gesture::Nod:
            pitch += 0.13F * std::sin(gestureClock_ / gestureLength_ * 4.0F * kPi);
            break;
        case Gesture::Wave:
            (gestureSide_ > 0.0F ? right : left) = 1.0F;
            roll += gestureSide_ * 0.12F;
            mouth = 0.65F;
            break;
        case Gesture::Pout: {
            const float phase = std::clamp(gestureClock_ / std::max(gestureLength_, 0.1F), 0.0F, 1.0F);
            const float env = std::sin(phase * kPi);
            yaw += gestureSide_ * 0.44F * env;
            roll += -gestureSide_ * 0.16F * env;
            gazeX = gestureSide_ * 0.95F * env;
            pitch += 0.06F * env;
            break;
        }
        case Gesture::Rest:
            break;
    }

    const float joy = smooth(0.28F, 0.55F, happy_);
    left = std::max(left, joy);
    right = std::max(right, joy);
    mouth = std::max(mouth, joy);
    pitch -= joy * 0.08F;

    const float rate = 6.0F * std::sqrt(mood.tempo);
    approach(headYaw_, yaw, rate, dt);
    approach(headPitch_, pitch, rate * 1.3F, dt);
    approach(headRoll_, roll, rate, dt);
    approach(gazeX_, gazeX, 13.0F, dt);
    approach(gazeY_, gazeY, 13.0F, dt);
    approach(leftPaw_, left, 11.0F, dt);
    approach(rightPaw_, right, 11.0F, dt);
    approach(mouth_, mouth, 12.0F, dt);

    // 歪头时身体向反侧让出重心。
    const float lean = std::sin(time_ * 0.95F * mood.tempo) * mood.sway + headRoll_ * 0.16F;
    approach(lean_, lean, 8.0F, dt);
}

void ZodiacMascotAnimator::updateBlink(float dt) {
    blinkClock_ += dt;
    float blink = 0.0F;
    if (blinkClock_ >= kBlinkSeconds) {
        // 偶尔连眨两下。
        blinkClock_ = nextRandom() < 0.22F ? -0.09F : -(2.0F + nextRandom() * 2.8F);
    } else if (blinkClock_ > 0.0F) {
        blink = std::sin(blinkClock_ / kBlinkSeconds * kPi);
    }
    // 开心到顶时眯成笑眼。
    blink_ = std::max(blink, smooth(0.42F, 0.60F, happy_));
}

void ZodiacMascotAnimator::applyTo(ZodiacMascotDesc& desc) const {
    desc.lift = lift_;
    desc.squash = squash_.value;
    desc.lean = lean_;
    desc.headYaw = headYaw_;
    desc.headPitch = headPitch_;
    desc.headRoll = headRoll_;
    desc.gazeX = gazeX_;
    desc.gazeY = gazeY_;
    desc.leftPaw = leftPaw_;
    desc.rightPaw = rightPaw_;
    desc.mouth = mouth_;
    desc.earSwing = ear_.value;
    desc.tailWag = tailWag_;
    desc.blink = blink_;
}

}  // namespace onebox::chinese_zodiac
