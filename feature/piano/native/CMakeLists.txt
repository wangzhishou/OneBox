add_library(onebox_piano OBJECT
        PianoStageScene.cpp
)

target_include_directories(onebox_piano PUBLIC ${ONEBOX_PROJECT_ROOT})
target_link_libraries(onebox_piano PUBLIC onebox_engine_core)
target_compile_features(onebox_piano PUBLIC cxx_std_20)
set_property(GLOBAL APPEND PROPERTY ONEBOX_GAME_PLUGIN_TARGETS onebox_piano)
