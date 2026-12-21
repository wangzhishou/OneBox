plugins {
    alias(libs.plugins.image.toolbox.library)
    alias(libs.plugins.image.toolbox.feature)
    alias(libs.plugins.image.toolbox.hilt)
    alias(libs.plugins.image.toolbox.compose)
}

android.namespace = "com.wanbaohe.moneynotes"

dependencies {
    api(projects.core.base)
    implementation(libs.androidxCore)
    api(projects.core.model)
    api(projects.core.theme)
    api(projects.feature.common)
    testImplementation("junit:junit:4.13.2")
}
