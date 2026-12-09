add_library(onebox_game_snake OBJECT
        SnakeGame.cpp
        SnakeSystems.cpp
)

target_include_directories(onebox_game_snake PUBLIC ${ONEBOX_PROJECT_ROOT})
target_link_libraries(onebox_game_snake PUBLIC onebox_engine_core)
target_compile_features(onebox_game_snake PUBLIC cxx_std_20)
set_property(GLOBAL APPEND PROPERTY ONEBOX_GAME_PLUGIN_TARGETS onebox_game_snake)
