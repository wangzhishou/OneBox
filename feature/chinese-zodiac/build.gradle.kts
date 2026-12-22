plugins {
    alias(libs.plugins.image.toolbox.library)
    alias(libs.plugins.image.toolbox.feature)
    alias(libs.plugins.image.toolbox.hilt)
    alias(libs.plugins.image.toolbox.compose)
}

android.namespace = "com.wanbaohe.chinesezodiac"

dependencies {
    implementation(libs.androidxCore)
    implementation(libs.appCompat)
    implementation(libs.kotlinx.serialization.json)

    api(projects.core.base)
    api(projects.core.interfaces)
    api(projects.core.model)
    api(projects.core.theme)
    api(projects.feature.common)
    implementation(projects.feature.ai)
    implementation(projects.feature.engineAndroid)
}
