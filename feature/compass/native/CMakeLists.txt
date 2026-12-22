add_library(onebox_compass OBJECT
        CompassMeshBuilder.cpp
        CompassScene.cpp
)

target_include_directories(onebox_compass PUBLIC ${ONEBOX_PROJECT_ROOT})
target_link_libraries(onebox_compass PUBLIC onebox_engine_core)
target_compile_features(onebox_compass PUBLIC cxx_std_20)
set_property(GLOBAL APPEND PROPERTY ONEBOX_GAME_PLUGIN_TARGETS onebox_compass)
