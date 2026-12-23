add_library(onebox_altitude OBJECT
        AtmosphereScene.cpp
)

target_include_directories(onebox_altitude PUBLIC ${ONEBOX_PROJECT_ROOT})
target_link_libraries(onebox_altitude PUBLIC onebox_engine_core)
target_compile_features(onebox_altitude PUBLIC cxx_std_20)
set_property(GLOBAL APPEND PROPERTY ONEBOX_GAME_PLUGIN_TARGETS onebox_altitude)
