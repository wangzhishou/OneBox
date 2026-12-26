plugins {
    alias(libs.plugins.image.toolbox.library)
    alias(libs.plugins.image.toolbox.feature)
    alias(libs.plugins.image.toolbox.hilt)
    alias(libs.plugins.image.toolbox.compose)
}

android {
    namespace = "com.wanbaohe.mysterybox"
}

dependencies {
    api(projects.core.base)
    api(projects.core.interfaces)
    api(projects.core.model)
    api(projects.core.theme)
    api(projects.core.database)
    api(projects.core.network)
    api(projects.core.storage)
    api(projects.feature.common)
    implementation(projects.feature.engineAndroid)
}
