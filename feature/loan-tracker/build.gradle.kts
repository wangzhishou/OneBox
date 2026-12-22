plugins {
    alias(libs.plugins.image.toolbox.library)
    alias(libs.plugins.image.toolbox.feature)
    alias(libs.plugins.image.toolbox.hilt)
    alias(libs.plugins.image.toolbox.compose)
}

android.namespace = "com.wanbaohe.loantracker"

dependencies {
    api(projects.core.base)
    implementation(projects.core.interfaces)
    implementation(projects.feature.ai)
    implementation(projects.feature.common)
    api(projects.core.model)
    api(projects.core.theme)
    api(projects.feature.common)
    implementation(libs.pdfbox)
    implementation(libs.androidxCore)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation("junit:junit:4.13.2")
}
