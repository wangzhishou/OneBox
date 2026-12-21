plugins {
    alias(libs.plugins.image.toolbox.library)
    alias(libs.plugins.image.toolbox.feature)
    alias(libs.plugins.image.toolbox.hilt)
    alias(libs.plugins.image.toolbox.compose)
}

android.namespace = "com.wanbaohe.periodic"

dependencies {
    api(projects.core.base)
    api(projects.core.interfaces)
    api(projects.feature.common)
    implementation(projects.feature.engineAndroid)
}
