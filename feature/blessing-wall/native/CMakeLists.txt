add_library(onebox_blessing OBJECT
        BlessingScene.cpp
)

target_include_directories(onebox_blessing PUBLIC ${ONEBOX_PROJECT_ROOT})
target_link_libraries(onebox_blessing PUBLIC onebox_engine_core)
target_compile_features(onebox_blessing PUBLIC cxx_std_20)
set_property(GLOBAL APPEND PROPERTY ONEBOX_GAME_PLUGIN_TARGETS onebox_blessing)
