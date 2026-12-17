plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android { namespace = "app.switchback.core.map" }

dependencies {
    api(project(":core:designsystem"))
    implementation(libs.maplibre.android)
    testImplementation(libs.junit)
}
