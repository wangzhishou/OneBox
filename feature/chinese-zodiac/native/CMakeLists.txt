add_library(onebox_chinese_zodiac OBJECT
        ZodiacMascotAnimator.cpp
        ZodiacMeshBuilder.cpp
        ZodiacScene.cpp
)

target_include_directories(onebox_chinese_zodiac PUBLIC ${ONEBOX_PROJECT_ROOT})
target_link_libraries(onebox_chinese_zodiac PUBLIC onebox_engine_core)
target_compile_features(onebox_chinese_zodiac PUBLIC cxx_std_20)
set_property(GLOBAL APPEND PROPERTY ONEBOX_GAME_PLUGIN_TARGETS onebox_chinese_zodiac)
