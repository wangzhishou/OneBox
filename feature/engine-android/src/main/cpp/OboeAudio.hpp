#pragma once

#include <array>
#include <cstdint>
#include <memory>

#include <oboe/Oboe.h>

#include "onebox/core/Command.hpp"

namespace onebox::android {

class OboeAudio final : public oboe::AudioStreamDataCallback {
public:
    explicit OboeAudio(AudioEventQueue& events) : events_(events) {}
    ~OboeAudio() override;

    bool start();
    void stop();
    oboe::DataCallbackResult onAudioReady(
        oboe::AudioStream* stream,
        void* audioData,
        int32_t numFrames
    ) override;

private:
    struct Voice {
        float phase = 0.0F;
        float phaseDetune = 0.0F;
        float startFreq = 440.0F;
        float endFreq = 0.0F;
        float amplitude = 0.0F;
        float gainL = 1.0F;
        float gainR = 1.0F;
        float lpNoise = 0.0F;
        AudioTimbre timbre = AudioTimbre::Classic;
        int32_t remaining = 0;
        int32_t total = 0;
    };

    void startVoice(const AudioEvent& event);
    void fadeAllVoices();
    void clearReverb();
    float processReverbChannel(
        std::array<std::array<float, 1664>, 4>& buffers,
        const std::array<int, 4>& lengths,
        std::array<int, 4>& indices,
        std::array<float, 4>& lowpass,
        float input
    );

    AudioEventQueue& events_;
    std::shared_ptr<oboe::AudioStream> stream_;
    std::array<Voice, 32> voices_{};
    int32_t sampleRate_ = 48000;
    std::uint32_t noiseState_ = 0x9E3779B9U;

    // 4 通道立体声 Freeverb 梳状混响（固定成员缓冲，零回调堆分配）
    static constexpr std::array<int, 4> kCombLenL{1557, 1617, 1491, 1422};
    static constexpr std::array<int, 4> kCombLenR{1589, 1649, 1519, 1453};
    std::array<std::array<float, 1664>, 4> combBufL_{};
    std::array<std::array<float, 1664>, 4> combBufR_{};
    std::array<int, 4> combIdxL_{};
    std::array<int, 4> combIdxR_{};
    std::array<float, 4> combLpL_{};
    std::array<float, 4> combLpR_{};
    float masterLpL_ = 0.0F;
    float masterLpR_ = 0.0F;
    float smoothVoiceGain_ = 1.0F;
};

}  // namespace onebox::android
