plugins {
    alias(libs.plugins.image.toolbox.library)
    alias(libs.plugins.image.toolbox.feature)
    alias(libs.plugins.image.toolbox.hilt)
    alias(libs.plugins.image.toolbox.compose)
}

android.namespace = "com.wanbaohe.express"

dependencies {
    implementation(projects.core.network)
    implementation(projects.feature.common)
    implementation(projects.feature.ai)
    implementation(libs.kotlinx.serialization.json)
}
