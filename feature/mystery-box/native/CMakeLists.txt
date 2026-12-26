add_library(onebox_mystery_box OBJECT
        MysteryBoxScene.cpp
)

target_include_directories(onebox_mystery_box PUBLIC ${ONEBOX_PROJECT_ROOT})
target_link_libraries(onebox_mystery_box PUBLIC onebox_engine_core)
target_compile_features(onebox_mystery_box PUBLIC cxx_std_20)
set_property(GLOBAL APPEND PROPERTY ONEBOX_GAME_PLUGIN_TARGETS onebox_mystery_box)
