add_library(onebox_constellation OBJECT
        StarCatalog.cpp
        ConstellationScene.cpp
)

target_include_directories(onebox_constellation PUBLIC ${ONEBOX_PROJECT_ROOT})
target_link_libraries(onebox_constellation PUBLIC onebox_engine_core)
target_compile_features(onebox_constellation PUBLIC cxx_std_20)
set_property(GLOBAL APPEND PROPERTY ONEBOX_GAME_PLUGIN_TARGETS onebox_constellation)
