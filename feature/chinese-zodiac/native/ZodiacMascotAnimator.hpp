#pragma once

#include <cstdint>

#include "onebox/core/Components.hpp"

namespace onebox::chinese_zodiac {

/**
 * 单只萌兽的骨架动画：弹簧挤压起跳、耳朵惯性、视线跟随与随机待机小动作。
 *
 * 只做标量积分，无堆分配；每帧 update 后由 applyTo 写入渲染描述。
 */
class ZodiacMascotAnimator {
public:
    struct Look {
        float yaw = 0.0F;          // 镜头相对身体正面的方位
        float pitch = 0.0F;        // 镜头俯仰，俯视为正
        float companionYaw = 0.0F; // 合盘时同伴的方向，0 表示独处
    };

    explicit ZodiacMascotAnimator(std::uint32_t seed) : random_(seed) {}

    /** 蓄力起跳并欢呼。strength 控制高度与开心程度。 */
    void cheer(int zodiac, float strength);
    /** 六冲合盘点击时的俏皮傲娇反应：先向反方向撇头轻晃，随后自动回正。 */
    void pout(float side);
    void update(int zodiac, float dt, const Look& look);
    void applyTo(ZodiacMascotDesc& desc) const;

private:
    enum class Gesture { Rest, LookAside, Tilt, Nod, Wave, Pout };

    struct Spring {
        float value = 0.0F;
        float velocity = 0.0F;
        void step(float target, float stiffness, float damping, float dt);
    };

    float nextRandom();
    void updateHop(float dt);
    void updateGesture(int zodiac, float dt, const Look& look);
    void updateHead(int zodiac, float dt, const Look& look);
    void updateBlink(float dt);

    std::uint32_t random_;
    float time_ = 0.0F;

    int hopsLeft_ = 0;
    float hopClock_ = 0.0F;
    float hopHeight_ = 0.0F;
    bool airborne_ = false;
    float lift_ = 0.0F;
    float squashTarget_ = 0.0F;
    Spring squash_;
    Spring ear_;

    Gesture gesture_ = Gesture::Rest;
    float gestureClock_ = 0.0F;
    float gestureLength_ = 1.2F;
    float gestureSide_ = 1.0F;

    float happy_ = 0.0F;
    float headYaw_ = 0.0F;
    float headPitch_ = 0.0F;
    float headRoll_ = 0.0F;
    float gazeX_ = 0.0F;
    float gazeY_ = 0.0F;
    float leftPaw_ = 0.0F;
    float rightPaw_ = 0.0F;
    float mouth_ = 0.0F;
    float lean_ = 0.0F;
    float wagPhase_ = 0.0F;
    float tailWag_ = 0.0F;

    float blinkClock_ = -1.8F; // 负值为距下次眨眼的倒计时
    float blink_ = 0.0F;
};

}  // namespace onebox::chinese_zodiac
