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

    AudioEventQueue& events_;
    std::shared_ptr<oboe::AudioStream> stream_;
    std::array<Voice, 32> voices_{};
    int32_t sampleRate_ = 48000;
    std::uint32_t noiseState_ = 0x9E3779B9U;
};

}  // namespace onebox::android
