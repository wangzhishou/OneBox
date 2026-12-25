add_library(onebox_noise_generation OBJECT
        NoiseTerrainScene.cpp
)

target_include_directories(onebox_noise_generation PUBLIC ${ONEBOX_PROJECT_ROOT})
target_link_libraries(onebox_noise_generation PUBLIC onebox_engine_core)
target_compile_features(onebox_noise_generation PUBLIC cxx_std_20)
set_property(GLOBAL APPEND PROPERTY ONEBOX_GAME_PLUGIN_TARGETS onebox_noise_generation)
