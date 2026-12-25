add_library(onebox_webview_stage OBJECT
        BrowserStageScene.cpp
)

target_include_directories(onebox_webview_stage PUBLIC ${ONEBOX_PROJECT_ROOT})
target_link_libraries(onebox_webview_stage PUBLIC onebox_engine_core)
target_compile_features(onebox_webview_stage PUBLIC cxx_std_20)
set_property(GLOBAL APPEND PROPERTY ONEBOX_GAME_PLUGIN_TARGETS onebox_webview_stage)
