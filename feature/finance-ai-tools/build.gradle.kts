plugins {
    alias(libs.plugins.image.toolbox.library)
    alias(libs.plugins.image.toolbox.feature)
    alias(libs.plugins.image.toolbox.hilt)
}

android.namespace = "com.wanbaohe.financeaitools"

dependencies {
    api(projects.core.base)
    implementation(projects.core.model)
    implementation(projects.feature.ai)
    implementation(projects.feature.moneyNotes)
    implementation(projects.feature.loanTracker)
    implementation(libs.kotlinx.coroutines.core)
}
